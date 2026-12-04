package `in`.avaneeshc.newday.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import `in`.avaneeshc.newday.domain.model.DocumentNote

@Entity(tableName = "document_notes")
data class DocumentNoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val documentId: String,
    val pageNumber: Int,
    val noteContent: String
)

fun DocumentNoteEntity.toDomainModel(): DocumentNote {
    return DocumentNote(
        documentId = documentId,
        pageNumber = pageNumber,
        noteContent = noteContent
    )
}

fun DocumentNote.toEntity(): DocumentNoteEntity {
    return DocumentNoteEntity(
        documentId = documentId,
        pageNumber = pageNumber,
        noteContent = noteContent
    )
}
