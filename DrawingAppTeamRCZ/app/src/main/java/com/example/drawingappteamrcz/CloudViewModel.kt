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
    val thumbnails: Map<String, Bitmap> = emptyMap(),
    val loadingThumbnailIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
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
        refreshMyCloudImages()
    }

    fun selectCategory(category: CloudCategory) {
        _selectedCategory.value = category
    }

    fun refreshMyCloudImages() {
        val user = Firebase.auth.currentUser
        if (user == null) {
            _uiState.update { it.copy(error = "Sign in to view cloud drawings.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { cloudBackupRepository.getMyBackups(user.uid) }
                .onSuccess { drawings ->
                    _uiState.update { it.copy(drawings = drawings, isLoading = false) }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(isLoading = false, error = error.message ?: "Could not load cloud drawings.")
                    }
                }
        }
    }

    fun loadThumbnail(drawing: CloudDrawing) {
        val state = _uiState.value
        if (drawing.id in state.thumbnails || drawing.id in state.loadingThumbnailIds) return

        _uiState.update { it.copy(loadingThumbnailIds = it.loadingThumbnailIds + drawing.id) }
        viewModelScope.launch {
            imageClient.downloadImage(drawing.imagePath).onSuccess { bitmap ->
                _uiState.update {
                    it.copy(
                        thumbnails = it.thumbnails + (drawing.id to bitmap),
                        loadingThumbnailIds = it.loadingThumbnailIds - drawing.id
                    )
                }
            }.onFailure {
                _uiState.update { state ->
                    state.copy(loadingThumbnailIds = state.loadingThumbnailIds - drawing.id)
                }
            }
        }
    }
}
