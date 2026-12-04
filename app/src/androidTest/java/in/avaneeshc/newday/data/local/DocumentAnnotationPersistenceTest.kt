package `in`.avaneeshc.newday.data.local

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import `in`.avaneeshc.newday.data.local.entity.DocumentEntity
import `in`.avaneeshc.newday.data.local.entity.PageAnnotationEntity
import `in`.avaneeshc.newday.domain.model.ReadingMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentAnnotationPersistenceTest {

    @Test
    fun updatingDocumentDoesNotCascadeDeleteAnnotations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            NewDayDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val dao = database.documentDao()
            dao.insertDocument(
                DocumentEntity(
                    id = "document",
                    name = "Original title",
                    description = "",
                    localPdfPath = "/documents/test.pdf",
                    totalPages = 4,
                    readingMode = ReadingMode.CONTINUE_READING.name,
                    lastOpenedTimestamp = 1L,
                    creationTimestamp = 1L
                )
            )
            dao.insertPageAnnotation(
                PageAnnotationEntity(
                    id = "annotation",
                    documentId = "document",
                    pageNumber = 2,
                    tool = "PEN",
                    points = "0.1,0.2;0.3,0.4"
                )
            )

            dao.insertDocument(
                DocumentEntity(
                    id = "document",
                    name = "Updated title",
                    description = "Updated description",
                    localPdfPath = "/documents/test.pdf",
                    totalPages = 4,
                    readingMode = ReadingMode.CONTINUE_READING.name,
                    lastOpenedTimestamp = 2L,
                    creationTimestamp = 1L
                )
            )

            val annotations = dao.getPageAnnotations("document", 2).first()
            assertEquals(1, annotations.size)
            assertEquals("annotation", annotations.single().id)
        } finally {
            database.close()
        }
    }
}
