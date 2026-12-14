package com.openweibo.app.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.openweibo.app.AppContainer
import com.openweibo.app.data.AuthenticationException
import com.openweibo.app.data.PostChange
import com.openweibo.app.data.WeiboApiException
import com.openweibo.app.data.WeiboPost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

data class FavoritesUiState(
    val posts: List<WeiboPost> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val loadMoreError: String? = null,
    val nextPage: Int = 1,
    val endReached: Boolean = false,
    val authExpired: Boolean = false
)

class FavoritesViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _state = MutableStateFlow(FavoritesUiState())
    val state: StateFlow<FavoritesUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var started = false

    init {
        viewModelScope.launch {
            container.postChanges.collect { change ->
                _state.value = when (change) {
                    is PostChange.Deleted -> _state.value.copy(
                        posts = _state.value.posts.filterNot { it.id == change.id }
                    )
                    is PostChange.Edited -> _state.value.copy(
                        posts = _state.value.posts.map { post ->
                            if (post.id == change.post.id) change.post else post
                        }
                    )
                    is PostChange.LikeToggled -> _state.value.copy(
                        posts = _state.value.posts.map { post ->
                            if (post.id == change.postId) {
                                post.copy(liked = change.liked, likesCount = change.likesCount)
                            } else post
                        }
                    )
                    is PostChange.FavoriteToggled -> {
                        if (!change.favorited) {
                            _state.value.copy(
                                posts = _state.value.posts.filterNot { it.id == change.postId }
                            )
                        } else {
                            _state.value.copy(
                                posts = _state.value.posts.map { post ->
                                    if (post.id == change.postId) post.copy(favorited = true) else post
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    fun start() {
        if (started && _state.value.error == null && !_state.value.authExpired) return
        started = true
        refresh(fromPull = false)
    }

    fun refresh(fromPull: Boolean = true) {
        if (loadJob?.isActive == true) return
        val session = container.sessionManager.current ?: run {
            _state.value = _state.value.copy(authExpired = true)
            return
        }
        _state.value = _state.value.copy(
            loading = !fromPull && _state.value.posts.isEmpty(),
            refreshing = fromPull,
            loadingMore = false,
            error = null,
            loadMoreError = null,
            authExpired = false
        )
        loadJob = viewModelScope.launch {
            try {
                val page = container.api.fetchFavorites(session, page = 1)
                _state.value = _state.value.copy(
                    posts = page.posts,
                    loading = false,
                    refreshing = false,
                    nextPage = 2,
                    endReached = !page.hasMore || page.posts.isEmpty(),
                    error = null
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    loading = false,
                    refreshing = false,
                    authExpired = auth,
                    error = if (auth) null else errorMessage(error, "收藏列表加载失败，请重试")
                )
            }
        }
    }

    fun loadMore() {
        if (loadJob?.isActive == true) return
        val current = _state.value
        if (current.loading || current.refreshing || current.loadingMore || current.endReached) return
        val session = container.sessionManager.current ?: run {
            _state.value = current.copy(authExpired = true)
            return
        }
        val pageNum = current.nextPage
        _state.value = current.copy(loadingMore = true, loadMoreError = null)
        loadJob = viewModelScope.launch {
            try {
                val page = container.api.fetchFavorites(session, page = pageNum)
                val latest = _state.value
                val merged = (latest.posts + page.posts).distinctBy { it.id }
                val added = merged.size - latest.posts.size
                _state.value = latest.copy(
                    posts = merged,
                    loadingMore = false,
                    nextPage = pageNum + 1,
                    endReached = !page.hasMore || page.posts.isEmpty() || added == 0,
                    loadMoreError = null
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                val auth = error is AuthenticationException
                _state.value = _state.value.copy(
                    loadingMore = false,
                    authExpired = auth,
                    loadMoreError = if (auth) null else errorMessage(error, "加载更多收藏失败")
                )
            }
        }
    }

    private fun errorMessage(error: Exception, fallback: String): String = when (error) {
        is WeiboApiException -> error.message
        is IOException -> error.message ?: fallback
        else -> error.message ?: fallback
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FavoritesViewModel(container) as T
            }
    }
}
