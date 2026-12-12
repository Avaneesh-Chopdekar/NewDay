package `in`.avaneeshc.newday.ui.screens

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.avaneeshc.newday.data.local.NewDayDatabase
import `in`.avaneeshc.newday.data.repository.DocumentRepository
import `in`.avaneeshc.newday.data.repository.OfflineDocumentRepository
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.ReadingMode
import `in`.avaneeshc.newday.pdf.AndroidPdfEngine
import `in`.avaneeshc.newday.pdf.PdfEngine
import `in`.avaneeshc.newday.ui.theme.appPreferencesFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

sealed interface HomeUiState {
    object Loading : HomeUiState
    data class Success(val documents: List<Document>) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

class HomeViewModel(
    private val repository: DocumentRepository,
    private val pdfEngine: PdfEngine = AndroidPdfEngine()
) : ViewModel() {

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError

    val uiState: StateFlow<HomeUiState> = repository.getAllDocuments()
        .map { documents -> HomeUiState.Success(documents) as HomeUiState }
        .catch { emit(HomeUiState.Error(it.message ?: "Failed to load documents")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState.Loading
        )

    fun importPdfDocument(context: Context, uri: Uri) {
        if (_isImporting.value) return

        viewModelScope.launch {
            _isImporting.value = true
            _importError.value = null
            var importedPdf: File? = null
            try {
                val defaults = context.applicationContext.appPreferencesFlow.first()
                val documentId = UUID.randomUUID().toString()
                val metadata = pdfEngine.importPdfToPrivateStorage(context, uri, documentId)
                val importedFile = File(metadata.localPath)
                importedPdf = importedFile
                val contentHash = sha256(importedFile)
                val documents = repository.getAllDocuments().first()
                for (existing in documents) {
                    val existingHash = if (existing.contentHash.isNotBlank()) {
                        existing.contentHash
                    } else {
                        try {
                            sha256(context, existing.localPdfPath)
                        } catch (exception: CancellationException) {
                            throw exception
                        } catch (exception: Exception) {
                            importedFile.delete()
                            importedPdf = null
                            _importError.value =
                                "Couldn't check “${existing.name}” for duplicates: ${exception.message ?: "file unavailable"}"
                            return@launch
                        }
                    }
                    if (existing.contentHash.isBlank() && existingHash.isNotBlank()) {
                        repository.saveDocument(existing.copy(contentHash = existingHash))
                    }
                    if (existingHash == contentHash) {
                        importedFile.delete()
                        importedPdf = null
                        _importError.value = "This PDF is already in your library as “${existing.name}”."
                        return@launch
                    }
                }
                val now = System.currentTimeMillis()
                repository.saveDocument(
                    Document(
                        id = documentId,
                        name = metadata.title,
                        description = "",
                        localPdfPath = metadata.localPath,
                        totalPages = metadata.pageCount,
                        readingMode = if (defaults.dailyProgressionByDefault) {
                            ReadingMode.DAILY_PROGRESSION
                        } else {
                            ReadingMode.CONTINUE_READING
                        },
                        lastOpenedTimestamp = 0L,
                        creationTimestamp = now,
                        contentHash = contentHash,
                        textToSpeechEnabled = defaults.readAloudByDefault
                    )
                )
            } catch (exception: CancellationException) {
                importedPdf?.delete()
                throw exception
            } catch (exception: Exception) {
                importedPdf?.delete()
                _importError.value = "Couldn't import PDF: ${exception.message ?: "Unknown error"}"
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun clearImportError() {
        _importError.value = null
    }

    fun clearActionError() {
        _actionError.value = null
    }

    private suspend fun sha256(file: File): String = withContext(Dispatchers.IO) {
        FileInputStream(file).use { input -> sha256(input) }
    }

    private suspend fun sha256(context: Context, path: String): String = withContext(Dispatchers.IO) {
        if (path.startsWith("content://")) {
            val input = context.contentResolver.openInputStream(Uri.parse(path))
                ?: throw IOException("the document is no longer available")
            input.use { sha256(it) }
        } else {
            val file = File(path)
            if (!file.isFile) return@withContext ""
            FileInputStream(file).use { input -> sha256(input) }
        }
    }

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val bytesRead = input.read(buffer)
            if (bytesRead < 0) break
            digest.update(buffer, 0, bytesRead)
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }

    fun updateDocument(
        document: Document,
        title: String,
        description: String,
        readingMode: ReadingMode,
        textToSpeechEnabled: Boolean
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            try {
                repository.saveDocument(
                    document.copy(
                        name = title.trim(),
                        description = description.trim(),
                        readingMode = readingMode,
                        textToSpeechEnabled = textToSpeechEnabled
                    )
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _actionError.value = "Couldn't update document: ${exception.message ?: "Unknown error"}"
            }
        }
    }

    fun deleteDocument(document: Document) {
        viewModelScope.launch {
            try {
                repository.deleteDocument(document.id)
                val localFile = File(document.localPdfPath)
                if (localFile.isFile && !localFile.delete()) {
                    _actionError.value = "Removed from library, but couldn't delete the stored PDF file."
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _actionError.value = "Couldn't remove document: ${exception.message ?: "Unknown error"}"
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val db = NewDayDatabase.getDatabase(context.applicationContext)
                val repository = OfflineDocumentRepository(db.documentDao())
                return HomeViewModel(repository) as T
            }
        }
    }
}
