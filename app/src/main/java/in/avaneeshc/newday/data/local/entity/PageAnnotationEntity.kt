package `in`.avaneeshc.newday.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import `in`.avaneeshc.newday.domain.model.PageAnnotation

@Entity(
    tableName = "page_annotations",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["documentId", "pageNumber"])]
)
data class PageAnnotationEntity(
    @androidx.room.PrimaryKey val id: String,
    val documentId: String,
    val pageNumber: Int,
    val tool: String,
    val points: String
)

fun PageAnnotationEntity.toDomainModel() = PageAnnotation(
    id = id,
    documentId = documentId,
    pageNumber = pageNumber,
    tool = tool,
    points = points
)

fun PageAnnotation.toEntity() = PageAnnotationEntity(
    id = id,
    documentId = documentId,
    pageNumber = pageNumber,
    tool = tool,
    points = points
)
