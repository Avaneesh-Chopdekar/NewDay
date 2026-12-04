package `in`.avaneeshc.newday.data.repository

import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.DocumentNote
import `in`.avaneeshc.newday.domain.model.PageAnnotation
import `in`.avaneeshc.newday.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow

/**
 * Lightweight repository interface for PDF document management and reading progression.
 */
interface DocumentRepository {
    fun getAllDocuments(): Flow<List<Document>>
    fun getDocumentById(id: String): Flow<Document?>
    fun getReadingProgress(documentId: String): Flow<ReadingProgress?>
    fun getDocumentNotes(documentId: String): Flow<List<DocumentNote>>
    fun getPageAnnotations(documentId: String, pageNumber: Int): Flow<List<PageAnnotation>>

    suspend fun saveDocument(document: Document)
    suspend fun updateReadingProgress(progress: ReadingProgress)
    suspend fun addDocumentNote(note: DocumentNote)
    suspend fun addPageAnnotation(annotation: PageAnnotation)
    suspend fun deletePageAnnotation(annotationId: String)
    suspend fun deleteDocument(id: String)
}
