package `in`.avaneeshc.newday.pdf

import android.content.Context
import android.graphics.RectF
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class AndroidPdfEngine : PdfEngine {

    override suspend fun extractPageText(
        context: Context,
        localPath: String,
        pageNumber: Int
    ): String = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        val document = if (localPath.startsWith("content://")) {
            val input = context.contentResolver.openInputStream(Uri.parse(localPath))
                ?: throw IOException("The PDF file is no longer available")
            input.use { stream ->
                PDDocument.load(stream, MemoryUsageSetting.setupMixed(8L * 1024 * 1024))
            }
        } else {
            val file = File(localPath)
            if (!file.isFile) throw IOException("The PDF file is missing")
            PDDocument.load(file, MemoryUsageSetting.setupMixed(8L * 1024 * 1024))
        }
        document.use { pdf ->
            if (pageNumber !in 1..pdf.numberOfPages) {
                throw IOException("Page $pageNumber is outside this PDF")
            }
            PDFTextStripper().apply {
                startPage = pageNumber
                endPage = pageNumber
            }.getText(pdf).trim()
        }
    }

    override suspend fun importPdfToPrivateStorage(
        context: Context,
        uri: Uri,
        documentId: String
    ): PdfMetadata = withContext(Dispatchers.IO) {
        val documentsDirectory = File(context.filesDir, "documents")
        if (!documentsDirectory.exists() && !documentsDirectory.mkdirs()) {
            throw IOException("Couldn't create private document storage")
        }

        val temporaryFile = File(documentsDirectory, "$documentId.pdf.tmp")
        val destinationFile = File(documentsDirectory, "$documentId.pdf")
        try {
            var title: String? = null
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst()) {
                    if (nameIndex != -1) title = cursor.getString(nameIndex)
                }
            }

            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Couldn't open the selected PDF")
            input.use { source ->
                FileOutputStream(temporaryFile).use { destination ->
                    source.copyTo(destination)
                    destination.fd.sync()
                }
            }

            val pageCount = ParcelFileDescriptor.open(
                temporaryFile,
                ParcelFileDescriptor.MODE_READ_ONLY
            ).use { descriptor ->
                PdfRenderer(descriptor).use { renderer -> renderer.pageCount }
            }
            if (pageCount <= 0) {
                throw IOException("The selected PDF has no readable pages")
            }

            if (!temporaryFile.renameTo(destinationFile)) {
                throw IOException("Couldn't save the PDF in private storage")
            }

            val displayTitle = (title ?: uri.lastPathSegment ?: "Document")
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
            PdfMetadata(
                title = displayTitle,
                pageCount = pageCount,
                fileSizeCountBytes = destinationFile.length(),
                localPath = destinationFile.absolutePath
            )
        } catch (exception: Exception) {
            temporaryFile.delete()
            destinationFile.delete()
            throw exception
        }
    }

    override suspend fun renderPage(
        context: Context,
        localPath: String,
        pageNumber: Int,
        zoom: Float
    ): Bitmap =
        withContext(Dispatchers.IO) {
            val descriptor = if (localPath.startsWith("content://")) {
                context.contentResolver.openFileDescriptor(Uri.parse(localPath), "r")
                    ?: throw IOException("The PDF file is no longer available")
            } else {
                val file = File(localPath)
                if (!file.isFile) throw IOException("The PDF file is missing")
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            }
            descriptor.use { pdfDescriptor ->
                PdfRenderer(pdfDescriptor).use { renderer ->
                    if (pageNumber !in 1..renderer.pageCount) {
                        throw IOException("Page $pageNumber is outside this PDF")
                    }

                    renderer.openPage(pageNumber - 1).use { page ->
                        val baseScale = 1800f / maxOf(page.width, page.height)
                        val zoomScale = baseScale * zoom.coerceIn(1f, 5f)
                        val maxDimensionScale = 4096f / maxOf(page.width, page.height)
                        val maxPixelScale = kotlin.math.sqrt(
                            16_000_000.0 / (page.width.toDouble() * page.height)
                        ).toFloat()
                        val scale = minOf(zoomScale, maxDimensionScale, maxPixelScale)
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }

    override suspend fun renderThumbnail(
        context: Context,
        localPath: String,
        pageNumber: Int,
        maxDimension: Int
    ): Bitmap = withContext(Dispatchers.IO) {
        require(maxDimension > 0) { "Thumbnail dimensions must be positive" }
        openPdfDescriptor(context, localPath).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (pageNumber !in 1..renderer.pageCount) {
                    throw IOException("Page $pageNumber is outside this PDF")
                }
                renderer.openPage(pageNumber - 1).use { page ->
                    val scale = maxDimension.toFloat() / maxOf(page.width, page.height)
                    val bitmap = Bitmap.createBitmap(
                        (page.width * scale).toInt().coerceAtLeast(1),
                        (page.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888
                    )
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        }
    }

    override suspend fun getPageLinks(
        context: Context,
        localPath: String,
        pageNumber: Int
    ): List<PdfLink> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < 35) return@withContext emptyList()

        val descriptor = openPdfDescriptor(context, localPath)
        descriptor.use { pdfDescriptor ->
            PdfRenderer(pdfDescriptor).use { renderer ->
                if (pageNumber !in 1..renderer.pageCount) return@withContext emptyList()
                renderer.openPage(pageNumber - 1).use { page ->
                    page.linkContents.flatMap { link ->
                        link.bounds.map { bounds ->
                            PdfLink(
                                bounds = RectF(
                                    bounds.left / page.width,
                                    bounds.top / page.height,
                                    bounds.right / page.width,
                                    bounds.bottom / page.height
                                ),
                                uri = link.uri
                            )
                        }
                    }
                }
            }
        }
    }

    private fun openPdfDescriptor(context: Context, localPath: String): ParcelFileDescriptor {
        return if (localPath.startsWith("content://")) {
            context.contentResolver.openFileDescriptor(Uri.parse(localPath), "r")
                ?: throw IOException("The PDF file is no longer available")
        } else {
            val file = File(localPath)
            if (!file.isFile) throw IOException("The PDF file is missing")
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }
    }

    override fun isPdfSupported(): Boolean {
        return true
    }
}
