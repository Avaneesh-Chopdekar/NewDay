package `in`.avaneeshc.newday.domain.model

data class Document(
    val id: String,
    val name: String,
    val description: String = "",
    val localPdfPath: String,
    val totalPages: Int = 0,
    val readingMode: ReadingMode = ReadingMode.CONTINUE_READING,
    val lastOpenedTimestamp: Long = 0L,
    val creationTimestamp: Long = System.currentTimeMillis(),
    val contentHash: String = "",
    val textToSpeechEnabled: Boolean = false
)
