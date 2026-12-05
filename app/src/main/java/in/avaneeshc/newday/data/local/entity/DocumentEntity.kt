package `in`.avaneeshc.newday.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
import `in`.avaneeshc.newday.domain.model.Document
import `in`.avaneeshc.newday.domain.model.ReadingMode

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val description: String,
    val localPdfPath: String,
    val totalPages: Int,
    val readingMode: String,
    val lastOpenedTimestamp: Long,
    val creationTimestamp: Long,
    @ColumnInfo(defaultValue = "''")
    val contentHash: String = "",
    @ColumnInfo(defaultValue = "0")
    val textToSpeechEnabled: Boolean = false
)

fun DocumentEntity.toDomainModel(): Document {
    return Document(
        id = id,
        name = name,
        description = description,
        localPdfPath = localPdfPath,
        totalPages = totalPages,
        readingMode = try {
            ReadingMode.valueOf(readingMode)
        } catch (_: Exception) {
            ReadingMode.CONTINUE_READING
        },
        lastOpenedTimestamp = lastOpenedTimestamp,
        creationTimestamp = creationTimestamp,
        contentHash = contentHash,
        textToSpeechEnabled = textToSpeechEnabled
    )
}

fun Document.toEntity(): DocumentEntity {
    return DocumentEntity(
        id = id,
        name = name,
        description = description,
        localPdfPath = localPdfPath,
        totalPages = totalPages,
        readingMode = readingMode.name,
        lastOpenedTimestamp = lastOpenedTimestamp,
        creationTimestamp = creationTimestamp,
        contentHash = contentHash,
        textToSpeechEnabled = textToSpeechEnabled
    )
}
