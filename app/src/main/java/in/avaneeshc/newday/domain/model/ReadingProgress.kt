package `in`.avaneeshc.newday.domain.model

data class ReadingProgress(
    val documentId: String,
    val currentPage: Int = 1,
    val lastProgressionDate: String = "",
    val lastViewedTimestamp: Long = System.currentTimeMillis()
)
