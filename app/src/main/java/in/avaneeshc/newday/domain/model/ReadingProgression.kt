package `in`.avaneeshc.newday.domain.model

import java.time.LocalDate

object ReadingProgression {
    fun adjacentPage(currentPage: Int, totalPages: Int, direction: Int): Int {
        val pageCount = totalPages.coerceAtLeast(1)
        val page = currentPage.coerceIn(1, pageCount)
        return when {
            direction > 0 -> page % pageCount + 1
            direction < 0 -> (page - 2 + pageCount) % pageCount + 1
            else -> page
        }
    }

    fun onDocumentOpened(
        document: Document,
        savedProgress: ReadingProgress?,
        today: LocalDate
    ): ReadingProgress {
        val lastPage = document.totalPages.coerceAtLeast(1)
        val savedPage = (savedProgress?.currentPage ?: 1).coerceIn(1, lastPage)
        val todayString = today.toString()
        val savedDate = savedProgress?.lastProgressionDate
            ?.takeIf(String::isNotBlank)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val (page, progressionDate) = when (document.readingMode) {
            ReadingMode.DAILY_PROGRESSION -> when {
                savedProgress == null -> 1 to todayString
                savedDate == null -> savedPage to todayString
                today.isAfter(savedDate) ->
                    adjacentPage(savedPage, lastPage, 1) to todayString
                else -> savedPage to savedProgress.lastProgressionDate
            }
            ReadingMode.CONTINUE_READING,
            ReadingMode.MANUAL -> savedPage to savedProgress?.lastProgressionDate.orEmpty()
        }

        return ReadingProgress(
            documentId = document.id,
            currentPage = page,
            lastProgressionDate = progressionDate,
            lastViewedTimestamp = System.currentTimeMillis()
        )
    }
}
