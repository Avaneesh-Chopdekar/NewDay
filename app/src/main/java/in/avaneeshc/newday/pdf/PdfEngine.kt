package `in`.avaneeshc.newday.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri

/**
 * Interface contract for PDF file operations and page rendering compatibility verification.
 */
interface PdfEngine {
    suspend fun importPdfToPrivateStorage(
        context: Context,
        uri: Uri,
        documentId: String
    ): PdfMetadata

    suspend fun renderPage(
        context: Context,
        localPath: String,
        pageNumber: Int,
        zoom: Float = 1f
    ): Bitmap

    suspend fun renderThumbnail(
        context: Context,
        localPath: String,
        pageNumber: Int = 1,
        maxDimension: Int = 360
    ): Bitmap

    suspend fun getPageLinks(
        context: Context,
        localPath: String,
        pageNumber: Int
    ): List<PdfLink>

    suspend fun extractPageText(
        context: Context,
        localPath: String,
        pageNumber: Int
    ): String

    fun isPdfSupported(): Boolean
}

data class PdfLink(
    val bounds: RectF,
    val uri: Uri
)

data class PdfMetadata(
    val title: String,
    val pageCount: Int,
    val fileSizeCountBytes: Long,
    val localPath: String
)
