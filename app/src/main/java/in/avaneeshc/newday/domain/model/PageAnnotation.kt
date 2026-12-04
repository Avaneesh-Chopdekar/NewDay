package `in`.avaneeshc.newday.domain.model

data class PageAnnotation(
    val id: String,
    val documentId: String,
    val pageNumber: Int,
    val tool: String,
    val points: String
)
