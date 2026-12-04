package com.example.drawingappteamrcz.composables

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.drawingappteamrcz.CloudCategory
import com.example.drawingappteamrcz.CloudDrawing
import com.example.drawingappteamrcz.CloudUiState
import com.example.drawingappteamrcz.CloudViewModel
import com.example.drawingappteamrcz.SharedDrawing

@Composable
fun CloudView(
    viewModel: CloudViewModel,
    onOpenDrawing: (imagePath: String, title: String) -> Unit,
    onFinished: () -> Unit
) {
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    var shareTarget by remember { mutableStateOf<CloudDrawing?>(null) }
    var receiverEmail by rememberSaveable { mutableStateOf("") }

    shareTarget?.let { drawing ->
        ShareDrawingDialog(
            drawing = drawing,
            receiverEmail = receiverEmail,
            isSharing = uiState.isSharing,
            onReceiverEmailChanged = { receiverEmail = it },
            onDismiss = { shareTarget = null },
            onConfirm = {
                viewModel.shareDrawing(drawing, receiverEmail)
                shareTarget = null
                receiverEmail = ""
            }
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, end = 24.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onFinished) {
                Text("Back")
            }
            Text("Cloud gallery", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 8.dp))
        }
        TabRow(selectedTabIndex = selectedCategory.ordinal) {
            CloudCategory.entries.forEach { category ->
                Tab(selected = category == selectedCategory, onClick = { viewModel.selectCategory(category) }, text = {
                    Text(category.label, style = MaterialTheme.typography.labelMedium)
                })
            }
        }

        uiState.message?.let { message ->
            Text(
                message,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }

        when (selectedCategory) {
            CloudCategory.MY_IMAGES -> MyCloudImages(
                state = uiState,
                onRefresh = viewModel::refreshCloudImages,
                onLoadThumbnail = viewModel::loadThumbnail,
                onShareRequested = { shareTarget = it },
                onOpenDrawing = onOpenDrawing
            )
            CloudCategory.SHARED_BY_ME -> SharedByMe(
                state = uiState,
                onRefresh = viewModel::refreshCloudImages,
                onLoadThumbnail = viewModel::loadThumbnail,
                onUnshare = viewModel::unshareDrawing,
                onOpenDrawing = onOpenDrawing
            )
            CloudCategory.SHARED_WITH_ME -> SharedWithMe(
                state = uiState,
                onRefresh = viewModel::refreshCloudImages,
                onLoadThumbnail = viewModel::loadThumbnail,
                onOpenDrawing = onOpenDrawing
            )
        }
    }
}

@Composable
private fun ShareDrawingDialog(
    drawing: CloudDrawing,
    receiverEmail: String,
    isSharing: Boolean,
    onReceiverEmailChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share ${drawing.title}") },
        text = {
            OutlinedTextField(
                value = receiverEmail,
                onValueChange = onReceiverEmailChanged,
                label = { Text("Recipient email") },
                singleLine = true
            )
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = receiverEmail.isNotBlank() && !isSharing) {
                Text("Share")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MyCloudImages(
    state: CloudUiState,
    onRefresh: () -> Unit,
    onLoadThumbnail: (String) -> Unit,
    onShareRequested: (CloudDrawing) -> Unit,
    onOpenDrawing: (imagePath: String, title: String) -> Unit
) {
    when {
        state.isLoading -> Loading()
        state.error != null -> ErrorState(state.error, onRefresh)
        state.drawings.isEmpty() -> EmptyState("No cloud drawings yet.", onRefresh)
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { RefreshButton(onRefresh) }
            items(state.drawings, key = { it.id }) { drawing ->
                CloudDrawingCard(
                    title = drawing.title,
                    imagePath = drawing.imagePath,
                    thumbnail = state.thumbnails[drawing.imagePath],
                    onLoadThumbnail = onLoadThumbnail,
                    detail = null,
                    onOpen = { onOpenDrawing(drawing.imagePath, drawing.title) },
                    actionLabel = "Share",
                    onAction = { onShareRequested(drawing) }
                )
            }
        }
    }
}

@Composable
private fun SharedByMe(
    state: CloudUiState,
    onRefresh: () -> Unit,
    onLoadThumbnail: (String) -> Unit,
    onUnshare: (SharedDrawing) -> Unit,
    onOpenDrawing: (imagePath: String, title: String) -> Unit
) {
    when {
        state.isLoading -> Loading()
        state.error != null -> ErrorState(state.error, onRefresh)
        state.sharedByMe.isEmpty() -> EmptyState("You have not shared any drawings.", onRefresh)
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { RefreshButton(onRefresh) }
            items(state.sharedByMe, key = { it.id }) { drawing ->
                CloudDrawingCard(
                    title = drawing.title,
                    imagePath = drawing.imagePath,
                    thumbnail = state.thumbnails[drawing.imagePath],
                    onLoadThumbnail = onLoadThumbnail,
                    detail = "Shared with ${drawing.receiverEmail}",
                    onOpen = { onOpenDrawing(drawing.imagePath, drawing.title) },
                    actionLabel = "Unshare",
                    onAction = { onUnshare(drawing) }
                )
            }
        }
    }
}

@Composable
private fun SharedWithMe(
    state: CloudUiState,
    onRefresh: () -> Unit,
    onLoadThumbnail: (String) -> Unit,
    onOpenDrawing: (imagePath: String, title: String) -> Unit
) {
    when {
        state.isLoading -> Loading()
        state.error != null -> ErrorState(state.error, onRefresh)
        state.sharedWithMe.isEmpty() -> EmptyState("No drawings have been shared with you.", onRefresh)
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { RefreshButton(onRefresh) }
            items(state.sharedWithMe, key = { it.id }) { drawing ->
                CloudDrawingCard(
                    title = drawing.title,
                    imagePath = drawing.imagePath,
                    thumbnail = state.thumbnails[drawing.imagePath],
                    onLoadThumbnail = onLoadThumbnail,
                    detail = "Shared by ${drawing.senderEmail}",
                    onOpen = { onOpenDrawing(drawing.imagePath, drawing.title) },
                    actionLabel = null,
                    onAction = null
                )
            }
        }
    }
}

@Composable
private fun CloudDrawingCard(
    title: String,
    imagePath: String,
    thumbnail: Bitmap?,
    onLoadThumbnail: (String) -> Unit,
    detail: String?,
    onOpen: (() -> Unit)?,
    actionLabel: String?,
    onAction: (() -> Unit)?
) {
    LaunchedEffect(imagePath) { onLoadThumbnail(imagePath) }
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            if (thumbnail == null) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            onOpen?.let {
                Button(onClick = it, modifier = Modifier.padding(top = 8.dp)) { Text("Open in Canvas") }
            }
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun ErrorState(error: String, onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(error, color = MaterialTheme.colorScheme.error)
        Button(onClick = onRefresh, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
    }
}

@Composable
private fun EmptyState(message: String, onRefresh: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message)
        Button(onClick = onRefresh, modifier = Modifier.padding(top = 12.dp)) { Text("Refresh") }
    }
}

@Composable
private fun RefreshButton(onRefresh: () -> Unit) {
    Button(onClick = onRefresh, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp)) { Text("Refresh") }
}
