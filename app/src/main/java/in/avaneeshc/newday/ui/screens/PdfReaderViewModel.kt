package `in`.avaneeshc.newday.ui.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import `in`.avaneeshc.newday.data.local.NewDayDatabase
import `in`.avaneeshc.newday.data.repository.DocumentRepository
import `in`.avaneeshc.newday.data.repository.OfflineDocumentRepository
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.PageAnnotation
import `in`.avaneeshc.newday.domain.model.ReadingProgress
import `in`.avaneeshc.newday.domain.model.ReadingProgression
import `in`.avaneeshc.newday.pdf.AndroidPdfEngine
import `in`.avaneeshc.newday.pdf.PdfLink
import `in`.avaneeshc.newday.pdf.PdfEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import java.time.LocalDate

data class PdfReaderUiState(
    val document: Document? = null,
    val currentPage: Int = 1,
    val lastProgressionDate: String = "",
    val totalPages: Int = 0,
    val bitmap: Bitmap? = null,
    val annotations: List<PageAnnotation> = emptyList(),
    val links: List<PdfLink> = emptyList(),
    val speechText: String = "",
    val isSpeechTextLoading: Boolean = false,
    val speechTextError: String? = null,
    val speechTextPage: Int? = null,
    val isLoading: Boolean = true,
    val error: String? = null
)

class PdfReaderViewModel(
    private val context: Context,
    private val documentId: String,
    private val repository: DocumentRepository,
    private val pdfEngine: PdfEngine = AndroidPdfEngine()
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfReaderUiState())
    val uiState: StateFlow<PdfReaderUiState> = _uiState
    private val _speechPlaybackState = MutableStateFlow(SpeechPlaybackState())
    val speechPlaybackState: StateFlow<SpeechPlaybackState> = _speechPlaybackState

    private var renderJob: kotlinx.coroutines.Job? = null
    private var zoomRenderJob: kotlinx.coroutines.Job? = null
    private var annotationJob: kotlinx.coroutines.Job? = null
    private var speechTextJob: kotlinx.coroutines.Job? = null
    private var speechController: PageSpeechController? = null
    private var speechStateJob: kotlinx.coroutines.Job? = null
    private var autoPlayNextSpeechPage = false
    private var handledSpeechCompletion = false

    init {
        viewModelScope.launch {
            try {
                val document = repository.getDocumentById(documentId).first()
                    ?: throw IllegalStateException("This document is no longer in your library")
                if (document.textToSpeechEnabled) {
                    speechController = PageSpeechController(
                        context.applicationContext,
                        document.name,
                        onPreviousPage = {
                            moveToAdjacentPage(direction = -1, autoPlaySpeech = true)
                        },
                        onNextPage = {
                            moveToAdjacentPage(direction = 1, autoPlaySpeech = true)
                        }
                    )
                    speechStateJob = viewModelScope.launch {
                        speechController?.state?.collectLatest {
                            _speechPlaybackState.value = it
                            if (!it.completed) {
                                handledSpeechCompletion = false
                            } else if (!handledSpeechCompletion) {
                                handledSpeechCompletion = true
                                advanceAfterSpeech()
                            }
                        }
                    }
                }
                val progress = repository.getReadingProgress(documentId).first()
                val openedProgress = ReadingProgression.onDocumentOpened(
                    document = document,
                    savedProgress = progress,
                    today = LocalDate.now()
                )
                repository.updateReadingProgress(openedProgress)
                repository.saveDocument(document.copy(lastOpenedTimestamp = System.currentTimeMillis()))
                _uiState.value = PdfReaderUiState(
                    document = document,
                    currentPage = openedProgress.currentPage,
                    lastProgressionDate = openedProgress.lastProgressionDate,
                    totalPages = document.totalPages,
                    isLoading = true
                )
                loadPage(
                    document,
                    openedProgress.currentPage,
                    openedProgress.lastProgressionDate
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = PdfReaderUiState(
                    isLoading = false,
                    error = exception.message ?: "Couldn't open this document"
                )
            }
        }
    }

    fun goToPage(page: Int) {
        val state = _uiState.value
        val document = state.document ?: return
        if (page !in 1..state.totalPages || page == state.currentPage) return

        autoPlayNextSpeechPage = false
        speechTextJob?.cancel()
        speechController?.setText("", page)
        _uiState.value = state.copy(
            currentPage = page,
            speechText = "",
            isSpeechTextLoading = false,
            speechTextError = null,
            speechTextPage = null,
            isLoading = true,
            error = null
        )
        loadPage(document, page, state.lastProgressionDate)
    }

    fun nextPage() = moveToAdjacentPage(direction = 1)

    fun previousPage() = moveToAdjacentPage(direction = -1)

    fun loadSpeechText() {
        val state = _uiState.value
        val document = state.document ?: return
        if (!document.textToSpeechEnabled) return
        val page = state.currentPage
        if (
            state.speechTextPage == page &&
            (state.isSpeechTextLoading || state.speechText.isNotBlank() || state.speechTextError != null)
        ) return
        speechTextJob?.cancel()
        _uiState.value = state.copy(
            speechText = "",
            isSpeechTextLoading = true,
            speechTextError = null,
            speechTextPage = page
        )
        speechTextJob = viewModelScope.launch {
            try {
                val text = normalizeSpeechText(
                    pdfEngine.extractPageText(context, document.localPdfPath, page)
                )
                if (_uiState.value.currentPage == page) {
                    speechController?.setText(text, page)
                    _uiState.value = _uiState.value.copy(
                        speechText = text,
                        isSpeechTextLoading = false,
                        speechTextError = if (text.isBlank()) {
                            "No selectable text on this page. Scanned pages need OCR."
                        } else {
                            null
                        }
                    )
                    if (autoPlayNextSpeechPage) {
                        if (text.isNotBlank()) {
                            autoPlayNextSpeechPage = false
                            speechController?.togglePlayback()
                        } else {
                            if (page < _uiState.value.totalPages) {
                                moveToAdjacentPage(direction = 1, autoPlaySpeech = true)
                            } else {
                                autoPlayNextSpeechPage = false
                            }
                        }
                    }
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (_uiState.value.currentPage == page) {
                    speechController?.setText("", page)
                    _uiState.value = _uiState.value.copy(
                        isSpeechTextLoading = false,
                        speechTextError = exception.message ?: "Couldn't extract text from this page"
                    )
                    if (autoPlayNextSpeechPage) {
                        if (page < _uiState.value.totalPages) {
                            moveToAdjacentPage(direction = 1, autoPlaySpeech = true)
                        } else {
                            autoPlayNextSpeechPage = false
                        }
                    }
                }
            }
        }
    }

    private fun moveToAdjacentPage(direction: Int, autoPlaySpeech: Boolean = false) {
        val state = _uiState.value
        val document = state.document ?: return
        if (state.totalPages <= 0) return
        val targetPage = ReadingProgression.adjacentPage(
            currentPage = state.currentPage,
            totalPages = state.totalPages,
            direction = direction
        )
        if (targetPage == state.currentPage) return
        autoPlayNextSpeechPage = autoPlaySpeech
        speechTextJob?.cancel()
        speechController?.setText("", targetPage)
        _uiState.value = state.copy(
            currentPage = targetPage,
            speechText = "",
            isSpeechTextLoading = false,
            speechTextError = null,
            speechTextPage = null,
            isLoading = true,
            error = null
        )
        loadPage(document, targetPage, state.lastProgressionDate)
    }

    fun addAnnotation(tool: String, points: String, annotationId: String? = null) {
        val state = _uiState.value
        if (state.document == null || points.isBlank()) return
        viewModelScope.launch {
            try {
                repository.addPageAnnotation(
                    PageAnnotation(
                        id = annotationId ?: UUID.randomUUID().toString(),
                        documentId = documentId,
                        pageNumber = state.currentPage,
                        tool = tool,
                        points = points
                    )
                )
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = exception.message ?: "Couldn't save annotation"
                )
            }
        }
    }

    fun eraseAnnotation(annotationId: String) {
        viewModelScope.launch {
            try {
                repository.deletePageAnnotation(annotationId)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = exception.message ?: "Couldn't erase annotation"
                )
            }
        }
    }

    fun renderAtZoom(zoom: Float) {
        val state = _uiState.value
        val document = state.document ?: return
        val page = state.currentPage
        if (zoom <= 1.15f) {
            zoomRenderJob?.cancel()
            return
        }

        zoomRenderJob?.cancel()
        zoomRenderJob = viewModelScope.launch {
            try {
                delay(250)
                val bitmap = pdfEngine.renderPage(
                    context,
                    document.localPdfPath,
                    page,
                    zoom
                )
                if (_uiState.value.currentPage == page) {
                    _uiState.value = _uiState.value.copy(bitmap = bitmap)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (_uiState.value.currentPage == page) {
                    _uiState.value = _uiState.value.copy(
                        error = exception.message ?: "Couldn't render this page at higher resolution"
                    )
                }
            }
        }
    }

    private fun loadPage(document: Document, page: Int, progressionDate: String) {
        renderJob?.cancel()
        zoomRenderJob?.cancel()
        annotationJob?.cancel()
        annotationJob = viewModelScope.launch {
            try {
                repository.getPageAnnotations(document.id, page).collectLatest { annotations ->
                    _uiState.value = _uiState.value.copy(annotations = annotations)
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = exception.message ?: "Couldn't load page annotations"
                )
            }
        }
        renderJob = viewModelScope.launch {
            try {
                repository.updateReadingProgress(
                    ReadingProgress(
                        documentId = document.id,
                        currentPage = page,
                        lastProgressionDate = progressionDate,
                        lastViewedTimestamp = System.currentTimeMillis()
                    )
                )
                val bitmap = pdfEngine.renderPage(context, document.localPdfPath, page)
                val links = pdfEngine.getPageLinks(context, document.localPdfPath, page)
                if (_uiState.value.currentPage == page) {
                    _uiState.value = _uiState.value.copy(
                        bitmap = bitmap,
                        links = links,
                        isLoading = false
                    )
                }
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                if (_uiState.value.currentPage == page) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Couldn't render this page"
                    )
                }
            }
        }
    }

    fun toggleSpeechPlayback() {
        speechController?.togglePlayback()
    }

    fun seekSpeechToWord(wordIndex: Int) {
        speechController?.seekToWord(wordIndex)
    }

    private fun advanceAfterSpeech() {
        val state = _uiState.value
        if (state.document?.textToSpeechEnabled != true || state.totalPages <= 1) return
        moveToAdjacentPage(direction = 1, autoPlaySpeech = true)
    }

    override fun onCleared() {
        speechStateJob?.cancel()
        speechTextJob?.cancel()
        speechController?.shutdown()
        speechController = null
        super.onCleared()
    }

    companion object {
        fun factory(context: Context, documentId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val database = NewDayDatabase.getDatabase(context.applicationContext)
                    val repository = OfflineDocumentRepository(database.documentDao())
                    return PdfReaderViewModel(context.applicationContext, documentId, repository) as T
                }
            }
    }
}
