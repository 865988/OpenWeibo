package com.openweibo.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openweibo.app.AppContainer
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.CommentCursor
import com.openweibo.app.data.WeiboApiException
import com.openweibo.app.data.WeiboComment
import com.openweibo.app.data.WeiboLike
import com.openweibo.app.data.WeiboRepost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

enum class DetailTab { Comments, Reposts, Likes }

data class CommentListState(
    val items: List<WeiboComment> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val total: Int = 0,
    val cursor: CommentCursor? = null,
    val endReached: Boolean = false,
    val started: Boolean = false
)

data class RepostListState(
    val items: List<WeiboRepost> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val total: Int = 0,
    val nextPage: Int = 1,
    val endReached: Boolean = false,
    val started: Boolean = false
)

data class LikeListState(
    val items: List<WeiboLike> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val total: Int = 0,
    val nextPage: Int = 1,
    val endReached: Boolean = false,
    val started: Boolean = false
)

data class DetailUiState(
    val tab: DetailTab = DetailTab.Comments,
    val comments: CommentListState = CommentListState(),
    val reposts: RepostListState = RepostListState(),
    val likes: LikeListState = LikeListState(),
    val postingComment: Boolean = false,
    val postingRepost: Boolean = false,
    val postLiked: Boolean = false,
    val postLikeDelta: Int = 0,
    val sortCommentsByTime: Boolean = false,
    val feedback: String? = null,
    val feedbackIsError: Boolean = false,
    val authExpired: Boolean = false,
    val commentResetToken: Int = 0
)

class PostDetailViewModel(
    private val container: AppContainer,
    private val statusId: String,
    initialLiked: Boolean = false,
    private val initialLikesCount: Int = 0
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState(postLiked = initialLiked))
    val state: StateFlow<DetailUiState> = _state.asStateFlow()

    private var commentsJob: Job? = null
    private var repostsJob: Job? = null
    private var likesJob: Job? = null

    fun loadCommentDraft(): String = container.draftStore.loadCommentDraft(statusId)
    fun saveCommentDraft(text: String) = container.draftStore.saveCommentDraft(statusId, text)
    fun clearCommentDraft() = container.draftStore.clearCommentDraft(statusId)

    fun start(initialTab: DetailTab) {
        _state.value = _state.value.copy(tab = initialTab, authExpired = false)
        when (initialTab) {
            DetailTab.Comments -> loadComments(refresh = true)
            DetailTab.Reposts -> loadReposts(refresh = true)
            DetailTab.Likes -> loadLikes(refresh = true)
        }
    }

    fun selectTab(tab: DetailTab) {
        if (_state.value.tab == tab) return
        _state.value = _state.value.copy(tab = tab)
        when (tab) {
            DetailTab.Comments -> if (!_state.value.comments.started) {
                loadComments(refresh = false)
            }

            DetailTab.Reposts -> if (!_state.value.reposts.started) {
                loadReposts(refresh = false)
            }

            DetailTab.Likes -> if (!_state.value.likes.started) {
                loadLikes(refresh = false)
            }
        }
    }

    fun toggleCommentSort() {
        _state.value = _state.value.copy(
            sortCommentsByTime = !_state.value.sortCommentsByTime
        )
    }

    fun togglePostLike() {
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val nextLiked = !_state.value.postLiked
        val nextDelta = if (nextLiked) _state.value.postLikeDelta + 1 else _state.value.postLikeDelta - 1
        val syncedLikesCount = (initialLikesCount + nextDelta).coerceAtLeast(0)
        _state.value = _state.value.copy(
            postLiked = nextLiked,
            postLikeDelta = nextDelta
        )
        container.postChanges.tryEmit(
            com.openweibo.app.data.PostChange.LikeToggled(statusId, nextLiked, syncedLikesCount)
        )
        viewModelScope.launch {
            try {
                container.api.setPostLike(session, statusId, like = nextLiked)
                if (_state.value.tab == DetailTab.Likes || _state.value.likes.started) {
                    loadLikes(refresh = true)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: AuthenticationException) {
                val revertedDelta = if (nextLiked) nextDelta - 1 else nextDelta + 1
                _state.value = _state.value.copy(
                    postLiked = !nextLiked,
                    postLikeDelta = revertedDelta,
                    authExpired = true
                )
                container.postChanges.tryEmit(
                    com.openweibo.app.data.PostChange.LikeToggled(
                        statusId,
                        !nextLiked,
                        (initialLikesCount + revertedDelta).coerceAtLeast(0)
                    )
                )
            } catch (error: Exception) {
                val revertedDelta = if (nextLiked) nextDelta - 1 else nextDelta + 1
                _state.value = _state.value.copy(
                    postLiked = !nextLiked,
                    postLikeDelta = revertedDelta,
                    feedback = errorMessage(error, if (nextLiked) "点赞失败" else "取消点赞失败"),
                    feedbackIsError = true
                )
                container.postChanges.tryEmit(
                    com.openweibo.app.data.PostChange.LikeToggled(
                        statusId,
                        !nextLiked,
                        (initialLikesCount + revertedDelta).coerceAtLeast(0)
                    )
                )
            }
        }
    }

    fun toggleCommentLike(commentId: String, currentLiked: Boolean? = null) {
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val current = _state.value.comments
        val existing = current.items.firstOrNull { it.id == commentId }
            ?: current.items.asSequence().flatMap { it.replies.asSequence() }.firstOrNull { it.id == commentId }
        val wasLiked = currentLiked ?: existing?.liked ?: false
        val nextLiked = !wasLiked

        fun applyLikeState(items: List<WeiboComment>, liked: Boolean): List<WeiboComment> {
            return items.map { item ->
                when {
                    item.id == commentId -> item.copy(
                        liked = liked,
                        likeCount = (item.likeCount + if (liked) 1 else -1).coerceAtLeast(0)
                    )
                    item.replies.any { it.id == commentId } -> item.copy(
                        replies = item.replies.map { reply ->
                            if (reply.id == commentId) {
                                reply.copy(
                                    liked = liked,
                                    likeCount = (reply.likeCount + if (liked) 1 else -1).coerceAtLeast(0)
                                )
                            } else {
                                reply
                            }
                        }
                    )
                    else -> item
                }
            }
        }

        _state.value = _state.value.copy(
            comments = current.copy(items = applyLikeState(current.items, nextLiked))
        )
        viewModelScope.launch {
            try {
                container.api.setCommentLike(session, commentId, like = nextLiked)
            } catch (error: CancellationException) {
                throw error
            } catch (error: AuthenticationException) {
                val latest = _state.value.comments
                _state.value = _state.value.copy(
                    comments = latest.copy(items = applyLikeState(latest.items, wasLiked)),
                    authExpired = true
                )
            } catch (error: Exception) {
                val latest = _state.value.comments
                _state.value = _state.value.copy(
                    comments = latest.copy(items = applyLikeState(latest.items, wasLiked)),
                    feedback = errorMessage(error, if (nextLiked) "点赞评论失败" else "取消点赞失败"),
                    feedbackIsError = true
                )
            }
        }
    }

    suspend fun fetchCommentReplies(
        commentId: String,
        cursor: CommentCursor? = null
    ): com.openweibo.app.data.CommentPage {
        val session = container.sessionManager.current
            ?: throw AuthenticationException("登录状态已过期，请重新登录")
        return container.api.fetchCommentReplies(session, commentId, cursor)
    }

    fun deleteComment(comment: WeiboComment) {
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        viewModelScope.launch {
            try {
                container.api.deleteComment(session, comment.id)
                val current = _state.value.comments
                val filtered = current.items
                    .filterNot { it.id == comment.id }
                    .map { item ->
                        if (item.replies.any { it.id == comment.id }) {
                            item.copy(
                                replies = item.replies.filterNot { it.id == comment.id },
                                replyCount = (item.replyCount - 1).coerceAtLeast(0)
                            )
                        } else {
                            item
                        }
                    }
                _state.value = _state.value.copy(
                    comments = current.copy(
                        items = filtered,
                        total = (current.total - 1).coerceAtLeast(filtered.size)
                    ),
                    feedback = "评论已删除",
                    feedbackIsError = false
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    authExpired = auth,
                    feedback = errorMessage(error, "删除评论失败，请重试"),
                    feedbackIsError = true
                )
            }
        }
    }

    fun refresh(fromPull: Boolean = true) {
        when (_state.value.tab) {
            DetailTab.Comments -> loadComments(refresh = true, showPullRefresh = fromPull)
            DetailTab.Reposts -> loadReposts(refresh = true, showPullRefresh = fromPull)
            DetailTab.Likes -> loadLikes(refresh = true, showPullRefresh = fromPull)
        }
    }

    fun loadMore() {
        when (_state.value.tab) {
            DetailTab.Comments -> loadMoreComments()
            DetailTab.Reposts -> loadMoreReposts()
            DetailTab.Likes -> loadMoreLikes()
        }
    }

    fun submitComment(
        text: String,
        alsoRepost: Boolean = false,
        replyTo: WeiboComment? = null
    ) {
        val content = text.trim()
        if (content.isBlank() || _state.value.postingComment) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        _state.value = _state.value.copy(postingComment = true, feedback = null)
        viewModelScope.launch {
            try {
                val comment = if (replyTo != null) {
                    container.api.replyComment(
                        session = session,
                        statusId = statusId,
                        commentId = replyTo.id,
                        content = content,
                        alsoRepost = alsoRepost
                    )
                } else {
                    container.api.postComment(
                        session = session,
                        statusId = statusId,
                        content = content,
                        alsoRepost = alsoRepost
                    )
                }
                val current = _state.value
                val comments = current.comments
                val newItems = when {
                    comment != null && replyTo != null -> {
                        comments.items.map { item ->
                            if (item.id == replyTo.id || item.replies.any { it.id == replyTo.id }) {
                                item.copy(
                                    replies = (item.replies + comment).distinctBy { it.id },
                                    replyCount = item.replyCount + 1
                                )
                            } else {
                                item
                            }
                        }
                    }

                    comment != null -> {
                        (listOf(comment) + comments.items).distinctBy { it.id }
                    }

                    else -> comments.items
                }
                val newTotal = when {
                    comments.total > 0 -> comments.total + 1
                    comment != null -> maxOf(newItems.size, 1)
                    else -> comments.total
                }
                val feedbackMsg = when {
                    replyTo != null && alsoRepost -> "回复已发布并同步转发"
                    replyTo != null -> "回复已发布"
                    alsoRepost -> "评论已发布并同步转发"
                    else -> "评论已发布"
                }
                _state.value = current.copy(
                    postingComment = false,
                    comments = comments.copy(
                        items = newItems,
                        total = newTotal,
                        started = true
                    ),
                    commentResetToken = current.commentResetToken + 1,
                    feedback = feedbackMsg,
                    feedbackIsError = false
                )
                if (comment == null) {
                    loadComments(refresh = true)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    postingComment = false,
                    authExpired = auth,
                    feedback = errorMessage(error, "评论发送失败，请重试"),
                    feedbackIsError = true
                )
            }
        }
    }

    fun submitRepost(text: String, alsoComment: Boolean = false) {
        if (_state.value.postingRepost) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        _state.value = _state.value.copy(postingRepost = true, feedback = null)
        viewModelScope.launch {
            try {
                container.api.repostStatus(session, statusId, text, alsoComment = alsoComment)
                _state.value = _state.value.copy(
                    postingRepost = false,
                    feedback = if (alsoComment) "已转发并同步评论" else "已转发这条微博",
                    feedbackIsError = false
                )
                if (_state.value.tab == DetailTab.Reposts || _state.value.reposts.started) {
                    loadReposts(refresh = true)
                }
                if (alsoComment) {
                    loadComments(refresh = true)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    postingRepost = false,
                    authExpired = auth,
                    feedback = errorMessage(error, "转发失败，请重试"),
                    feedbackIsError = true
                )
            }
        }
    }

    fun consumeFeedback() {
        _state.value = _state.value.copy(feedback = null)
    }

    private fun loadComments(refresh: Boolean, showPullRefresh: Boolean = false) {
        if (commentsJob?.isActive == true) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val current = _state.value.comments
        _state.value = _state.value.copy(
            comments = current.copy(
                loading = true,
                refreshing = showPullRefresh,
                error = null,
                loadMoreError = null
            ),
            authExpired = false
        )
        commentsJob = viewModelScope.launch {
            try {
                val page = container.api.fetchComments(session, statusId, null)
                val latest = _state.value.comments
                val items = page.comments.distinctBy { it.id }
                _state.value = _state.value.copy(
                    comments = latest.copy(
                        items = items,
                        loading = false,
                        refreshing = false,
                        error = null,
                        loadMoreError = null,
                        total = if (page.total > 0) page.total else items.size,
                        cursor = page.nextCursor,
                        endReached = !page.hasMore,
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                val latest = _state.value.comments
                _state.value = _state.value.copy(
                    comments = latest.copy(
                        loading = false,
                        refreshing = false,
                        error = if (auth) null else errorMessage(error, "评论加载失败，请重试"),
                        started = true
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun loadMoreComments() {
        if (commentsJob?.isActive == true) return
        val current = _state.value.comments
        if (current.loading || current.loadingMore || current.endReached) return
        val cursor = current.cursor ?: return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        _state.value = _state.value.copy(
            comments = current.copy(loadingMore = true, loadMoreError = null)
        )
        commentsJob = viewModelScope.launch {
            try {
                val page = container.api.fetchComments(session, statusId, cursor)
                val latest = _state.value.comments
                val items = (latest.items + page.comments).distinctBy { it.id }
                val sameCursor = page.nextCursor?.maxId == cursor.maxId
                val added = items.size - latest.items.size
                _state.value = _state.value.copy(
                    comments = latest.copy(
                        items = items,
                        loadingMore = false,
                        loadMoreError = null,
                        total = if (page.total > 0) page.total else latest.total,
                        cursor = page.nextCursor,
                        endReached = !page.hasMore || page.comments.isEmpty() ||
                            sameCursor || added == 0,
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    comments = _state.value.comments.copy(
                        loadingMore = false,
                        loadMoreError = if (auth) null else errorMessage(error, "加载更多评论失败")
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun loadReposts(refresh: Boolean, showPullRefresh: Boolean = false) {
        if (repostsJob?.isActive == true) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val current = _state.value.reposts
        val page = if (refresh) 1 else current.nextPage.coerceAtLeast(1)
        _state.value = _state.value.copy(
            reposts = current.copy(
                loading = true,
                refreshing = showPullRefresh,
                loadingMore = false,
                error = null,
                loadMoreError = null
            ),
            authExpired = false
        )
        repostsJob = viewModelScope.launch {
            try {
                val result = container.api.fetchReposts(session, statusId, page)
                val latest = _state.value.reposts
                val items = if (page == 1) {
                    result.reposts.distinctBy { it.id }
                } else {
                    (latest.items + result.reposts).distinctBy { it.id }
                }
                _state.value = _state.value.copy(
                    reposts = latest.copy(
                        items = items,
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        loadMoreError = null,
                        total = if (result.total > 0) result.total else latest.total,
                        nextPage = page + 1,
                        endReached = !result.hasMore || result.reposts.isEmpty(),
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                val latest = _state.value.reposts
                _state.value = _state.value.copy(
                    reposts = latest.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = if (auth) null else errorMessage(error, "转发列表加载失败，请重试"),
                        started = true
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun loadMoreReposts() {
        if (repostsJob?.isActive == true) return
        val current = _state.value.reposts
        if (current.loading || current.loadingMore || current.endReached) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val page = current.nextPage
        _state.value = _state.value.copy(
            reposts = current.copy(loadingMore = true, loadMoreError = null)
        )
        repostsJob = viewModelScope.launch {
            try {
                val result = container.api.fetchReposts(session, statusId, page)
                val latest = _state.value.reposts
                val items = (latest.items + result.reposts).distinctBy { it.id }
                val added = items.size - latest.items.size
                _state.value = _state.value.copy(
                    reposts = latest.copy(
                        items = items,
                        loadingMore = false,
                        loadMoreError = null,
                        total = if (result.total > 0) result.total else latest.total,
                        nextPage = page + 1,
                        endReached = !result.hasMore || result.reposts.isEmpty() || added == 0,
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    reposts = _state.value.reposts.copy(
                        loadingMore = false,
                        loadMoreError = if (auth) null else errorMessage(error, "加载更多转发失败")
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun loadLikes(refresh: Boolean, showPullRefresh: Boolean = false) {
        if (likesJob?.isActive == true) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val current = _state.value.likes
        val page = if (refresh) 1 else current.nextPage.coerceAtLeast(1)
        _state.value = _state.value.copy(
            likes = current.copy(
                loading = true,
                refreshing = showPullRefresh,
                loadingMore = false,
                error = null,
                loadMoreError = null
            ),
            authExpired = false
        )
        likesJob = viewModelScope.launch {
            try {
                val result = container.api.fetchLikes(session, statusId, page)
                val latest = _state.value.likes
                val items = if (page == 1) {
                    result.likes.distinctBy { it.user.id.ifBlank { it.id } }
                } else {
                    (latest.items + result.likes).distinctBy { it.user.id.ifBlank { it.id } }
                }
                _state.value = _state.value.copy(
                    likes = latest.copy(
                        items = items,
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = null,
                        loadMoreError = null,
                        total = if (result.total > 0) result.total else latest.total,
                        nextPage = page + 1,
                        endReached = !result.hasMore || result.likes.isEmpty(),
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                val latest = _state.value.likes
                _state.value = _state.value.copy(
                    likes = latest.copy(
                        loading = false,
                        refreshing = false,
                        loadingMore = false,
                        error = if (auth) null else errorMessage(error, "点赞列表加载失败，请重试"),
                        started = true
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun loadMoreLikes() {
        if (likesJob?.isActive == true) return
        val current = _state.value.likes
        if (current.loading || current.loadingMore || current.endReached) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        val page = current.nextPage
        _state.value = _state.value.copy(
            likes = current.copy(loadingMore = true, loadMoreError = null)
        )
        likesJob = viewModelScope.launch {
            try {
                val result = container.api.fetchLikes(session, statusId, page)
                val latest = _state.value.likes
                val items = (latest.items + result.likes).distinctBy { it.user.id.ifBlank { it.id } }
                val added = items.size - latest.items.size
                _state.value = _state.value.copy(
                    likes = latest.copy(
                        items = items,
                        loadingMore = false,
                        loadMoreError = null,
                        total = if (result.total > 0) result.total else latest.total,
                        nextPage = page + 1,
                        endReached = !result.hasMore || result.likes.isEmpty() || added == 0,
                        started = true
                    )
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    likes = _state.value.likes.copy(
                        loadingMore = false,
                        loadMoreError = if (auth) null else errorMessage(error, "加载更多点赞失败")
                    ),
                    authExpired = auth
                )
            }
        }
    }

    private fun errorMessage(error: Exception, fallback: String): String {
        return when (error) {
            is WeiboApiException -> error.message
            is IOException -> error.message ?: fallback
            else -> error.message ?: fallback
        }
    }

    companion object {
        fun factory(
            container: AppContainer,
            statusId: String,
            initialLiked: Boolean = false,
            initialLikesCount: Int = 0
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PostDetailViewModel(container, statusId, initialLiked, initialLikesCount) as T
                }
            }
    }
}
