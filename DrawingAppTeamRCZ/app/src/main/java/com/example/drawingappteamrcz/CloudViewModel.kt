package com.example.drawingappteamrcz

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drawingappteamrcz.HTTPClient.KtorImageClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CloudCategory(val label: String) {
    MY_IMAGES("My Cloud Images"),
    SHARED_BY_ME("Shared by Me"),
    SHARED_WITH_ME("Shared with Me")
}

data class CloudUiState(
    val drawings: List<CloudDrawing> = emptyList(),
    val sharedByMe: List<SharedDrawing> = emptyList(),
    val sharedWithMe: List<SharedDrawing> = emptyList(),
    val thumbnails: Map<String, Bitmap> = emptyMap(),
    val loadingThumbnailPaths: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isSharing: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

object CloudViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as DrawingApplication
            CloudViewModel(application.cloudBackupRepository, application.ktorImageClient)
        }
    }
}

class CloudViewModel(
    private val cloudBackupRepository: CloudBackupRepository,
    private val imageClient: KtorImageClient
) : ViewModel() {
    private val _selectedCategory = MutableStateFlow(CloudCategory.MY_IMAGES)
    private val _uiState = MutableStateFlow(CloudUiState())

    val selectedCategory = _selectedCategory.asStateFlow()
    val uiState = _uiState.asStateFlow()

    init {
        refreshCloudImages()
    }

    fun selectCategory(category: CloudCategory) {
        _selectedCategory.value = category
    }

    fun refreshCloudImages() {
        val user = Firebase.auth.currentUser
        val userEmail = user?.email?.trim()?.lowercase()
        if (user == null || userEmail.isNullOrBlank()) {
            _uiState.update { it.copy(error = "Sign in with an email account to view cloud drawings.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching {
                CloudLists(
                    mine = cloudBackupRepository.getMyBackups(user.uid),
                    sent = cloudBackupRepository.getSharedByMe(user.uid),
                    received = cloudBackupRepository.getSharedWithMe(userEmail)
                )
            }.onSuccess { lists ->
                _uiState.update {
                    it.copy(
                        drawings = lists.mine,
                        sharedByMe = lists.sent,
                        sharedWithMe = lists.received,
                        isLoading = false
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isLoading = false, error = error.message ?: "Could not load cloud drawings.")
                }
            }
        }
    }

    fun shareDrawing(drawing: CloudDrawing, receiverEmail: String) {
        val user = Firebase.auth.currentUser
        val senderEmail = user?.email?.trim()?.lowercase()
        if (user == null || senderEmail.isNullOrBlank()) {
            _uiState.update { it.copy(error = "Sign in with an email account before sharing.") }
            return
        }

        _uiState.update { it.copy(isSharing = true, message = null, error = null) }
        viewModelScope.launch {
            runCatching {
                cloudBackupRepository.shareDrawing(drawing, user.uid, senderEmail, receiverEmail)
            }.onSuccess {
                _uiState.update { it.copy(isSharing = false, message = "Drawing shared with ${receiverEmail.trim()}.") }
                refreshCloudImages()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(isSharing = false, error = error.message ?: "Could not share drawing.")
                }
            }
        }
    }

    fun unshareDrawing(sharedDrawing: SharedDrawing) {
        val user = Firebase.auth.currentUser ?: return
        if (sharedDrawing.senderId != user.uid) {
            _uiState.update { it.copy(error = "Only the sender can unshare a drawing.") }
            return
        }

        _uiState.update { it.copy(isSharing = true, message = null, error = null) }
        viewModelScope.launch {
            runCatching { cloudBackupRepository.unshare(sharedDrawing.id) }
                .onSuccess {
                    _uiState.update { it.copy(isSharing = false, message = "Drawing is no longer shared.") }
                    refreshCloudImages()
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isSharing = false, error = error.message ?: "Could not unshare drawing.")
                    }
                }
        }
    }

    fun loadThumbnail(imagePath: String) {
        val state = _uiState.value
        if (imagePath in state.thumbnails || imagePath in state.loadingThumbnailPaths) return

        _uiState.update { it.copy(loadingThumbnailPaths = it.loadingThumbnailPaths + imagePath) }
        viewModelScope.launch {
            imageClient.downloadImage(imagePath).onSuccess { bitmap ->
                _uiState.update {
                    it.copy(
                        thumbnails = it.thumbnails + (imagePath to bitmap),
                        loadingThumbnailPaths = it.loadingThumbnailPaths - imagePath
                    )
                }
            }.onFailure {
                _uiState.update { state ->
                    state.copy(loadingThumbnailPaths = state.loadingThumbnailPaths - imagePath)
                }
            }
        }
    }

    private data class CloudLists(
        val mine: List<CloudDrawing>,
        val sent: List<SharedDrawing>,
        val received: List<SharedDrawing>
    )
}
