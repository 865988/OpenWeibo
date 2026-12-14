package com.openweibo.app.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openweibo.app.AppContainer
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.FeedPage
import com.openweibo.app.data.PostChange
import com.openweibo.app.data.TimeUtils
import com.openweibo.app.data.WeiboApiException
import com.openweibo.app.data.WeiboPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

data class FeedUiState(
    val posts: List<WeiboPost> = emptyList(),
    val initialLoading: Boolean = true,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val authExpired: Boolean = false,
    val endReached: Boolean = false,
    val lastUpdated: Long? = null,
    /** Increments every time a top-of-timeline refresh completes; drives scroll-to-top. */
    val refreshCount: Int = 0,
    /** Subtle top notice shown after a manual refresh ("更新了 N 条新微博" / "已是最新微博"). */
    val newPostNotice: String? = null,
    val myPosts: List<WeiboPost> = emptyList(),
    val myPostsInitialLoading: Boolean = false,
    val myPostsRefreshing: Boolean = false,
    val myPostsLoadingMore: Boolean = false,
    val myPostsError: String? = null,
    val myPostsLoadMoreError: String? = null,
    val myPostsEndReached: Boolean = false,
    val myPostsStarted: Boolean = false
)

class FeedViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(FeedUiState())
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private var cursor: String? = null
    private var started = false
    private var loadJob: Job? = null
    private var myPostsJob: Job? = null
    private var myPostsNextPage = 1
    private var myPostsNextSinceId: String? = null
    private var myPostsSinceMode = false

    init {
        viewModelScope.launch {
            container.postChanges.collect { change ->
                _state.value = when (change) {
                    is PostChange.Deleted -> _state.value.copy(
                        posts = _state.value.posts.filterNot { it.id == change.id },
                        myPosts = _state.value.myPosts.filterNot { it.id == change.id }
                    )
                    is PostChange.Edited -> _state.value.copy(
                        posts = _state.value.posts.map { post ->
                            if (post.id == change.post.id) change.post else post
                        },
                        myPosts = _state.value.myPosts.map { post ->
                            if (post.id == change.post.id) change.post else post
                        }
                    )
                    is PostChange.LikeToggled -> _state.value.copy(
                        posts = _state.value.posts.map { post ->
                            if (post.id == change.postId) {
                                post.copy(liked = change.liked, likesCount = change.likesCount)
                            } else post
                        },
                        myPosts = _state.value.myPosts.map { post ->
                            if (post.id == change.postId) {
                                post.copy(liked = change.liked, likesCount = change.likesCount)
                            } else post
                        }
                    )
                    is PostChange.FavoriteToggled -> _state.value.copy(
                        posts = _state.value.posts.map { post ->
                            if (post.id == change.postId) post.copy(favorited = change.favorited) else post
                        },
                        myPosts = _state.value.myPosts.map { post ->
                            if (post.id == change.postId) post.copy(favorited = change.favorited) else post
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            container.mutedUsersStore.mutedUids.collect { muted ->
                if (muted.isNotEmpty()) {
                    _state.value = _state.value.copy(
                        posts = _state.value.posts.filterNot { it.user.id in muted }
                    )
                }
            }
        }
        viewModelScope.launch {
            container.mutedKeywordsStore.keywords.collect { keywords ->
                if (keywords.isNotEmpty()) {
                    _state.value = _state.value.copy(
                        posts = _state.value.posts.filterNot {
                            container.mutedKeywordsStore.matches(it, keywords)
                        }
                    )
                }
            }
        }
    }

    private fun isMutedPost(
        post: WeiboPost,
        mutedUids: Set<String> = container.mutedUsersStore.mutedUids.value,
        mutedKeywords: List<String> = container.mutedKeywordsStore.keywords.value
    ): Boolean = post.user.id in mutedUids ||
        container.mutedKeywordsStore.matches(post, mutedKeywords)

    fun start() {
        if (started) return
        started = true
        val uid = container.sessionManager.current?.uid
        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                val cached = container.feedCacheStore.load(uid)
                val muted = container.mutedUsersStore.mutedUids.value
                val keywords = container.mutedKeywordsStore.keywords.value
                val visibleCached = cached?.posts?.filterNot {
                    isMutedPost(it, muted, keywords)
                }.orEmpty()
                if (cached != null && visibleCached.isNotEmpty() && _state.value.posts.isEmpty()) {
                    _state.value = _state.value.copy(
                        posts = visibleCached,
                        initialLoading = false,
                        lastUpdated = cached.savedAtMillis
                    )
                }
                refresh(initial = true)
            }
        } else {
            refresh(initial = true)
        }
    }

    fun refresh(initial: Boolean = false) {
        if (loadJob?.isActive == true) return
        val session = container.sessionManager.current
        if (session == null) {
            _state.value = _state.value.copy(
                initialLoading = false,
                refreshing = false,
                authExpired = true,
                error = "登录状态已失效，请重新登录"
            )
            return
        }
        val hasPosts = _state.value.posts.isNotEmpty()
        _state.value = _state.value.copy(
            initialLoading = !hasPosts,
            refreshing = hasPosts,
            error = null,
            loadMoreError = null,
            authExpired = false
        )
        loadJob = viewModelScope.launch {
            try {
                val page = container.api.fetchFeed(session.cookies, null)
                applyFirstPage(session.uid, page, showNotice = true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                handleError(error, initial = !hasPosts)
                if (!initial) {
                    // Keep an explicit error line for header feedback without hiding existing posts.
                }
            } finally {
                _state.value = _state.value.copy(initialLoading = false, refreshing = false)
            }
        }
    }

    fun consumeNewPostNotice() {
        if (_state.value.newPostNotice != null) {
            _state.value = _state.value.copy(newPostNotice = null)
        }
    }

    fun loadMore() {
        if (loadJob?.isActive == true) return
        val current = _state.value
        if (current.initialLoading || current.refreshing || current.loadingMore || current.endReached) return
        val nextCursor = cursor ?: return
        val session = container.sessionManager.current ?: run {
            _state.value = current.copy(authExpired = true, error = "登录状态已失效，请重新登录")
            return
        }
        _state.value = current.copy(loadingMore = true, loadMoreError = null)
        loadJob = viewModelScope.launch {
            try {
                val page = container.api.fetchFeed(session.cookies, nextCursor)
                appendPage(page, requestedCursor = nextCursor)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is AuthenticationException) {
                    _state.value = _state.value.copy(
                        authExpired = true,
                        error = authMessage(error),
                        loadingMore = false
                    )
                } else {
                    _state.value = _state.value.copy(
                        loadMoreError = errorMessage(error),
                        loadingMore = false
                    )
                }
            } finally {
                _state.value = _state.value.copy(loadingMore = false)
            }
        }
    }

    fun ensureMyPostsLoaded() {
        val current = _state.value
        if (current.myPostsStarted && current.myPostsError == null) return
        refreshMyPosts()
    }

    fun refreshMyPosts() {
        if (myPostsJob?.isActive == true) return
        val session = container.sessionManager.current
        if (session == null) {
            _state.value = _state.value.copy(
                myPostsInitialLoading = false,
                myPostsRefreshing = false,
                authExpired = true,
                myPostsError = "登录状态已失效，请重新登录"
            )
            return
        }
        val hasPosts = _state.value.myPosts.isNotEmpty()
        _state.value = _state.value.copy(
            myPostsStarted = true,
            myPostsInitialLoading = !hasPosts,
            myPostsRefreshing = hasPosts,
            myPostsError = null,
            myPostsLoadMoreError = null,
            authExpired = false
        )
        myPostsJob = viewModelScope.launch {
            try {
                val previousIds = _state.value.myPosts.mapTo(HashSet()) { it.id }
                val page = container.api.fetchProfile(session, session.uid, 1)
                val items = page.posts.distinctBy { it.id }
                val notice = if (previousIds.isNotEmpty()) {
                    val newCount = items.count { it.id !in previousIds }
                    if (newCount > 0) "更新了 $newCount 条新微博" else "已是最新微博"
                } else if (items.isNotEmpty()) {
                    "更新了 ${items.size} 条新微博"
                } else {
                    null
                }
                myPostsNextPage = page.nextPage.coerceAtLeast(2)
                myPostsNextSinceId = page.nextSinceId
                myPostsSinceMode = !page.nextSinceId.isNullOrBlank()
                _state.value = _state.value.copy(
                    myPosts = items,
                    myPostsInitialLoading = false,
                    myPostsRefreshing = false,
                    myPostsError = null,
                    myPostsLoadMoreError = null,
                    myPostsEndReached = !page.hasMore || items.isEmpty(),
                    authExpired = false,
                    refreshCount = _state.value.refreshCount + 1,
                    newPostNotice = notice
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is AuthenticationException) {
                    _state.value = _state.value.copy(
                        authExpired = true,
                        myPostsError = authMessage(error),
                        myPostsInitialLoading = false,
                        myPostsRefreshing = false
                    )
                } else {
                    _state.value = _state.value.copy(
                        myPostsError = if (!hasPosts) errorMessage(error) else null,
                        myPostsLoadMoreError = if (hasPosts) errorMessage(error) else null,
                        myPostsInitialLoading = false,
                        myPostsRefreshing = false
                    )
                }
            } finally {
                _state.value = _state.value.copy(
                    myPostsInitialLoading = false,
                    myPostsRefreshing = false
                )
            }
        }
    }

    fun loadMoreMyPosts() {
        if (myPostsJob?.isActive == true) return
        val current = _state.value
        if (current.myPostsInitialLoading ||
            current.myPostsRefreshing ||
            current.myPostsLoadingMore ||
            current.myPostsEndReached
        ) return
        val session = container.sessionManager.current ?: run {
            _state.value = current.copy(authExpired = true, myPostsError = "登录状态已失效，请重新登录")
            return
        }
        val requestedPage = myPostsNextPage
        val requestedSinceId = if (myPostsSinceMode) myPostsNextSinceId else null
        if (myPostsSinceMode && requestedSinceId.isNullOrBlank()) {
            _state.value = current.copy(myPostsEndReached = true)
            return
        }
        _state.value = current.copy(myPostsLoadingMore = true, myPostsLoadMoreError = null)
        myPostsJob = viewModelScope.launch {
            try {
                val page = container.api.fetchProfile(
                    session = session,
                    uid = session.uid,
                    page = requestedPage,
                    sinceId = requestedSinceId
                )
                val existing = _state.value.myPosts
                val merged = (existing + page.posts).distinctBy { it.id }
                val added = merged.size - existing.size
                myPostsNextPage = page.nextPage.coerceAtLeast(requestedPage + 1)
                myPostsNextSinceId = page.nextSinceId
                if (!page.nextSinceId.isNullOrBlank()) myPostsSinceMode = true
                val noProgress = added == 0 ||
                    (myPostsSinceMode && (page.nextSinceId.isNullOrBlank() || page.nextSinceId == requestedSinceId))
                _state.value = _state.value.copy(
                    myPosts = merged,
                    myPostsLoadingMore = false,
                    myPostsLoadMoreError = null,
                    myPostsEndReached = !page.hasMore || page.posts.isEmpty() || noProgress
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is AuthenticationException) {
                    _state.value = _state.value.copy(
                        authExpired = true,
                        myPostsError = authMessage(error),
                        myPostsLoadingMore = false
                    )
                } else {
                    _state.value = _state.value.copy(
                        myPostsLoadMoreError = errorMessage(error),
                        myPostsLoadingMore = false
                    )
                }
            } finally {
                _state.value = _state.value.copy(myPostsLoadingMore = false)
            }
        }
    }

    private suspend fun applyFirstPage(uid: String, page: FeedPage, showNotice: Boolean) {
        val previousIds = _state.value.posts.mapTo(HashSet()) { it.id }
        val muted = container.mutedUsersStore.mutedUids.value
        val keywords = container.mutedKeywordsStore.keywords.value
        val sorted = withContext(Dispatchers.Default) {
            sortChronologically(page.posts).filterNot { isMutedPost(it, muted, keywords) }
        }
        val notice = if (showNotice) {
            if (previousIds.isNotEmpty()) {
                val newCount = sorted.count { it.id !in previousIds }
                if (newCount > 0) "更新了 $newCount 条新微博" else "已是最新微博"
            } else if (sorted.isNotEmpty()) {
                "更新了 ${sorted.size} 条新微博"
            } else {
                null
            }
        } else {
            null
        }
        cursor = page.nextCursor
        _state.value = _state.value.copy(
            posts = sorted,
            initialLoading = false,
            refreshing = false,
            error = null,
            loadMoreError = null,
            endReached = !page.hasMore || page.nextCursor == null,
            authExpired = false,
            lastUpdated = System.currentTimeMillis(),
            refreshCount = _state.value.refreshCount + 1,
            newPostNotice = notice
        )
        container.feedCacheStore.save(uid, sorted)
    }

    private suspend fun appendPage(page: FeedPage, requestedCursor: String) {
        val existing = _state.value.posts
        val muted = container.mutedUsersStore.mutedUids.value
        val keywords = container.mutedKeywordsStore.keywords.value
        val merged = withContext(Dispatchers.Default) {
            sortChronologically(existing + page.posts).filterNot { isMutedPost(it, muted, keywords) }
        }
        val nextCursor = page.nextCursor
        val noProgress = nextCursor.isNullOrBlank() ||
            nextCursor == requestedCursor ||
            nextCursor == cursor
        cursor = nextCursor
        _state.value = _state.value.copy(
            posts = merged,
            loadingMore = false,
            loadMoreError = null,
            endReached = !page.hasMore || noProgress || page.posts.isEmpty(),
            lastUpdated = System.currentTimeMillis()
        )
    }

    private fun handleError(error: Exception, initial: Boolean) {
        if (error is AuthenticationException) {
            _state.value = _state.value.copy(
                authExpired = true,
                error = authMessage(error),
                initialLoading = false,
                refreshing = false
            )
        } else {
            _state.value = _state.value.copy(
                error = if (initial || _state.value.posts.isEmpty()) errorMessage(error) else null,
                loadMoreError = if (_state.value.posts.isNotEmpty()) errorMessage(error) else null,
                initialLoading = false,
                refreshing = false
            )
        }
    }

    private fun sortChronologically(posts: List<WeiboPost>): List<WeiboPost> {
        return posts
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<WeiboPost> {
                    if (it.createdAtMillis > 0L) it.createdAtMillis else numericId(it.id)
                }.thenByDescending { numericId(it.id) }
            )
    }

    private fun numericId(id: String): Long = id.toLongOrNull() ?: 0L

    private fun errorMessage(error: Exception): String {
        return when (error) {
            is WeiboApiException -> error.message
            is IOException -> error.message ?: "网络连接失败，请检查网络后重试"
            else -> error.message ?: "加载失败，请重试"
        }
    }

    private fun authMessage(error: Exception): String {
        return (error as? AuthenticationException)?.message
            ?: "登录状态已过期，请重新登录"
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FeedViewModel(container) as T
                }
            }
    }
}
