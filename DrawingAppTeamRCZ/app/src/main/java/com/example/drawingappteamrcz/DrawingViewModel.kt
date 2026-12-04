package com.example.drawingappteamrcz

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drawingappteamrcz.HTTPClient.VisionService
import com.example.drawingappteamrcz.HTTPClient.KtorImageClient
import com.example.drawingappteamrcz.HTTPClient.toUserMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.drawingappteamrcz.drawing.BrushType
import com.example.drawingappteamrcz.drawing.DrawingPoint
import com.example.drawingappteamrcz.drawing.DrawingUiState
import com.example.drawingappteamrcz.drawing.Stroke
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import kotlin.math.roundToInt
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream

// TODO type of Drawing
@Serializable
data class StoredDrawing(
    val name: String,
    val strokes: List<StoredStroke>,
    val backgroundImageBase64: String? = null
)

@Serializable
data class StoredPoint(
    val x: Float,
    val y: Float
)

@Serializable
data class StoredStroke(
    val points: List<StoredPoint>,
    val width: Float,
    val brushType: String,
    val colorArgb: Int
)
//TODO this may be useful later
//object APIClient {
//    val client = HttpClient(Android) {
//        install(ContentNegotiation) {
//            json(Json{ ignoreUnknownKeys = true })
//        }
//    }
//}


private val drawingJson = Json {
    ignoreUnknownKeys = true
}

fun encodeDrawing(
    strokes: List<Stroke>,
    name: String = "",
    backgroundImage: Bitmap? = null
): String
{
    val storedStrokes = strokes.map { stroke ->
        StoredStroke(
            points = stroke.points.map { point ->
                StoredPoint(point.x, point.y)
            },
            width = stroke.width,
            brushType = stroke.type.name,
            colorArgb = stroke.color.toArgb()
        )
    }
    return drawingJson.encodeToString(
        StoredDrawing(
            name = name,
            strokes = storedStrokes,
            backgroundImageBase64 = backgroundImage?.toBase64Png()
        )
    )
}

fun decodeDrawing(jsonData: String): List<Stroke>
{
    return decodeStoredDrawing(jsonData).strokes.toDrawingStrokes()
}

private fun decodeStoredDrawing(jsonData: String): StoredDrawing {
    // Older locally saved drawings stored only a JSON array of strokes. Keep them readable.
    return runCatching { drawingJson.decodeFromString<StoredDrawing>(jsonData) }
        .getOrElse {
            StoredDrawing(
                name = "",
                strokes = drawingJson.decodeFromString<List<StoredStroke>>(jsonData)
            )
        }
}

private fun List<StoredStroke>.toDrawingStrokes(): List<Stroke> = map { stroke ->
        Stroke(
            points = stroke.points.map { point ->
                DrawingPoint(point.x, point.y)
            },
            width = stroke.width,
            type = BrushType.valueOf(stroke.brushType),
            color = Color(stroke.colorArgb)
        )
    }

private fun Bitmap.toBase64Png(): String = ByteArrayOutputStream().use { output ->
    check(compress(Bitmap.CompressFormat.PNG, 100, output)) { "Unable to encode imported image." }
    Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
}

private fun String.toBitmapOrNull(): Bitmap? = runCatching {
    val bytes = Base64.decode(this, Base64.NO_WRAP)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()

object DrawingViewModelProvider
{
    val Factory = viewModelFactory {
        initializer {
            val application = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as DrawingApplication
            DrawingViewModel(
                repository = application.repository,
                contentResolver = application.contentResolver,
                visionService = application.visionService,
                ktorImageClient = application.ktorImageClient,
                cloudBackupRepository = application.cloudBackupRepository
            )
        }
    }
}

class DrawingViewModel(
    repository: Repository,
    private val contentResolver: ContentResolver,
    private val visionService: VisionService,
    private val ktorImageClient: KtorImageClient,
    private val cloudBackupRepository: CloudBackupRepository
) : ViewModel()
{
    private val authHandler = AuthenticationHandler()

    //    private val client = APIClient.client
    private val dao = repository
    private var editingDrawingId: Int? = null

    // TODO is the above line redundant?
    private val _uiState = MutableStateFlow(DrawingUiState())
    private val _authState = MutableStateFlow(AuthState(isLoggedIn = authHandler.isSignedIn()))

    val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // One-off messages (shown as toasts) for things like "Drawing saved" or network errors
    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages: Flow<String> = _messages.receiveAsFlow()

    private fun showMessage(text: String)
    {
        _messages.trySend(text)
    }
    val drawingsReadOnly: Flow<List<DrawingEntity>> = dao.getAllDrawings().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(), // TODO give WhileSubscribed() a param?
        emptyList()
    )
    // TODO make me private? getDrawings() is an accessor for this

    // ---------- Start Auth Functions ---------
    fun signUp(
        username: String,
        password: String
    )
    {
        _authState.update { it.copy(isLoading = true, error = null) }
        authHandler.signUpUser(
            username,
            password,
            { _authState.update { it.copy(isLoading = false, isLoggedIn = true) } },
            { msg ->
                _authState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        error = msg
                    )
                }
            })
    }

    fun signIn(
        username: String,
        password: String
    )
    {
        _authState.update { it.copy(isLoading = true, error = null) }
        authHandler.signInUser(
            username,
            password,
            { _authState.update { it.copy(isLoading = false, isLoggedIn = true) } },
            { msg ->
                _authState.update {
                    it.copy(
                        isLoading = false,
                        isLoggedIn = false,
                        error = msg
                    )
                }
            })
    }

    fun signOut()
    {
        authHandler.signOutUser()
        _authState.update { AuthState(isLoggedIn = false) }
    }
    // ---------- End Auth Functions ---------

    // ----------- Start Data Functions ------------
    fun getDrawings(): Flow<List<DrawingEntity>>
    {
        return drawingsReadOnly
    }

    //TODO: purpose is different than A4, maybe no try/catch is needed.

    // ----------- End Data Functions ------------
    fun setPenSize(size: Float)
    {
        _uiState.update { state ->
            state.copy(penSize = size.coerceIn(MIN_PEN_SIZE, MAX_PEN_SIZE))
        }
    }

    fun openBrushMenu()
    {
        _uiState.update { it.copy(showShapeMenu = true) }
    }

    fun dismissBrushMenu()
    {
        _uiState.update { it.copy(showShapeMenu = false) }
    }

    fun openColorMenu()
    {
        _uiState.update { it.copy(showColorMenu = true) }
    }

    fun dismissColorMenu()
    {
        _uiState.update { it.copy(showColorMenu = false) }
    }

    fun selectShape(shape: BrushType)
    {
        _uiState.update {
            it.copy(
                selectedShape = shape,
                showShapeMenu = false
            )
        }
    }

    fun selectColor(setColor: Color)
    {
        _uiState.update {
            it.copy(
                selectedColor = setColor,
                showColorMenu = false
            )
        }
    }

    fun startStroke(point: DrawingPoint)
    {
        _uiState.update { state ->
            val currentStroke = listOf(point)

            state.copy(
                currentStroke = currentStroke,
                strokes = state.strokes + Stroke(
                    points = currentStroke,
                    width = state.penSize,
                    type = state.selectedShape,
                    color = state.selectedColor
                )
            )
        }
    }

    fun extendStroke(point: DrawingPoint)
    {
        _uiState.update { state ->
            if (state.currentStroke.isEmpty() || state.strokes.isEmpty())
            {
                return@update state
            }

            val currentStroke = state.currentStroke + point

            state.copy(
                currentStroke = currentStroke,
                strokes = state.strokes.dropLast(1) + state.strokes.last()
                    .copy(points = currentStroke)
            )
        }
    }

    fun finishStroke()
    {
        _uiState.update { it.copy(currentStroke = emptyList()) }
    }

    fun startNewDrawing()
    {
        editingDrawingId = null
        _uiState.update {
            it.copy(
                drawingName = "",
                strokes = emptyList(),
                currentStroke = emptyList(),
                showShapeMenu = false,
                showColorMenu = false,
                importedImage = null,
                isImportingImage = false,
                imageImportError = null
            )
        }
    }

    fun loadDrawing(drawing: DrawingEntity)
    {
        try
        {
            val storedDrawing = decodeStoredDrawing(drawing.drawingData)
            val loadedStrokes = storedDrawing.strokes.toDrawingStrokes()

            _uiState.update { state ->
                state.copy(
                    drawingName = drawing.name.ifBlank { storedDrawing.name },
                    strokes = loadedStrokes,
                    currentStroke = emptyList(),
                    importedImage = storedDrawing.backgroundImageBase64?.toBitmapOrNull(),
                    isImportingImage = false,
                    imageImportError = null
                )
            }
            editingDrawingId = drawing.id
        } catch (exception: Exception)
        {
            Log.e("DrawingLoad", "Unable to load drawing", exception)
        }
    }

    // ----------- Vision API ------------
    fun detectObjects(bitmap: Bitmap)
    {
        if (_uiState.value.isDetecting) return
        _uiState.update { it.copy(isDetecting = true) }

        viewModelScope.launch {
            visionService.detectObjects(bitmap).fold(
                onSuccess = { objects ->
                    _uiState.update {
                        it.copy(
                            isDetecting = false,
                            detectedObjects = objects,
                            visionResult = if (objects.isEmpty())
                            {
                                "No objects detected."
                            } else
                            {
                                objects.joinToString("\n") { obj ->
                                    "${obj.name} — ${(obj.score * 100).roundToInt()}%"
                                }
                            }
                        )
                    }
                },
                onFailure = { e ->
                    Log.e(VISION_TAG, "Object detection failed", e)
                    _uiState.update {
                        it.copy(
                            isDetecting = false,
                            detectedObjects = emptyList(),
                        )
                    }
                    showMessage(e.toUserMessage())
                }
            )
        }
    }

    fun dismissVisionResult()
    {
        _uiState.update { it.copy(visionResult = null) }
    }

    fun setDrawingName(name: String)
    {
        _uiState.update { it.copy(drawingName = name) }
    }

    fun saveDrawing()
    {
        val state = _uiState.value
        val drawing = DrawingEntity(
            name = state.drawingName,
            drawingData = encodeDrawing(state.strokes, state.drawingName, state.importedImage),
            id = editingDrawingId ?: 0
        )

        viewModelScope.launch {
            if (editingDrawingId == null)
            {
                editingDrawingId = dao.addDrawing(drawing).toInt()
            } else
            {
                dao.updateDrawing(drawing)
            }
            showMessage("Drawing saved")
        }
    }

    /** Uploads a rendered drawing to Ktor, then stores its backup metadata in Firestore. */
    fun saveDrawingToCloud(bitmap: Bitmap)
    {
        if (_uiState.value.isSavingToCloud) return
        val user = Firebase.auth.currentUser
        if (user == null)
        {
            showMessage("Sign in before saving to the cloud.")
            return
        }

        val title = _uiState.value.drawingName.ifBlank { "Untitled drawing" }
        _uiState.update { it.copy(isSavingToCloud = true) }
        viewModelScope.launch {
            val upload = ktorImageClient.uploadPng(bitmap)
            upload.fold(
                onSuccess = { uploaded ->
                    runCatching {
                        cloudBackupRepository.saveBackup(
                            userId = user.uid,
                            userEmail = user.email,
                            imageUrl = ktorImageClient.imageUrl(uploaded.imagePath),
                            imagePath = uploaded.imagePath,
                            title = title
                        )
                    }.fold(
                        onSuccess = {
                            _uiState.update { it.copy(isSavingToCloud = false) }
                            showMessage("Saved to cloud")
                        },
                        onFailure = { error ->
                            _uiState.update { it.copy(isSavingToCloud = false) }
                            showMessage(error.message ?: "Could not save drawing metadata.")
                        }
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isSavingToCloud = false) }
                    showMessage(error.toUserMessage())
                }
            )
        }
    }

    // TODO: Function to implement
    fun importDrawing(uri: Uri)
    {
        viewModelScope.launch(Dispatchers.IO) {
            try
            {
                val importedDrawing = contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { reader -> decodeStoredDrawing(reader.readText()) }
                    ?: throw IOException("Unable to open imported drawing")
                val importedStrokes = importedDrawing.strokes.map { stroke ->
                    Stroke(
                        points = stroke.points.map { point -> DrawingPoint(point.x, point.y) },
                        width = stroke.width,
                        type = BrushType.valueOf(stroke.brushType),
                        color = Color(stroke.colorArgb)
                    )
                }

                _uiState.update { state ->
                    state.copy(
                        strokes = importedStrokes,
                        currentStroke = emptyList(),
                        importedImage = importedDrawing.backgroundImageBase64?.toBitmapOrNull()
                    )
                }
                Log.i(IMPORT_TAG, "Drawing imported from $uri")
                showMessage("Drawing imported")
            } catch (exception: Exception)
            {
                Log.e(IMPORT_TAG, "Unable to import drawing", exception)
                showMessage("Couldn't import that file")
            }
        }
    }

    fun importImage(uri: Uri)
    {
        viewModelScope.launch(Dispatchers.IO) {
            try
            {
                val bitmap = contentResolver.openInputStream(uri)
                    ?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream)
                    }
                    ?: throw IOException("Unable to open selected image")

                _uiState.update {
                    it.copy(
                        importedImage = bitmap,
                        isImportingImage = false,
                        imageImportError = null
                    )
                }
            } catch (exception: Exception)
            {
                Log.e(IMPORT_TAG, "Unable to import image", exception)

                _uiState.update {
                    it.copy(
                        importedImage = null,
                        isImportingImage = false,
                        imageImportError = "Unable to import image."
                    )
                }
                showMessage("Couldn't open that image")
            }
        }
    }

    /** Downloads a Ktor-hosted cloud image and makes it the drawing canvas background. */
    fun openCloudImage(imagePath: String, title: String)
    {
        if (_uiState.value.isImportingImage) return
        _uiState.update { it.copy(isImportingImage = true, imageImportError = null) }
        viewModelScope.launch {
            ktorImageClient.downloadImage(imagePath).fold(
                onSuccess = { bitmap ->
                    editingDrawingId = null
                    _uiState.update {
                        it.copy(
                            drawingName = title,
                            strokes = emptyList(),
                            currentStroke = emptyList(),
                            importedImage = bitmap,
                            isImportingImage = false,
                            imageImportError = null
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            importedImage = null,
                            isImportingImage = false,
                            imageImportError = error.message ?: "Unable to download cloud image."
                        )
                    }
                    showMessage(error.toUserMessage())
                }
            )
        }
    }

    fun clearImportedImage()
    {
        _uiState.update {
            it.copy(
                importedImage = null,
                isImportingImage = false,
                imageImportError = null
            )
        }
    }

    fun exportDrawing(name: String, strokes: List<Stroke>, backgroundImage: Bitmap?)
    {
        viewModelScope.launch(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q)
            {
                Log.w(EXPORT_TAG, "Export requires Android 10 or later")
                showMessage("Export requires Android 10 or later")
                return@launch
            }

            val exportJson = encodeDrawing(strokes, name, backgroundImage)
            val fileName = "${name.toExportFileName()}.json"
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/DrawingApp"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val exportUri =
                contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (exportUri == null)
            {
                Log.e(EXPORT_TAG, "Unable to create MediaStore entry for $fileName")
                showMessage("Export failed")
                return@launch
            }

            try
            {
                contentResolver.openOutputStream(exportUri, "w")?.bufferedWriter().use { writer ->
                    checkNotNull(writer) { "Unable to open MediaStore output stream" }
                    writer.write(exportJson)
                }
                contentResolver.update(
                    exportUri,
                    ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                    null,
                    null
                )
                Log.i(EXPORT_TAG, "Drawing exported to $exportUri")
                showMessage("Exported to Downloads/DrawingApp")
            } catch (exception: Exception)
            {
                contentResolver.delete(exportUri, null, null)
                Log.e(EXPORT_TAG, "Unable to export drawing", exception)
                showMessage("Export failed")
            }
        }
    }


    private companion object
    {
        const val MIN_PEN_SIZE = 0f
        const val MAX_PEN_SIZE = 100f
        const val EXPORT_TAG = "DrawingExport"
        const val IMPORT_TAG = "DrawingImport"
        const val VISION_TAG = "VisionDetect"
    }
}

private fun String.toExportFileName(): String
{
    return trim()
        .ifBlank { "drawing" }
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
}
