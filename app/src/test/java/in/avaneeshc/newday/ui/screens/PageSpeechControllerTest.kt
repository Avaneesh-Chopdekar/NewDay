package `in`.avaneeshc.newday.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageSpeechControllerTest {

    @Test
    fun splitsLongTextIntoSeekableChunksWithoutDroppingWords() {
        val text = "one two three four five six"

        val chunks = splitSpeechText(text, maxChunkLength = 9)

        assertEquals(listOf("one two", "three", "four five", "six"), chunks)
        assertEquals(text, chunks.joinToString(" "))
    }

    @Test
    fun emptyTextProducesNoChunks() {
        assertTrue(splitSpeechText("  \n ").isEmpty())
    }

    @Test
    fun longSingleWordRemainsSpeakable() {
        val word = "a".repeat(300)

        assertEquals(listOf(word), splitSpeechText(word, maxChunkLength = 20))
    }

    @Test
    fun normalizesPdfLineBreaksIntoNaturalSpacing() {
        val text = "A sentence ends here.\nThe next line follows smoothly.\n\nNew paragraph."

        assertEquals(
            "A sentence ends here. The next line follows smoothly. New paragraph.",
            normalizeSpeechText(text)
        )
    }

    @Test
    fun keepsFirstLineSeparateAsThePageHeading() {
        assertEquals(
            listOf("Chapter One", "The page content starts here."),
            splitSpeechText("Chapter One\nThe page content starts here.")
        )
    }

    @Test
    fun keepsOnlyLikelyTitleBreakAndJoinsBodyLineWraps() {
        assertEquals(
            "Chapter One\nThis is the first line of content and it continues smoothly.",
            normalizeSpeechText("Chapter One\nThis is the first line of content\nand it continues smoothly.")
        )
    }

    @Test
    fun joinsWordsHyphenatedAtPdfLineBreaks() {
        assertEquals("This is a hyphenated word.", normalizeSpeechText("This is a hyphen-\nated word."))
    }

    @Test
    fun mapsMediaSeekPositionsToSpeechWords() {
        assertEquals(0, wordIndexForMediaPosition(0L, 5))
        assertEquals(2, wordIndexForMediaPosition(600L, 5))
        assertEquals(4, wordIndexForMediaPosition(speechPageDurationMs(5), 5))
        assertEquals(4, wordIndexForMediaPosition(Long.MAX_VALUE, 5))
        assertEquals(0, wordIndexForMediaPosition(600L, 0))
        assertEquals(0L, speechPagePositionMs(0, 5))
        assertEquals(speechPageDurationMs(5), speechPagePositionMs(4, 5))
        assertEquals(0L, speechPagePositionMs(0, 0))
    }
}
