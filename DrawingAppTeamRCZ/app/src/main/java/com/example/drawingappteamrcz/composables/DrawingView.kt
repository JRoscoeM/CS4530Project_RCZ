package com.example.drawingappteamrcz.composables

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.navigation.NavHostController
import com.example.drawingappteamrcz.DrawingViewModel
import com.example.drawingappteamrcz.drawing.BrushType
import com.example.drawingappteamrcz.drawing.DrawingPoint
import com.example.drawingappteamrcz.drawing.DrawingUiState

import kotlin.math.abs
import kotlin.math.roundToInt

val all_colors = mapOf(
    "Red" to Color.Red,
    "Blue" to Color.Blue,
    "Green" to Color.Green,
    "Yellow" to Color.Yellow,
    "Black" to Color.Black,
    "White" to Color.White,
    "Gray" to Color.Gray,
    "Cyan" to Color.Cyan,
    "Magenta" to Color.Magenta
)

var startPosition: DrawingPoint? = null
var endPosition: DrawingPoint? = null
const val AI_IMPORTED_DRAWING_URI_KEY = "ai_imported_drawing_uri"

@Composable
fun DrawingRoute(viewModel: DrawingViewModel, onFinished: () -> Unit = {}, myNav: NavHostController)
{
    val uiState by viewModel.uiState.collectAsState()

    DrawingView(
        vm = viewModel,
        nav = myNav,
        uiState = uiState,
        onPenSizeChanged = viewModel::setPenSize,
        onBrushMenuRequested = viewModel::openBrushMenu,
        onBrushMenuDismissed = viewModel::dismissBrushMenu,
        onColorMenuRequested = viewModel::openColorMenu,
        onColorMenuDismissed = viewModel::dismissColorMenu,
        onShapeSelected = viewModel::selectShape,
        onColorSelected = viewModel::selectColor,
        onStrokeStarted = viewModel::startStroke,
        onStrokeExtended = viewModel::extendStroke,
        onStrokeFinished = viewModel::finishStroke,
        onFinished = onFinished
    )
}

@Composable
fun DrawingView(
    vm: DrawingViewModel,
    nav: NavHostController,
    uiState: DrawingUiState,
    onPenSizeChanged: (Float) -> Unit,
    onBrushMenuRequested: () -> Unit,
    onBrushMenuDismissed: () -> Unit,
    onColorMenuRequested: () -> Unit,
    onColorMenuDismissed: () -> Unit,
    onShapeSelected: (BrushType) -> Unit,
    onColorSelected: (Color) -> Unit,
    onStrokeStarted: (DrawingPoint) -> Unit,
    onStrokeExtended: (DrawingPoint) -> Unit,
    onStrokeFinished: () -> Unit,
    onFinished: () -> Unit
)
{
    val importDrawingLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            vm.clearImportedImage()
            vm.importDrawing(it)
        }
    }

    val importImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            vm.importImage(it)
            nav.navigate("ai")
        }
    }

    // Records the canvas (including its white background) so it can be sent to the Vision API
    val canvasLayer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val canvasShape = RoundedCornerShape(12.dp)

    // TEMPORARY: plain-text display of Vision results
    uiState.visionResult?.let { result ->
        AlertDialog(
            onDismissRequest = vm::dismissVisionResult,
            confirmButton = {
                TextButton(onClick = vm::dismissVisionResult) { Text("OK") }
            },
            title = { Text("Detected objects") },
            text = {
                Text(result, modifier = Modifier.verticalScroll(rememberScrollState()))
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Back, name, save
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onFinished) {
                Text("Back")
            }
            OutlinedTextField(
                value = uiState.drawingName,
                onValueChange = vm::setDrawingName,
                label = { Text("Drawing name") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = vm::saveDrawing) {
                Text("Save")
            }
        }

        // Brush size
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Size ${uiState.penSize.toInt()}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.width(56.dp)
            )
            Slider(
                value = uiState.penSize,
                onValueChange = onPenSizeChanged,
                valueRange = 1f..100f,
                modifier = Modifier.weight(1f)
            )
        }

        // Tools and actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                OutlinedButton(onClick = onBrushMenuRequested) {
                    Text(uiState.selectedShape.label)
                }

                DropdownMenu(
                    expanded = uiState.showShapeMenu,
                    onDismissRequest = onBrushMenuDismissed
                ) {
                    BrushType.entries.forEach { brush ->
                        DropdownMenuItem(
                            text = { Text(brush.label) },
                            onClick = { onShapeSelected(brush) }
                        )
                    }
                }
            }

            Box {
                OutlinedButton(onClick = onColorMenuRequested) {
                    ColorSwatch(uiState.selectedColor)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        all_colors.entries.find { it.value == uiState.selectedColor }?.key
                            ?: "Color"
                    )
                }

                DropdownMenu(
                    expanded = uiState.showColorMenu,
                    onDismissRequest = onColorMenuDismissed
                ) {
                    all_colors.forEach { (name, color) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            leadingIcon = { ColorSwatch(color) },
                            onClick = { onColorSelected(color) }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    scope.launch {
                        // copy() converts a possible HARDWARE bitmap into one we can compress
                        val bitmap = canvasLayer.toImageBitmap().asAndroidBitmap()
                            .copy(Bitmap.Config.ARGB_8888, false)
                        vm.saveDrawingToCloud(bitmap)
                    }
                },
                enabled = !uiState.isSavingToCloud
            ) {
                Text(if (uiState.isSavingToCloud) "Saving…" else "Save to cloud")
            }
            OutlinedButton(
                onClick = {
                    importDrawingLauncher.launch(arrayOf("application/json"))
                }
            ) {
                Text("Import")
            }
            OutlinedButton(
                onClick = {
                    vm.exportDrawing(uiState.drawingName, uiState.strokes, uiState.importedImage)
                }
            ) {
                Text("Export")
            }
            OutlinedButton(
                onClick = {
                    importImageLauncher.launch("image/*")
                }
            ) {
                Text("Import image")
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        // copy() converts a possible HARDWARE bitmap into one we can compress
                        val bitmap = canvasLayer.toImageBitmap().asAndroidBitmap()
                            .copy(Bitmap.Config.ARGB_8888, false)
                        vm.detectObjects(bitmap)
                    }
                },
                enabled = !uiState.isDetecting
            ) {
                Text(if (uiState.isDetecting) "Detecting…" else "Detect")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(canvasShape)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, canvasShape)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        canvasLayer.record { this@drawWithContent.drawContent() }
                        drawLayer(canvasLayer)
                    }
                    .background(Color.White)
                    .pointerInput(uiState.selectedShape) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                startPosition = offset.toDrawingPoint()
                                endPosition = startPosition
                                if (uiState.selectedShape == BrushType.DRAW) {
                                    onStrokeStarted(startPosition!!)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                endPosition = change.position.toDrawingPoint()
                                if (uiState.selectedShape == BrushType.DRAW) {
                                    onStrokeExtended(endPosition!!)
                                }
                            },
                            onDragEnd = {
                                if (uiState.selectedShape == BrushType.DRAW) {
                                    onStrokeFinished()
                                } else {
                                    startPosition?.let { start ->
                                        endPosition?.let { end ->
                                            onStrokeStarted(start)
                                            onStrokeExtended(end)
                                            onStrokeFinished()
                                        }
                                    }
                                }
                                startPosition = null
                                endPosition = null
                            },
                            onDragCancel = {
                                if (uiState.selectedShape == BrushType.DRAW) {
                                    onStrokeFinished()
                                }
                                startPosition = null
                                endPosition = null
                            }
                        )
                    }
            ) {
                // Background image (e.g. a drawing opened from the cloud), scaled to fit
                uiState.importedImage?.let { bitmap ->
                    val image = bitmap.asImageBitmap()
                    val scale = minOf(size.width / image.width, size.height / image.height)
                    val drawWidth = (image.width * scale).roundToInt()
                    val drawHeight = (image.height * scale).roundToInt()
                    drawImage(
                        image = image,
                        dstOffset = IntOffset(
                            ((size.width - drawWidth) / 2f).roundToInt(),
                            ((size.height - drawHeight) / 2f).roundToInt()
                        ),
                        dstSize = IntSize(drawWidth, drawHeight)
                    )
                }
                uiState.strokes.forEach { stroke ->
                    stroke.points.zipWithNext().forEach { (start, end) ->
                        if (stroke.type == BrushType.LINE || stroke.type == BrushType.DRAW)
                        {
                            clipRect {
                                drawLine(
                                    color = stroke.color,
                                    start = Offset(start.x, start.y),
                                    end = Offset(end.x, end.y),
                                    strokeWidth = stroke.width,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        if (stroke.type == BrushType.CIRCLE)
                        {
                            clipRect {
                                drawCircle(
                                    color = stroke.color,
                                    center = Offset(start.x, start.y),
                                    radius = Offset(end.x - start.x, end.y - start.y).getDistance(),
                                    style = Stroke(width = stroke.width)
                                )
                            }
                        }
                        if (stroke.type == BrushType.RECTANGLE)
                        {
                            clipRect {
                                drawRect(
                                    color = stroke.color,
                                    topLeft = Offset(
                                        minOf(start.x, end.x),
                                        minOf(start.y, end.y)
                                    ),
                                    size = Size(
                                        abs(end.x - start.x),
                                        abs(end.y - start.y)
                                    ),
                                    style = Stroke(width = stroke.width)
                                )
                            }
                        }
                    }
                }
            }

            // Shown while uploading (Vision API, cloud backup) or downloading a cloud image
            if (uiState.isDetecting || uiState.isSavingToCloud || uiState.isImportingImage)
            {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }
    }
}

@Composable
private fun ColorSwatch(color: Color)
{
    Box(
        Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

private fun Offset.toDrawingPoint() = DrawingPoint(x = x, y = y)
