package `in`.avaneeshc.newday.data.repository

import `in`.avaneeshc.newday.data.local.dao.DocumentDao
import `in`.avaneeshc.newday.data.local.entity.toDomainModel
import `in`.avaneeshc.newday.data.local.entity.toEntity
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.DocumentNote
import `in`.avaneeshc.newday.domain.model.PageAnnotation
import `in`.avaneeshc.newday.domain.model.ReadingProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class OfflineDocumentRepository(
    private val documentDao: DocumentDao
) : DocumentRepository {

    override fun getAllDocuments(): Flow<List<Document>> {
        return documentDao.getAllDocuments().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override fun getDocumentById(id: String): Flow<Document?> {
        return documentDao.getDocumentById(id).map { entity ->
            entity?.toDomainModel()
        }
    }

    override fun getReadingProgress(documentId: String): Flow<ReadingProgress?> {
        return documentDao.getReadingProgress(documentId).map { entity ->
            entity?.toDomainModel()
        }
    }

    override fun getDocumentNotes(documentId: String): Flow<List<DocumentNote>> {
        return documentDao.getDocumentNotes(documentId).map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override fun getPageAnnotations(
        documentId: String,
        pageNumber: Int
    ): Flow<List<PageAnnotation>> {
        return documentDao.getPageAnnotations(documentId, pageNumber).map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override suspend fun saveDocument(document: Document) {
        documentDao.insertDocument(document.toEntity())
    }

    override suspend fun updateReadingProgress(progress: ReadingProgress) {
        documentDao.insertReadingProgress(progress.toEntity())
    }

    override suspend fun addDocumentNote(note: DocumentNote) {
        documentDao.insertDocumentNote(note.toEntity())
    }

    override suspend fun addPageAnnotation(annotation: PageAnnotation) {
        documentDao.insertPageAnnotation(annotation.toEntity())
    }

    override suspend fun deletePageAnnotation(annotationId: String) {
        documentDao.deletePageAnnotation(annotationId)
    }

    override suspend fun deleteDocument(id: String) {
        documentDao.deleteDocument(id)
    }
}
