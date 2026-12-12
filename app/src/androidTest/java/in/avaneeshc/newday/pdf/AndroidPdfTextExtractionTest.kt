package `in`.avaneeshc.newday.pdf

import androidx.test.core.app.ApplicationProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AndroidPdfTextExtractionTest {

    @Test
    fun extractsSelectableTextFromRequestedPage() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pdfFile = File(context.cacheDir, "speech-text-test.pdf")
        PDFBoxResourceLoader.init(context)
        PDDocument().use { document ->
            val page = PDPage()
            document.addPage(page)
            PDPageContentStream(document, page).use { stream ->
                stream.beginText()
                stream.setFont(PDType1Font.HELVETICA, 12f)
                stream.newLineAtOffset(40f, 700f)
                stream.showText("NewDay speech extraction works")
                stream.endText()
            }
            document.save(pdfFile)
        }

        try {
            val text = AndroidPdfEngine().extractPageText(
                context = context,
                localPath = pdfFile.absolutePath,
                pageNumber = 1
            )
            assertTrue(text.contains("NewDay speech extraction works"))
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun rendersFirstPageThumbnailWithinRequestedBounds() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pdfFile = File(context.cacheDir, "cover-thumbnail-test.pdf")
        PDFBoxResourceLoader.init(context)
        PDDocument().use { document ->
            document.addPage(PDPage())
            document.save(pdfFile)
        }

        try {
            val bitmap = AndroidPdfEngine().renderThumbnail(
                context = context,
                localPath = pdfFile.absolutePath,
                maxDimension = 240
            )
            assertTrue(bitmap.width in 1..240)
            assertTrue(bitmap.height in 1..240)
            assertTrue(maxOf(bitmap.width, bitmap.height) == 240)
        } finally {
            pdfFile.delete()
        }
    }
}
