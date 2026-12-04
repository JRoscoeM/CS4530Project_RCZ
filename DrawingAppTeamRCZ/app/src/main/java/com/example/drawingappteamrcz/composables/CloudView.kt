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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.drawingappteamrcz.CloudCategory
import com.example.drawingappteamrcz.CloudDrawing
import com.example.drawingappteamrcz.CloudUiState
import com.example.drawingappteamrcz.CloudViewModel

@Composable
fun CloudView(viewModel: CloudViewModel, onFinished: () -> Unit) {
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, end = 24.dp)) {
            Button(onClick = onFinished) { Text("Back") }
            Text(
                "Cloud gallery",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp)
            )
        }
        TabRow(selectedTabIndex = selectedCategory.ordinal) {
            CloudCategory.entries.forEach { category ->
                Tab(selected = category == selectedCategory, onClick = { viewModel.selectCategory(category) }, text = {
                    Text(category.label, style = MaterialTheme.typography.labelMedium)
                })
            }
        }

        if (selectedCategory == CloudCategory.MY_IMAGES) {
            MyCloudImages(uiState, viewModel::refreshMyCloudImages, viewModel::loadThumbnail)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sharing will appear here next.")
            }
        }
    }
}

@Composable
private fun MyCloudImages(
    state: CloudUiState,
    onRefresh: () -> Unit,
    onLoadThumbnail: (CloudDrawing) -> Unit
) {
    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        state.error != null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.error, color = MaterialTheme.colorScheme.error)
            Button(onClick = onRefresh, modifier = Modifier.padding(top = 12.dp)) { Text("Retry") }
        }
        state.drawings.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No cloud drawings yet.")
            Button(onClick = onRefresh, modifier = Modifier.padding(top = 12.dp)) { Text("Refresh") }
        }
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Button(onClick = onRefresh, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 0.dp)) {
                    Text("Refresh")
                }
            }
            items(state.drawings, key = { it.id }) { drawing ->
                CloudDrawingCard(drawing, state.thumbnails[drawing.id], onLoadThumbnail)
            }
        }
    }
}

@Composable
private fun CloudDrawingCard(
    drawing: CloudDrawing,
    thumbnail: Bitmap?,
    onLoadThumbnail: (CloudDrawing) -> Unit
) {
    LaunchedEffect(drawing.id) { onLoadThumbnail(drawing) }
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
                    contentDescription = drawing.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                )
            }
            Text(drawing.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
