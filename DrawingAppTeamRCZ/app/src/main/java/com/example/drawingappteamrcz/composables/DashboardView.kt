package com.example.drawingappteamrcz.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.drawingappteamrcz.DrawingEntity
import com.example.drawingappteamrcz.DrawingViewModel

@Composable
fun DashboardView(myVM: DrawingViewModel,
                  onNewDrawing: () -> Unit,
                  onOpenCloud: () -> Unit,
                  onSignOut: () -> Unit,
                  onOpenDrawing: (DrawingEntity) -> Unit)
{
    val drawings by myVM.getDrawings().collectAsState(initial = emptyList())
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "My drawings",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onOpenCloud) { Text("Cloud") }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }
            if (drawings.isEmpty())
            {
                EmptyDrawingsMessage(Modifier.weight(1f))
            } else
            {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(drawings, key = { it.id }) { drawing ->
                        DrawingThumbnail(
                            drawing = drawing,
                            onClick = { onOpenDrawing(drawing) }
                        )
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onNewDrawing,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
        ) { Text("New drawing") }
    }
}

@Composable
private fun EmptyDrawingsMessage(modifier: Modifier)
{
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("No saved drawings yet", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Tap New drawing to get started.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DrawingThumbnail(
    drawing: DrawingEntity,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = drawing.name.ifBlank { "Untitled" },
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
