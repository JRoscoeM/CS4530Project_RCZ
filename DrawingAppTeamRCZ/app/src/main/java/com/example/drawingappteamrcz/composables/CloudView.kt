package com.example.drawingappteamrcz.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.drawingappteamrcz.CloudCategory
import com.example.drawingappteamrcz.CloudViewModel

@Composable
fun CloudView(viewModel: CloudViewModel, onFinished: () -> Unit) {
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, end = 24.dp)) {
            Button(onClick = onFinished) {
                Text("Back")
            }
            Text("Cloud gallery", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
        }
        TabRow(selectedTabIndex = selectedCategory.ordinal) {
            CloudCategory.entries.forEach { category ->
                Tab(selected = category == selectedCategory, onClick = { viewModel.selectCategory(category) }, text = {
                    Text(category.label, style = MaterialTheme.typography.labelMedium)
                })
            }
        }
    }
}
