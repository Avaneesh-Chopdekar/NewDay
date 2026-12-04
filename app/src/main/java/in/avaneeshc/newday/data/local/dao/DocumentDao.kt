package `in`.avaneeshc.newday.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import `in`.avaneeshc.newday.data.local.entity.DocumentEntity
import `in`.avaneeshc.newday.data.local.entity.DocumentNoteEntity
import `in`.avaneeshc.newday.data.local.entity.PageAnnotationEntity
import `in`.avaneeshc.newday.data.local.entity.ReadingProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {

    @Query("SELECT * FROM documents ORDER BY lastOpenedTimestamp DESC, creationTimestamp DESC")
    fun getAllDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id")
    fun getDocumentById(id: String): Flow<DocumentEntity?>

    @Upsert
    suspend fun insertDocument(document: DocumentEntity)

    @Query("DELETE FROM reading_progress WHERE documentId = :id")
    suspend fun deleteReadingProgress(id: String)

    @Query("DELETE FROM document_notes WHERE documentId = :id")
    suspend fun deleteDocumentNotes(id: String)

    @Query("DELETE FROM page_annotations WHERE documentId = :id")
    suspend fun deletePageAnnotations(id: String)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocumentRow(id: String)

    @Transaction
    suspend fun deleteDocument(id: String) {
        deletePageAnnotations(id)
        deleteDocumentNotes(id)
        deleteReadingProgress(id)
        deleteDocumentRow(id)
    }

    @Query("SELECT * FROM reading_progress WHERE documentId = :documentId")
    fun getReadingProgress(documentId: String): Flow<ReadingProgressEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadingProgress(progress: ReadingProgressEntity)

    @Query("SELECT * FROM document_notes WHERE documentId = :documentId ORDER BY pageNumber ASC")
    fun getDocumentNotes(documentId: String): Flow<List<DocumentNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocumentNote(note: DocumentNoteEntity)

    @Query("SELECT * FROM page_annotations WHERE documentId = :documentId AND pageNumber = :pageNumber")
    fun getPageAnnotations(documentId: String, pageNumber: Int): Flow<List<PageAnnotationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPageAnnotation(annotation: PageAnnotationEntity)

    @Query("DELETE FROM page_annotations WHERE id = :annotationId")
    suspend fun deletePageAnnotation(annotationId: String)
}
