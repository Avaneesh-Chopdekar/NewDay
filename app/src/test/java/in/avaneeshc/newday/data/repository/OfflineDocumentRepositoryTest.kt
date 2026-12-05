package `in`.avaneeshc.newday.data.repository

import `in`.avaneeshc.newday.data.local.entity.DocumentEntity
import `in`.avaneeshc.newday.data.local.entity.toDomainModel
import `in`.avaneeshc.newday.data.local.entity.toEntity
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.ReadingMode
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineDocumentRepositoryTest {

    @Test
    fun documentEntity_toDomainModel_convertsCorrectly() {
        val entity = DocumentEntity(
            id = "doc-123",
            name = "Workout Program.pdf",
            description = "Chest and arms routine",
            localPdfPath = "content://media/external/file/123",
            totalPages = 45,
            readingMode = "DAILY_PROGRESSION",
            lastOpenedTimestamp = 1000L,
            creationTimestamp = 500L,
            textToSpeechEnabled = true
        )

        val domainModel = entity.toDomainModel()

        assertEquals("doc-123", domainModel.id)
        assertEquals("Workout Program.pdf", domainModel.name)
        assertEquals("Chest and arms routine", domainModel.description)
        assertEquals("content://media/external/file/123", domainModel.localPdfPath)
        assertEquals(45, domainModel.totalPages)
        assertEquals(ReadingMode.DAILY_PROGRESSION, domainModel.readingMode)
        assertEquals(1000L, domainModel.lastOpenedTimestamp)
        assertEquals(500L, domainModel.creationTimestamp)
        assertEquals(true, domainModel.textToSpeechEnabled)
    }

    @Test
    fun document_toEntity_convertsCorrectly() {
        val document = Document(
            id = "doc-456",
            name = "Kotlin in Action",
            description = "Programming book",
            localPdfPath = "content://media/external/file/456",
            totalPages = 350,
            readingMode = ReadingMode.CONTINUE_READING,
            lastOpenedTimestamp = 2000L,
            creationTimestamp = 1500L,
            textToSpeechEnabled = true
        )

        val entity = document.toEntity()

        assertEquals("doc-456", entity.id)
        assertEquals("Kotlin in Action", entity.name)
        assertEquals("Programming book", entity.description)
        assertEquals("content://media/external/file/456", entity.localPdfPath)
        assertEquals(350, entity.totalPages)
        assertEquals("CONTINUE_READING", entity.readingMode)
        assertEquals(2000L, entity.lastOpenedTimestamp)
        assertEquals(1500L, entity.creationTimestamp)
        assertEquals(true, entity.textToSpeechEnabled)
    }
}
