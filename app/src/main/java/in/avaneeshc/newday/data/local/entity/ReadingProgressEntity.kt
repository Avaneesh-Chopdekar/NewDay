package `in`.avaneeshc.newday.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import `in`.avaneeshc.newday.domain.model.ReadingProgress

@Entity(tableName = "reading_progress")
data class ReadingProgressEntity(
    @PrimaryKey
    val documentId: String,
    val currentPage: Int,
    val lastProgressionDate: String,
    val lastViewedTimestamp: Long
)

fun ReadingProgressEntity.toDomainModel(): ReadingProgress {
    return ReadingProgress(
        documentId = documentId,
        currentPage = currentPage,
        lastProgressionDate = lastProgressionDate,
        lastViewedTimestamp = lastViewedTimestamp
    )
}

fun ReadingProgress.toEntity(): ReadingProgressEntity {
    return ReadingProgressEntity(
        documentId = documentId,
        currentPage = currentPage,
        lastProgressionDate = lastProgressionDate,
        lastViewedTimestamp = lastViewedTimestamp
    )
}
