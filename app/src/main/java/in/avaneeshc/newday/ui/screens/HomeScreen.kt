package `in`.avaneeshc.newday.ui.screens

import android.net.Uri
import android.graphics.Bitmap
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.ReadingMode
import `in`.avaneeshc.newday.pdf.AndroidPdfEngine
import `in`.avaneeshc.newday.ui.theme.AppPreferences
import `in`.avaneeshc.newday.ui.theme.LibrarySortOrder
import `in`.avaneeshc.newday.ui.theme.LibraryViewMode
import `in`.avaneeshc.newday.ui.theme.appPreferencesFlow
import `in`.avaneeshc.newday.ui.theme.setLibrarySortOrder
import `in`.avaneeshc.newday.ui.theme.setLibraryViewMode
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import java.text.DateFormat
import java.util.Date

private val pdfThumbnailCache = object : LruCache<String, Bitmap>(
    (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
) {
    override fun sizeOf(key: String, bitmap: Bitmap): Int = bitmap.byteCount / 1024
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onOpenDocument: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.factory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val preferences by context.appPreferencesFlow.collectAsState(initial = AppPreferences())
    val isImporting by viewModel.isImporting.collectAsState()
    val importError by viewModel.importError.collectAsState()
    val actionError by viewModel.actionError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var editingDocument by remember { mutableStateOf<Document?>(null) }
    var deletingDocument by remember { mutableStateOf<Document?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(importError) {
        importError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearImportError()
        }
    }
    LaunchedEffect(actionError) {
        actionError?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearActionError()
        }
    }

    editingDocument?.let { document ->
        EditDocumentDialog(
            document = document,
            onDismiss = { editingDocument = null },
            onSave = { title, description, readingMode, textToSpeechEnabled ->
                viewModel.updateDocument(
                    document,
                    title,
                    description,
                    readingMode,
                    textToSpeechEnabled
                )
                editingDocument = null
            }
        )
    }
    deletingDocument?.let { document ->
        AlertDialog(
            onDismissRequest = { deletingDocument = null },
            title = { Text("Remove PDF?") },
            text = { Text("“${document.name}” and its saved reading data will be removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteDocument(document)
                    deletingDocument = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { deletingDocument = null }) { Text("Cancel") }
            }
        )
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.importPdfDocument(context, it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    if (searchExpanded) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth().padding(end = 12.dp),
                            placeholder = { Text("Search library...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        Text(
                            text = "NewDay",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (searchExpanded) {
                                searchQuery = ""
                                searchExpanded = false
                            } else {
                                searchExpanded = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (searchExpanded) "Close search" else "Search PDFs"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (!isImporting) {
                        pdfPickerLauncher.launch(arrayOf("application/pdf"))
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Import PDF Document"
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (val state = uiState) {
                    is HomeUiState.Loading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is HomeUiState.Error -> {
                        Text(
                            text = state.message,
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    is HomeUiState.Success -> {
                        val query = searchQuery.trim()
                        val searchedDocuments = if (query.isBlank()) {
                            state.documents
                        } else {
                            state.documents.filter { document ->
                                document.name.contains(query, ignoreCase = true) ||
                                    document.description.contains(query, ignoreCase = true)
                            }
                        }
                        val filteredDocuments = when (preferences.librarySortOrder) {
                            LibrarySortOrder.LAST_OPENED -> searchedDocuments.sortedWith(
                                compareByDescending<Document> { it.lastOpenedTimestamp }
                                    .thenByDescending { it.creationTimestamp }
                            )
                            LibrarySortOrder.TITLE_ASCENDING -> searchedDocuments.sortedWith(
                                compareBy<Document, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                                    .thenBy { it.name }
                            )
                            LibrarySortOrder.TITLE_DESCENDING -> searchedDocuments.sortedWith(
                                compareByDescending<Document, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
                                    .thenByDescending { it.name }
                            )
                        }
                        if (state.documents.isEmpty()) {
                            EmptyStateView(
                                onImportClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                enabled = !isImporting
                            )
                        } else if (filteredDocuments.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No PDFs match “$query”.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Column(Modifier.fillMaxSize()) {
                                LibraryDisplayControls(
                                    viewMode = preferences.libraryViewMode,
                                    sortOrder = preferences.librarySortOrder,
                                    onViewModeChange = { mode ->
                                        scope.launch { context.setLibraryViewMode(mode) }
                                    },
                                    onSortOrderChange = { order ->
                                        scope.launch { context.setLibrarySortOrder(order) }
                                    }
                                )
                                Spacer(Modifier.height(8.dp))
                                when (preferences.libraryViewMode) {
                                    LibraryViewMode.LIST -> LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 96.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        items(filteredDocuments, key = { it.id }) { document ->
                                            DocumentCard(
                                                document = document,
                                                onClick = { onOpenDocument(document.id) },
                                                onEdit = { editingDocument = document },
                                                onDelete = { deletingDocument = document }
                                            )
                                        }
                                    }
                                    LibraryViewMode.GRID -> LazyVerticalGrid(
                                        columns = GridCells.Adaptive(minSize = 160.dp),
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(bottom = 96.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(filteredDocuments, key = { it.id }) { document ->
                                            DocumentCard(
                                                document = document,
                                                grid = true,
                                                onClick = { onOpenDocument(document.id) },
                                                onEdit = { editingDocument = document },
                                                onDelete = { deletingDocument = document }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryDisplayControls(
    viewMode: LibraryViewMode,
    sortOrder: LibrarySortOrder,
    onViewModeChange: (LibraryViewMode) -> Unit,
    onSortOrderChange: (LibrarySortOrder) -> Unit
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            TextButton(onClick = { sortMenuExpanded = true }) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when (sortOrder) {
                        LibrarySortOrder.LAST_OPENED -> "Last opened"
                        LibrarySortOrder.TITLE_ASCENDING -> "Title A–Z"
                        LibrarySortOrder.TITLE_DESCENDING -> "Title Z–A"
                    }
                )
            }
            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Last opened") },
                    onClick = {
                        sortMenuExpanded = false
                        onSortOrderChange(LibrarySortOrder.LAST_OPENED)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Title (A–Z)") },
                    onClick = {
                        sortMenuExpanded = false
                        onSortOrderChange(LibrarySortOrder.TITLE_ASCENDING)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Title (Z–A)") },
                    onClick = {
                        sortMenuExpanded = false
                        onSortOrderChange(LibrarySortOrder.TITLE_DESCENDING)
                    }
                )
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = {
                onViewModeChange(
                    if (viewMode == LibraryViewMode.LIST) LibraryViewMode.GRID
                    else LibraryViewMode.LIST
                )
            }
        ) {
            Icon(
                imageVector = if (viewMode == LibraryViewMode.LIST) {
                    Icons.Default.GridView
                } else {
                    Icons.AutoMirrored.Filled.ViewList
                },
                contentDescription = if (viewMode == LibraryViewMode.LIST) {
                    "Show grid view"
                } else {
                    "Show list view"
                }
            )
        }
    }
}

@Composable
private fun EmptyStateView(
    onImportClick: () -> Unit,
    enabled: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Your library is empty",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Import study notes, ebooks, or reports to start reading and listening.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onImportClick,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Import PDF Document")
                }
            }
        }
    }
}

@Composable
private fun DocumentCard(
    document: Document,
    grid: Boolean = false,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember(document.id) { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        if (grid) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    PdfCoverThumbnail(
                        document = document,
                        modifier = Modifier.fillMaxSize()
                    )
                    DocumentActionsMenu(
                        menuExpanded = menuExpanded,
                        onExpandChange = { menuExpanded = it },
                        onEdit = onEdit,
                        onDelete = onDelete,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        coverOverlay = true
                    )
                }
                Spacer(Modifier.height(12.dp))
                DocumentDetails(document = document, compact = true)
            }
        } else {
            Row(
                modifier = Modifier
                    .padding(18.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PdfCoverThumbnail(
                    document = document,
                    modifier = Modifier
                        .width(52.dp)
                        .height(72.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    DocumentDetails(document = document)
                }
                DocumentActionsMenu(
                    menuExpanded = menuExpanded,
                    onExpandChange = { menuExpanded = it },
                    onEdit = onEdit,
                    onDelete = onDelete
                )
            }
        }
    }
}

@Composable
private fun DocumentDetails(document: Document, compact: Boolean = false) {
    Column {
        Text(
            text = document.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${document.totalPages} pages • ${document.readingMode.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = if (compact) 2 else 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(if (compact) 6.dp else 8.dp))
        Surface(
            color = if (document.lastOpenedTimestamp > 0L) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text = if (document.lastOpenedTimestamp > 0L) {
                    DateFormat.getDateTimeInstance(
                        DateFormat.SHORT,
                        if (compact) DateFormat.DEFAULT else DateFormat.SHORT
                    ).format(Date(document.lastOpenedTimestamp))
                } else {
                    "Not opened yet"
                },
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        if (document.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = document.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (compact) 3 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DocumentActionsMenu(
    menuExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    coverOverlay: Boolean = false
) {
    Box(modifier) {
        if (coverOverlay) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                shadowElevation = 4.dp
            ) {
                IconButton(onClick = { onExpandChange(true) }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Document actions")
                }
            }
        } else {
            IconButton(onClick = { onExpandChange(true) }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Document actions")
            }
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { onExpandChange(false) }
        ) {
            DropdownMenuItem(
                text = { Text("Edit details") },
                onClick = {
                    onExpandChange(false)
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text("Remove from library") },
                onClick = {
                    onExpandChange(false)
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun PdfCoverThumbnail(document: Document, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cacheKey = "${document.localPdfPath}:page-1"
    val bitmap by produceState(
        initialValue = pdfThumbnailCache.get(cacheKey),
        key1 = cacheKey
    ) {
        if (value == null) {
            value = try {
                withContext(Dispatchers.IO) {
                    pdfThumbnailCache.get(cacheKey) ?: AndroidPdfEngine()
                        .renderThumbnail(context, document.localPdfPath)
                        .also { pdfThumbnailCache.put(cacheKey, it) }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                null
            }
        }
    }

    val imageBitmap = bitmap?.asImageBitmap()
    if (imageBitmap != null) {
        Image(
            bitmap = imageBitmap,
            contentDescription = "First page preview of ${document.name}",
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun EditDocumentDialog(
    document: Document,
    onDismiss: () -> Unit,
    onSave: (String, String, ReadingMode, Boolean) -> Unit
) {
    var title by remember(document.id) { mutableStateOf(document.name) }
    var description by remember(document.id) { mutableStateOf(document.description) }
    var dailyProgression by remember(document.id) {
        mutableStateOf(document.readingMode == ReadingMode.DAILY_PROGRESSION)
    }
    var textToSpeechEnabled by remember(document.id) {
        mutableStateOf(document.textToSpeechEnabled)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit document", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Daily page progression",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Advance one page the first time you open it each day.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = dailyProgression,
                        onCheckedChange = { dailyProgression = it }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Read this PDF aloud",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Show playback controls for each page in the reader.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = textToSpeechEnabled,
                        onCheckedChange = { textToSpeechEnabled = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title,
                        description,
                        if (dailyProgression) {
                            ReadingMode.DAILY_PROGRESSION
                        } else {
                            ReadingMode.CONTINUE_READING
                        },
                        textToSpeechEnabled
                    )
                },
                enabled = title.isNotBlank(),
                shape = RoundedCornerShape(10.dp)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        shape = RoundedCornerShape(20.dp)
    )
}
