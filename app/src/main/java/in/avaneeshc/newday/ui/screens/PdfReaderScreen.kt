package `in`.avaneeshc.newday.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Paint
import android.content.pm.PackageManager
import android.os.Build
import android.util.Base64
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveable
import `in`.avaneeshc.newday.domain.model.PageAnnotation
import `in`.avaneeshc.newday.pdf.PdfLink
import android.content.res.Configuration

private data class TextPlacement(
    val position: Offset,
    val text: String = "",
    val sizeSp: Float = 24f,
    val annotationId: String? = null
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfReaderScreen(
    documentId: String,
    onBack: () -> Unit,
    viewModel: PdfReaderViewModel = viewModel(
        key = "pdf-reader-$documentId",
        factory = PdfReaderViewModel.factory(LocalContext.current, documentId)
    )
) {
    val state by viewModel.uiState.collectAsState()
    val speechPlayback by viewModel.speechPlaybackState.collectAsState()
    val readerError = state.error
    val pageBitmap = state.bitmap
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Allow NewDay notifications to use lock-screen playback controls",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    val toggleSpeechPlayback = {
        if (
            !speechPlayback.isPlaying &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.toggleSpeechPlayback()
    }
    var pageInput by remember(state.currentPage) { mutableStateOf(state.currentPage.toString()) }
    var selectedTool by remember { mutableStateOf<String?>(null) }
    var zoom by remember(state.currentPage) { mutableFloatStateOf(1f) }
    var pan by remember(state.currentPage) { mutableStateOf(Offset.Zero) }
    var pendingTextPlacement by remember { mutableStateOf<TextPlacement?>(null) }
    var showLyricsSheet by rememberSaveable(documentId) { mutableStateOf(false) }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Scaffold(
        topBar = {
            if (!isLandscape) {
                ReaderTopAppBar(title = state.document?.name ?: "PDF Reader", onBack = onBack)
            }
        },
        bottomBar = {
            if (!isLandscape && state.totalPages > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .imePadding()
                ) {
                    AnnotationToolbar(selectedTool = selectedTool, onSelectTool = { selectedTool = it })
                    if (state.document?.textToSpeechEnabled == true) {
                        PageSpeechControls(
                            onToggleSpeechPlayback = toggleSpeechPlayback,
                            playback = speechPlayback,
                            pageNumber = state.currentPage,
                            text = state.speechText,
                            isLoading = state.isSpeechTextLoading,
                            textError = state.speechTextError,
                            viewModel = viewModel,
                            onShowTranscript = { showLyricsSheet = true }
                        )
                    }
                    ReaderPageControls(
                        pageInput = pageInput,
                        totalPages = state.totalPages,
                        onPageInputChange = { pageInput = it.filter(Char::isDigit).take(6) },
                        onGoToPage = {
                            pageInput.toIntOrNull()?.let(viewModel::goToPage)
                            pageInput = state.currentPage.toString()
                        },
                        onPrevious = viewModel::previousPage,
                        onNext = viewModel::nextPage,
                        currentPage = state.currentPage
                    )
                }
            }
        }
    ) { padding ->
        LaunchedEffect(state.document?.id, state.currentPage, state.document?.textToSpeechEnabled) {
            if (state.document?.textToSpeechEnabled == true) {
                viewModel.loadSpeechText()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            val pageModifier = if (isLandscape) {
                Modifier.fillMaxSize().padding(end = 136.dp)
            } else {
                Modifier.fillMaxSize()
            }
            Box(modifier = pageModifier, contentAlignment = Alignment.Center) {
                when {
                readerError != null -> Text(
                    text = readerError,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp)
                )
                pageBitmap != null -> ResponsivePdfPage(
                    bitmap = pageBitmap,
                    annotations = state.annotations,
                    links = state.links,
                    selectedTool = selectedTool,
                    zoom = zoom,
                    pan = pan,
                    onOpenLink = { uri ->
                        if (uri.scheme !in setOf("http", "https", "mailto", "tel")) {
                            Toast.makeText(context, "This link type isn't supported", Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onTransform = { zoomChange, panChange ->
                        val newZoom = (zoom * zoomChange).coerceIn(1f, 5f)
                        zoom = newZoom
                        pan = if (newZoom == 1f) {
                            Offset.Zero
                        } else {
                            pan + panChange * (2f + zoom * 0.8f)
                        }
                        viewModel.renderAtZoom(newZoom)
                    },
                    onAddAnnotation = { tool, points, annotationId ->
                        viewModel.addAnnotation(tool, points, annotationId)
                    },
                    onEraseAnnotation = viewModel::eraseAnnotation,
                    onRequestText = { position, existing ->
                        val existingText = existing?.let(::decodeTextAnnotation)
                        pendingTextPlacement = TextPlacement(
                            position = existingText?.position ?: position,
                            text = existingText?.text.orEmpty(),
                            sizeSp = existingText?.sizeSp ?: 24f,
                            annotationId = existing?.id
                        )
                    }
                )
                state.isLoading -> CircularProgressIndicator()
                else -> Text("No page is available")
                }
            }
            if (state.isLoading && pageBitmap != null) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.TopCenter).padding(12.dp).size(24.dp)
                )
            }
            if (isLandscape) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(136.dp)
                        .imePadding(),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp
                ) {
                    if (state.totalPages > 0) {
                        LandscapeReaderControls(
                            onBack = onBack,
                            selectedTool = selectedTool,
                            pageInput = pageInput,
                            currentPage = state.currentPage,
                            totalPages = state.totalPages,
                            onSelectTool = { selectedTool = it },
                            onPageInputChange = { pageInput = it.filter(Char::isDigit).take(6) },
                            onGoToPage = {
                                pageInput.toIntOrNull()?.let(viewModel::goToPage)
                                pageInput = state.currentPage.toString()
                            },
                            onPrevious = viewModel::previousPage,
                            onNext = viewModel::nextPage,
                            speechPlayback = speechPlayback,
                            onToggleSpeechPlayback = toggleSpeechPlayback,
                            showSpeechControls = state.document?.textToSpeechEnabled == true,
                            viewModel = viewModel,
                            speechText = state.speechText,
                            speechTextLoading = state.isSpeechTextLoading,
                            speechTextError = state.speechTextError,
                            onShowTranscript = { showLyricsSheet = true }
                        )
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            FloatingActionButton(
                                onClick = onBack,
                                modifier = Modifier.padding(top = 12.dp).size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
                            }
                        }
                    }
                }
            }
            pendingTextPlacement?.let { placement ->
                TextAnnotationDialog(
                    placement = placement,
                    onDismiss = { pendingTextPlacement = null },
                    onSave = { text, sizeSp ->
                        val encoded = encodeTextAnnotation(
                            position = placement.position,
                            sizeSp = sizeSp,
                            text = text
                        )
                        viewModel.addAnnotation("TEXT", encoded, placement.annotationId)
                        pendingTextPlacement = null
                    }
                )
            }
            val speechDocument = state.document
            if (showLyricsSheet && speechDocument?.textToSpeechEnabled == true) {
                ModalBottomSheet(
                    onDismissRequest = { showLyricsSheet = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    SpeechLyricsSheet(
                        documentTitle = speechDocument.name,
                        pageNumber = state.currentPage,
                        totalPages = state.totalPages,
                        text = state.speechText,
                        isLoading = state.isSpeechTextLoading,
                        textError = state.speechTextError,
                        playback = speechPlayback,
                        viewModel = viewModel,
                        onToggleSpeechPlayback = toggleSpeechPlayback
                    )
                }
            }
        }
    }
}

@Composable
private fun ReaderTopAppBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = { Text(text = title, maxLines = 1) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
            }
        },
        modifier = modifier
    )
}

@Composable
private fun LandscapeReaderControls(
    onBack: () -> Unit,
    selectedTool: String?,
    pageInput: String,
    currentPage: Int,
    totalPages: Int,
    onSelectTool: (String?) -> Unit,
    onPageInputChange: (String) -> Unit,
    onGoToPage: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    speechPlayback: SpeechPlaybackState,
    onToggleSpeechPlayback: () -> Unit,
    showSpeechControls: Boolean,
    viewModel: PdfReaderViewModel,
    speechText: String,
    speechTextLoading: Boolean,
    speechTextError: String?,
    onShowTranscript: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FloatingActionButton(
            onClick = onBack,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
        }
        if (showSpeechControls) {
            PageSpeechControls(
                onToggleSpeechPlayback = onToggleSpeechPlayback,
                playback = speechPlayback,
                pageNumber = currentPage,
                text = speechText,
                isLoading = speechTextLoading,
                textError = speechTextError,
                viewModel = viewModel,
                compact = true,
                onShowTranscript = onShowTranscript
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = { onSelectTool(null) }) {
            Text(if (selectedTool == null) "Pan ✓" else "Pan")
        }
        TextButton(onClick = { onSelectTool("PEN") }) {
            Text(if (selectedTool == "PEN") "Pen ✓" else "Pen")
        }
        TextButton(onClick = { onSelectTool("HIGHLIGHT") }) {
            Text(if (selectedTool == "HIGHLIGHT") "Highlight ✓" else "Highlight")
        }
        TextButton(onClick = { onSelectTool("TEXT") }) {
            Text(if (selectedTool == "TEXT") "Text ✓" else "Text")
        }
        TextButton(onClick = { onSelectTool("ERASER") }) {
            Text(if (selectedTool == "ERASER") "Erase ✓" else "Erase")
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous page")
        }
        OutlinedTextField(
            value = pageInput,
            onValueChange = onPageInputChange,
            modifier = Modifier.width(78.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(onGo = { onGoToPage() })
        )
        Text("of $totalPages", style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = onGoToPage) { Text("Go") }
        IconButton(onClick = onNext) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next page")
        }
    }
}

@Composable
private fun PageSpeechControls(
    onToggleSpeechPlayback: () -> Unit,
    viewModel: PdfReaderViewModel,
    playback: SpeechPlaybackState,
    pageNumber: Int,
    text: String,
    isLoading: Boolean,
    textError: String?,
    compact: Boolean = false,
    onShowTranscript: () -> Unit
) {
    var sliderValue by remember(pageNumber) { mutableFloatStateOf(0f) }

    LaunchedEffect(playback.wordIndex, pageNumber) {
        sliderValue = playback.wordIndex.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 2.dp else 12.dp, vertical = 4.dp),
        horizontalAlignment = if (compact) Alignment.CenterHorizontally else Alignment.Start
    ) {
        if (compact) {
            Text(
                text = "Listen · page $pageNumber",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2
            )
            IconButton(
                onClick = onToggleSpeechPlayback,
                enabled = playback.isReady && playback.chunkCount > 0
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) {
                        Icons.Default.Pause
                    } else {
                        Icons.Default.PlayArrow
                    },
                    contentDescription = if (playback.isPlaying) "Pause reading" else "Read page aloud"
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleSpeechPlayback,
                    enabled = playback.isReady && playback.chunkCount > 0
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) {
                            Icons.Default.Pause
                        } else {
                            Icons.Default.PlayArrow
                        },
                        contentDescription = if (playback.isPlaying) "Pause reading" else "Read page aloud"
                    )
                }
                Text(
                    text = "Listen to page $pageNumber",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.weight(1f))
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else if (playback.chunkCount > 0) {
                    Text(
                        text = "${playback.chunkIndex + 1}/${playback.chunkCount}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (compact && (isLoading || playback.chunkCount > 0)) {
            Text(
                text = if (isLoading) "Loading text" else "${playback.chunkIndex + 1}/${playback.chunkCount}",
                style = MaterialTheme.typography.labelSmall
            )
        }
        if (!isLoading && playback.wordCount > 0) {
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = { viewModel.seekSpeechToWord(sliderValue.toInt()) },
                valueRange = 0f..(playback.wordCount - 1).coerceAtLeast(1).toFloat(),
                enabled = playback.wordCount > 1
            )
        }
        if (!isLoading && text.isNotBlank()) {
            TextButton(
                onClick = onShowTranscript,
                modifier = if (compact) Modifier else Modifier.align(Alignment.End)
            ) {
                Text(if (compact) "Text" else "Show transcript")
            }
        }
        val error = textError ?: playback.error
        if (!isLoading && error != null) {
            Text(
                text = error,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun SpeechLyricsSheet(
    documentTitle: String,
    pageNumber: Int,
    totalPages: Int,
    text: String,
    isLoading: Boolean,
    textError: String?,
    playback: SpeechPlaybackState,
    viewModel: PdfReaderViewModel,
    onToggleSpeechPlayback: () -> Unit
) {
    val scrollState = rememberScrollState()
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var sliderValue by remember(pageNumber) { mutableFloatStateOf(playback.wordIndex.toFloat()) }
    val colors = MaterialTheme.colorScheme
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val annotatedText = remember(text, playback.wordStart, playback.wordEnd) {
        buildAnnotatedString {
            append(text)
            if (playback.wordStart >= 0 && playback.wordEnd <= text.length) {
                addStyle(
                    SpanStyle(
                        color = colors.onPrimaryContainer,
                        background = colors.primaryContainer,
                        fontWeight = FontWeight.Bold
                    ),
                    playback.wordStart,
                    playback.wordEnd
                )
            }
        }
    }
    LaunchedEffect(playback.wordStart, textLayout) {
        val layout = textLayout ?: return@LaunchedEffect
        if (playback.wordStart in 0 until text.length) {
            val line = layout.getLineForOffset(playback.wordStart)
            scrollState.animateScrollTo(layout.getLineTop(line).toInt().coerceAtLeast(0))
        }
    }
    LaunchedEffect(playback.wordIndex, pageNumber) {
        sliderValue = playback.wordIndex.toFloat()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = screenHeight * 0.45f, max = screenHeight * 0.88f)
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = documentTitle,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1
        )
        Text(
            text = "Page $pageNumber of $totalPages",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        when {
            isLoading -> CircularProgressIndicator()
            textError != null -> Text(
                text = textError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
            text.isBlank() -> Text(
                text = "No transcript available for this page.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> Text(
                text = annotatedText,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState),
                onTextLayout = { textLayout = it },
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Start
            )
        }
        if (playback.wordCount > 0) {
            Spacer(Modifier.height(12.dp))
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    viewModel.seekSpeechToWord(sliderValue.toInt())
                },
                valueRange = 0f..(playback.wordCount - 1).coerceAtLeast(1).toFloat(),
                enabled = playback.wordCount > 1
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Word ${playback.wordIndex + 1} of ${playback.wordCount}",
                    style = MaterialTheme.typography.labelMedium
                )
                IconButton(
                    onClick = onToggleSpeechPlayback,
                    enabled = playback.isReady && playback.wordCount > 0
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) {
                            Icons.Default.Pause
                        } else {
                            Icons.Default.PlayArrow
                        },
                        contentDescription = if (playback.isPlaying) "Pause reading" else "Read page aloud"
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnotationToolbar(
    selectedTool: String?,
    onSelectTool: (String?) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = { onSelectTool(null) }) {
            Text(if (selectedTool == null) "Pan / Zoom ✓" else "Pan / Zoom")
        }
        TextButton(onClick = { onSelectTool("PEN") }) {
            Text(if (selectedTool == "PEN") "Pen ✓" else "Pen")
        }
        TextButton(onClick = { onSelectTool("HIGHLIGHT") }) {
            Text(if (selectedTool == "HIGHLIGHT") "Highlight ✓" else "Highlight")
        }
        TextButton(onClick = { onSelectTool("TEXT") }) {
            Text(if (selectedTool == "TEXT") "Text ✓" else "Text")
        }
        TextButton(onClick = { onSelectTool("ERASER") }) {
            Text(if (selectedTool == "ERASER") "Eraser ✓" else "Eraser")
        }
    }
}

@Composable
private fun ResponsivePdfPage(
    bitmap: android.graphics.Bitmap,
    annotations: List<PageAnnotation>,
    links: List<PdfLink>,
    selectedTool: String?,
    zoom: Float,
    pan: Offset,
    onOpenLink: (android.net.Uri) -> Unit,
    onTransform: (Float, Offset) -> Unit,
    onAddAnnotation: (String, String, String?) -> Unit,
    onEraseAnnotation: (String) -> Unit,
    onRequestText: (Offset, PageAnnotation?) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val availableRatio = maxWidth.value / maxHeight.value
        val pageWidth = if (availableRatio > ratio) maxHeight * ratio else maxWidth
        val pageHeight = if (availableRatio > ratio) maxHeight else maxWidth / ratio
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            onTransform(zoomChange, panChange)
        }
        BoxWithConstraints(
            modifier = Modifier
                .width(pageWidth)
                .height(pageHeight)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White)
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                }
                .then(
                    if (selectedTool == null) Modifier.transformable(state = transformState)
                    else Modifier
                )
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "PDF page",
                modifier = Modifier.fillMaxSize()
            )
            AnnotationCanvas(
                modifier = Modifier.fillMaxSize(),
                annotations = annotations,
                selectedTool = selectedTool,
                zoom = zoom,
                onAddAnnotation = onAddAnnotation,
                onEraseAnnotation = onEraseAnnotation,
                onRequestText = onRequestText
            )
            links.forEach { link ->
                val left = link.bounds.left.coerceIn(0f, 1f)
                val top = link.bounds.top.coerceIn(0f, 1f)
                val width = (link.bounds.right - link.bounds.left).coerceIn(0f, 1f - left)
                val height = (link.bounds.bottom - link.bounds.top).coerceIn(0f, 1f - top)
                if (width > 0f && height > 0f) {
                    Box(
                        modifier = Modifier
                            .offset(x = maxWidth * left, y = maxHeight * top)
                            .width(maxWidth * width)
                            .height(maxHeight * height)
                            .clickable { onOpenLink(link.uri) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AnnotationCanvas(
    modifier: Modifier,
    annotations: List<PageAnnotation>,
    selectedTool: String?,
    zoom: Float,
    onAddAnnotation: (String, String, String?) -> Unit,
    onEraseAnnotation: (String) -> Unit,
    onRequestText: (Offset, PageAnnotation?) -> Unit
) {
    val currentPoints = remember { mutableStateListOf<Offset>() }
    var movingTextId by remember { mutableStateOf<String?>(null) }
    var movingTextPlacement by remember { mutableStateOf<TextPlacement?>(null) }
    Canvas(
        modifier = modifier.pointerInput(selectedTool, annotations) {
            if (selectedTool != null) {
                val erased = mutableSetOf<String>()
                fun eraseAt(position: Offset) {
                    val eraserRadius = size.width * 0.045f
                    val nearest = annotations.firstOrNull { annotation ->
                        annotation.id !in erased && decodePoints(annotation.points).any { point ->
                            Offset(
                                point.x * size.width - position.x,
                                point.y * size.height - position.y
                            ).getDistance() < eraserRadius
                        }
                    }
                    nearest?.let {
                        erased.add(it.id)
                        onEraseAnnotation(it.id)
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial
                    )
                    if (selectedTool == "TEXT") {
                        val position = Offset(
                            down.position.x / size.width,
                            down.position.y / size.height
                        )
                        val existingText = annotations.firstOrNull { annotation ->
                            annotation.tool == "TEXT" &&
                                isTextAnnotationHit(
                                    annotation,
                                    down.position,
                                    size.width.toFloat(),
                                    size.height.toFloat(),
                                    density
                                )
                        }
                        down.consume()
                        if (existingText == null) {
                            onRequestText(position, null)
                            return@awaitEachGesture
                        }

                        val initialPlacement = decodeTextAnnotation(existingText)
                        var latestPosition = down.position
                        var didMove = false
                        movingTextId = existingText.id
                        movingTextPlacement = initialPlacement
                        var pointerStillDown = true
                        while (pointerStillDown) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    latestPosition = change.position
                                    val delta = latestPosition - down.position
                                    if (delta.getDistance() > viewConfiguration.touchSlop) {
                                        didMove = true
                                        movingTextPlacement = initialPlacement.copy(
                                            position = Offset(
                                                (initialPlacement.position.x + delta.x / size.width)
                                                    .coerceIn(0f, 1f),
                                                (initialPlacement.position.y + delta.y / size.height)
                                                    .coerceIn(0f, 1f)
                                            )
                                        )
                                    }
                                    change.consume()
                                } else if (change.previousPressed) {
                                    pointerStillDown = false
                                }
                            }
                        }

                        if (didMove) {
                            movingTextPlacement?.let { movedText ->
                                onAddAnnotation(
                                    "TEXT",
                                    encodeTextAnnotation(movedText.position, movedText.sizeSp, movedText.text),
                                    existingText.id
                                )
                            }
                        } else {
                            onRequestText(position, existingText)
                        }
                        movingTextId = null
                        movingTextPlacement = null
                        return@awaitEachGesture
                    }
                    currentPoints.clear()
                    if (selectedTool == "ERASER") {
                        eraseAt(down.position)
                    } else {
                        currentPoints.add(down.position)
                    }
                    down.consume()

                    var pointerStillDown = true
                    while (pointerStillDown) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { change ->
                            if (change.pressed) {
                                if (selectedTool == "ERASER") {
                                    eraseAt(change.position)
                                } else if (currentPoints.lastOrNull() != change.position) {
                                    currentPoints.add(change.position)
                                }
                                change.consume()
                            } else if (change.previousPressed) {
                                pointerStillDown = false
                            }
                        }
                    }

                    if (selectedTool != "ERASER" && currentPoints.isNotEmpty()) {
                        val encoded = currentPoints.joinToString(";") { point ->
                            "${point.x / size.width},${point.y / size.height}"
                        }
                        onAddAnnotation(selectedTool, encoded, null)
                    }
                    currentPoints.clear()
                }
            }
        }
    ) {
        annotations.forEach { annotation ->
            if (annotation.tool == "TEXT") {
                if (annotation.id != movingTextId) drawTextAnnotation(annotation)
            } else {
                drawStroke(annotation.tool, decodePoints(annotation.points), zoom)
            }
        }
        movingTextPlacement?.let { drawTextAnnotation(it) }
        if (selectedTool != null && selectedTool != "ERASER" && currentPoints.isNotEmpty()) {
            drawStroke(
                selectedTool,
                currentPoints.map { Offset(it.x / size.width, it.y / size.height) },
                zoom
            )
        }
    }
}

@Composable
private fun TextAnnotationDialog(
    placement: TextPlacement,
    onDismiss: () -> Unit,
    onSave: (String, Float) -> Unit
) {
    var text by remember(placement.annotationId, placement.position) {
        mutableStateOf(placement.text)
    }
    var sizeSp by remember(placement.annotationId, placement.position) {
        mutableFloatStateOf(placement.sizeSp.coerceIn(6f, 48f))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = { Text(if (placement.annotationId == null) "Add page text" else "Edit page text") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Text") },
                    placeholder = { Text("Type a note or label") },
                    minLines = 2,
                    maxLines = 5
                )
                Text("Text size: ${sizeSp.toInt()} sp")
                Slider(
                    value = sizeSp,
                    onValueChange = { sizeSp = it },
                    valueRange = 6f..48f
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text.trim(), sizeSp) },
                enabled = text.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun encodeTextAnnotation(position: Offset, sizeSp: Float, text: String): String {
    val encodedText = Base64.encodeToString(text.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    return "${position.x},${position.y}|$sizeSp|$encodedText"
}

private fun decodeTextAnnotation(annotation: PageAnnotation): TextPlacement {
    val parts = annotation.points.split('|', limit = 3)
    val coordinates = parts.firstOrNull().orEmpty().split(',')
    val x = coordinates.getOrNull(0)?.toFloatOrNull() ?: 0.5f
    val y = coordinates.getOrNull(1)?.toFloatOrNull() ?: 0.5f
    val size = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(6f, 48f) ?: 24f
    val text = runCatching {
        String(Base64.decode(parts.getOrNull(2).orEmpty(), Base64.NO_WRAP), Charsets.UTF_8)
    }.getOrDefault("")
    return TextPlacement(Offset(x, y), text, size, annotation.id)
}

private fun isTextAnnotationHit(
    annotation: PageAnnotation,
    touch: Offset,
    pageWidth: Float,
    pageHeight: Float,
    density: Float
): Boolean {
    val text = decodeTextAnnotation(annotation)
    if (text.text.isBlank()) return false

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = (text.sizeSp / 24f) * minOf(pageWidth, pageHeight) * 0.06f
    }
    val anchorX = text.position.x * pageWidth
    var baseline = text.position.y * pageHeight + paint.textSize
    val horizontalTouchPadding = 4.dp.value * density
    val verticalTouchPadding = 4.dp.value * density
    val fontMetrics = paint.fontMetrics

    for (line in text.text.split('\n')) {
        val left = anchorX - horizontalTouchPadding
        val right = anchorX + paint.measureText(line) + horizontalTouchPadding
        val top = baseline + fontMetrics.ascent - verticalTouchPadding
        val bottom = baseline + fontMetrics.descent + verticalTouchPadding
        if (touch.x in left..right && touch.y in top..bottom) return true
        baseline += paint.textSize * 1.2f
    }
    return false
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTextAnnotation(
    annotation: PageAnnotation
) {
    drawTextAnnotation(decodeTextAnnotation(annotation))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTextAnnotation(
    text: TextPlacement
) {
    if (text.text.isBlank()) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textSize = (text.sizeSp / 24f) * size.minDimension * 0.06f
        style = Paint.Style.FILL
    }
    val x = text.position.x * size.width
    var y = text.position.y * size.height + paint.textSize
    val lineHeight = paint.textSize * 1.2f
    text.text.split('\n').forEach { line ->
        drawContext.canvas.nativeCanvas.drawText(line, x, y, paint)
        y += lineHeight
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStroke(
    tool: String,
    points: List<Offset>,
    zoom: Float
) {
    if (points.isEmpty()) return
    val canvasPoints = points.map { Offset(it.x * size.width, it.y * size.height) }
    val color = if (tool == "HIGHLIGHT") Color.Yellow.copy(alpha = 0.38f) else Color(0xFFCE3434)
    val screenStrokeWidth = if (tool == "HIGHLIGHT") 14.dp.toPx() else 2.dp.toPx()
    val strokeWidth = screenStrokeWidth / zoom.coerceAtLeast(1f)
    if (canvasPoints.size == 1) {
        drawCircle(color, radius = strokeWidth / 2f, center = canvasPoints.first())
        return
    }
    val path = Path().apply {
        moveTo(canvasPoints.first().x, canvasPoints.first().y)
        canvasPoints.drop(1).forEach { lineTo(it.x, it.y) }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    )
}

private fun decodePoints(encoded: String): List<Offset> = encoded.split(';').mapNotNull { item ->
    val coordinates = item.substringBefore('|').split(',')
    val x = coordinates.getOrNull(0)?.toFloatOrNull() ?: return@mapNotNull null
    val y = coordinates.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
    Offset(x, y)
}

@Composable
private fun ReaderPageControls(
    pageInput: String,
    currentPage: Int,
    totalPages: Int,
    onPageInputChange: (String) -> Unit,
    onGoToPage: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous page")
        }
        OutlinedTextField(
            value = pageInput,
            onValueChange = onPageInputChange,
            modifier = Modifier.width(76.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Go
            ),
            keyboardActions = KeyboardActions(onGo = { onGoToPage() })
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("of $totalPages", style = MaterialTheme.typography.bodyMedium)
        IconButton(onClick = onGoToPage) {
            Text("Go", style = MaterialTheme.typography.labelLarge)
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next page")
        }
    }
}
