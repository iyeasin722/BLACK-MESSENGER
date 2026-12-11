package com.example.firebase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudCollectionState<out T> {
    data object Loading : CloudCollectionState<Nothing>
    data class Success<T>(val items: List<T>) : CloudCollectionState<T>
    data class Error(val message: String) : CloudCollectionState<Nothing>
}

class FirebaseCloudSyncViewModel(
    private val uid: String,
    private val repository: FirebaseCloudRepository
) : ViewModel() {

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    val bookmarksState: StateFlow<CloudCollectionState<CloudBookmark>> =
        repository.observeBookmarks(uid)
            .map<List<CloudBookmark>, CloudCollectionState<CloudBookmark>> { CloudCollectionState.Success(it) }
            .catch { cause ->
                val unwrapped = if (cause is CancellationException && cause.cause is FirebaseFirestoreException) {
                    cause.cause!!
                } else {
                    cause
                }
                if (unwrapped is CancellationException) throw unwrapped
                emit(CloudCollectionState.Error(unwrapped.message ?: "Failed to load cloud bookmarks."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudCollectionState.Loading
            )

    val miniAppsState: StateFlow<CloudCollectionState<PinnedMiniApp>> =
        repository.observePinnedMiniApps(uid)
            .map<List<PinnedMiniApp>, CloudCollectionState<PinnedMiniApp>> { CloudCollectionState.Success(it) }
            .catch { cause ->
                val unwrapped = if (cause is CancellationException && cause.cause is FirebaseFirestoreException) {
                    cause.cause!!
                } else {
                    cause
                }
                if (unwrapped is CancellationException) throw unwrapped
                emit(CloudCollectionState.Error(unwrapped.message ?: "Failed to load pinned Mini Apps."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CloudCollectionState.Loading
            )

    fun clearActionError() {
        _actionError.value = null
    }

    fun addBookmark(title: String, note: String?, link: String?, category: String, pinned: Boolean) {
        viewModelScope.launch {
            runCatching {
                repository.createBookmark(uid, title, note, link, category, pinned)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Unable to save bookmark."
            }
        }
    }

    fun toggleBookmarkPinned(item: CloudBookmark) {
        viewModelScope.launch {
            runCatching {
                repository.toggleBookmarkPinned(uid, item.id, !item.pinned)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Unable to update pin state."
            }
        }
    }

    fun deleteBookmark(bookmarkId: String) {
        viewModelScope.launch {
            runCatching {
                repository.deleteBookmark(uid, bookmarkId)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Unable to delete bookmark."
            }
        }
    }

    fun pinMiniApp(botUsername: String, title: String, startParam: String?) {
        viewModelScope.launch {
            runCatching {
                repository.pinMiniApp(uid, botUsername, title, startParam)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Unable to pin Mini App."
            }
        }
    }

    fun deleteMiniApp(appId: String) {
        viewModelScope.launch {
            runCatching {
                repository.deletePinnedMiniApp(uid, appId)
            }.onFailure { err ->
                _actionError.value = err.message ?: "Unable to remove pinned Mini App."
            }
        }
    }

    companion object {
        fun provideFactory(
            uid: String,
            repository: FirebaseCloudRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FirebaseCloudSyncViewModel(uid, repository) as T
            }
        }
    }
}
