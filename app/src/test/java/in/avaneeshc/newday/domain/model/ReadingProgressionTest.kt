package `in`.avaneeshc.newday.domain.model

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingProgressionTest {

    private val today = LocalDate.of(2026, 12, 4)
    private val document = Document(
        id = "daily-doc",
        name = "Reading plan",
        localPdfPath = "/documents/reading.pdf",
        totalPages = 10,
        readingMode = ReadingMode.DAILY_PROGRESSION
    )

    @Test
    fun firstOpenStartsOnPageOneAndRecordsToday() {
        val progress = ReadingProgression.onDocumentOpened(document, null, today)

        assertEquals(1, progress.currentPage)
        assertEquals(today.toString(), progress.lastProgressionDate)
    }

    @Test
    fun reopeningOnSameDayDoesNotAdvanceAgain() {
        val previous = ReadingProgress(
            documentId = document.id,
            currentPage = 4,
            lastProgressionDate = today.toString()
        )

        val progress = ReadingProgression.onDocumentOpened(document, previous, today)

        assertEquals(4, progress.currentPage)
        assertEquals(today.toString(), progress.lastProgressionDate)
    }

    @Test
    fun openingOnANewDayAdvancesExactlyOnePage() {
        val previous = ReadingProgress(
            documentId = document.id,
            currentPage = 4,
            lastProgressionDate = today.minusDays(1).toString()
        )

        val progress = ReadingProgression.onDocumentOpened(document, previous, today)

        assertEquals(5, progress.currentPage)
        assertEquals(today.toString(), progress.lastProgressionDate)
    }

    @Test
    fun nextDayAdvancesFromThePageManuallySelectedToday() {
        val manuallySelected = ReadingProgress(
            documentId = document.id,
            currentPage = 8,
            lastProgressionDate = today.toString()
        )

        val progress = ReadingProgression.onDocumentOpened(
            document,
            manuallySelected,
            today.plusDays(1)
        )

        assertEquals(9, progress.currentPage)
        assertEquals(today.plusDays(1).toString(), progress.lastProgressionDate)
    }

    @Test
    fun dailyProgressionWrapsFromLastPageToFirst() {
        val previous = ReadingProgress(
            documentId = document.id,
            currentPage = document.totalPages,
            lastProgressionDate = today.minusDays(1).toString()
        )

        val progress = ReadingProgression.onDocumentOpened(document, previous, today)

        assertEquals(1, progress.currentPage)
    }

    @Test
    fun previousDateDoesNotCauseAnotherDailyAdvance() {
        val futureSavedProgress = ReadingProgress(
            documentId = document.id,
            currentPage = 4,
            lastProgressionDate = today.plusDays(1).toString()
        )

        val progress = ReadingProgression.onDocumentOpened(
            document,
            futureSavedProgress,
            today
        )

        assertEquals(4, progress.currentPage)
        assertEquals(today.plusDays(1).toString(), progress.lastProgressionDate)
    }

    @Test
    fun adjacentPageNavigationWrapsAtBothEnds() {
        assertEquals(1, ReadingProgression.adjacentPage(10, 10, 1))
        assertEquals(10, ReadingProgression.adjacentPage(1, 10, -1))
    }

    @Test
    fun adjacentNavigationHandlesSinglePageAndInvalidPageValues() {
        assertEquals(1, ReadingProgression.adjacentPage(1, 1, 1))
        assertEquals(1, ReadingProgression.adjacentPage(1, 1, -1))
        assertEquals(2, ReadingProgression.adjacentPage(0, 10, 1))
        assertEquals(9, ReadingProgression.adjacentPage(11, 10, -1))
    }

    @Test
    fun nonDailyModesResumeSavedPage() {
        val continueReading = document.copy(readingMode = ReadingMode.CONTINUE_READING)
        val previous = ReadingProgress(
            documentId = document.id,
            currentPage = 6,
            lastProgressionDate = today.minusDays(2).toString()
        )

        val progress = ReadingProgression.onDocumentOpened(continueReading, previous, today)

        assertEquals(6, progress.currentPage)
        assertEquals(previous.lastProgressionDate, progress.lastProgressionDate)
    }
}
