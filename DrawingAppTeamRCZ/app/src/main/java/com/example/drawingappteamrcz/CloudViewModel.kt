package com.example.drawingappteamrcz

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CloudCategory(val label: String) {
    MY_IMAGES("My Cloud Images"),
    SHARED_BY_ME("Shared by Me"),
    SHARED_WITH_ME("Shared with Me")
}

class CloudViewModel : ViewModel() {
    private val _selectedCategory = MutableStateFlow(CloudCategory.MY_IMAGES)
    val selectedCategory = _selectedCategory.asStateFlow()

    fun selectCategory(category: CloudCategory) {
        _selectedCategory.value = category
    }
}

