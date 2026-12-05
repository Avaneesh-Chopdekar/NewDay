package `in`.avaneeshc.newday.ui.screens

import android.content.Context
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

data class SpeechPlaybackState(
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val chunkIndex: Int = 0,
    val chunkCount: Int = 0,
    val wordIndex: Int = 0,
    val wordCount: Int = 0,
    val wordStart: Int = -1,
    val wordEnd: Int = -1,
    val completed: Boolean = false,
    val error: String? = null
)

private data class SpeechWord(val start: Int, val end: Int)
private data class SpeechChunk(val text: String, val start: Int, val end: Int)

internal fun splitSpeechText(text: String, maxChunkLength: Int = 3500): List<String> =
    buildSpeechChunks(text, maxChunkLength).map(SpeechChunk::text)

internal fun normalizeSpeechText(text: String): String =
    text.replace(Regex("(?<=\\p{L})-\\s+(?=\\p{Ll})"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

private fun buildSpeechChunks(text: String, maxChunkLength: Int): List<SpeechChunk> {
    val wordMatches = Regex("\\S+").findAll(text).toList()
    if (wordMatches.isEmpty()) return emptyList()

    val chunks = mutableListOf<SpeechChunk>()
    var chunkStart = wordMatches.first().range.first
    var chunkEnd = chunkStart
    for (match in wordMatches) {
        val wordEnd = match.range.last + 1
        if (chunkEnd > chunkStart && wordEnd - chunkStart > maxChunkLength) {
            chunks += SpeechChunk(text.substring(chunkStart, chunkEnd), chunkStart, chunkEnd)
            chunkStart = match.range.first
        }
        chunkEnd = wordEnd
    }
    if (chunkEnd > chunkStart) {
        chunks += SpeechChunk(text.substring(chunkStart, chunkEnd), chunkStart, chunkEnd)
    }
    return chunks
}

class PageSpeechController(context: Context) {
    private val mutableState = MutableStateFlow(SpeechPlaybackState())
    val state: StateFlow<SpeechPlaybackState> = mutableState
    private val chunks = mutableListOf<SpeechChunk>()
    private val words = mutableListOf<SpeechWord>()
    @Volatile
    private var activeUtteranceOffset = 0
    private var resumeOffset = 0
    private var engine: TextToSpeech? = null
    private var initialized = false
    @Volatile
    private var generation = 0

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            val languageStatus = if (status == TextToSpeech.SUCCESS) {
                engine?.setLanguage(Locale.getDefault()) ?: TextToSpeech.LANG_MISSING_DATA
            } else {
                TextToSpeech.LANG_MISSING_DATA
            }
            initialized = status == TextToSpeech.SUCCESS &&
                languageStatus >= TextToSpeech.LANG_AVAILABLE
            if (initialized) {
                val locale = Locale.getDefault()
                engine?.voices
                    ?.asSequence()
                    ?.filter {
                        it.locale.language.equals(locale.language, ignoreCase = true) &&
                            !it.isNetworkConnectionRequired
                    }
                    ?.maxWithOrNull(
                        compareBy<Voice>(
                            { it.locale.country.equals(locale.country, ignoreCase = true) },
                            { it.quality }
                        )
                    )
                    ?.let { engine?.setVoice(it) }
                engine?.setSpeechRate(0.96f)
            }
            mutableState.value = mutableState.value.copy(
                isReady = initialized,
                error = if (initialized) {
                    null
                } else {
                    "Text-to-speech language data is unavailable on this device"
                }
            )
        }.also { tts ->
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                @RequiresApi(Build.VERSION_CODES.O)
                override fun onRangeStart(
                    utteranceId: String?,
                    start: Int,
                    end: Int,
                    frame: Int
                ) {
                    val utteranceGeneration = utteranceId
                        ?.substringBefore(':')
                        ?.toIntOrNull() ?: return
                    if (utteranceGeneration != generation) return
                    val absoluteStart = activeUtteranceOffset + start
                    val absoluteEnd = activeUtteranceOffset + end
                    val wordIndex = words.indexOfFirst { word ->
                        word.start < absoluteEnd && word.end > absoluteStart
                    }
                    if (wordIndex >= 0) {
                        resumeOffset = words[wordIndex].start
                        mutableState.value = mutableState.value.copy(
                            wordIndex = wordIndex,
                            wordStart = words[wordIndex].start,
                            wordEnd = words[wordIndex].end
                        )
                    }
                }

                override fun onDone(utteranceId: String?) {
                    val utteranceGeneration = utteranceId
                        ?.substringBefore(':')
                        ?.toIntOrNull() ?: return
                    if (utteranceGeneration != generation) return
                    val nextIndex = mutableState.value.chunkIndex + 1
                    if (nextIndex < chunks.size) {
                        val nextChunk = chunks[nextIndex]
                        val nextWordIndex = words.indexOfFirst { it.start >= nextChunk.start }
                            .coerceAtLeast(0)
                        mutableState.value = mutableState.value.copy(
                            chunkIndex = nextIndex,
                            wordIndex = nextWordIndex,
                            wordStart = words[nextWordIndex].start,
                            wordEnd = words[nextWordIndex].end
                        )
                        speakChunk(nextIndex, utteranceGeneration)
                    } else {
                        mutableState.value = mutableState.value.copy(
                            isPlaying = false,
                            completed = true
                        )
                    }
                }

                @Deprecated("Deprecated in Android")
                override fun onError(utteranceId: String?) {
                    handleSpeechError(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    handleSpeechError(utteranceId)
                }
            })
        }
    }

    fun setText(text: String) {
        generation += 1
        engine?.stop()
        chunks.clear()
        chunks += buildSpeechChunks(text, maxChunkLength = 3500)
        words.clear()
        words += Regex("\\S+").findAll(text).map { match ->
            SpeechWord(match.range.first, match.range.last + 1)
        }
        resumeOffset = words.firstOrNull()?.start ?: 0
        mutableState.value = mutableState.value.copy(
            isPlaying = false,
            chunkIndex = 0,
            chunkCount = chunks.size,
            wordIndex = 0,
            wordCount = words.size,
            wordStart = words.firstOrNull()?.start ?: -1,
            wordEnd = words.firstOrNull()?.end ?: -1,
            completed = false,
            error = null
        )
    }

    fun togglePlayback() {
        val current = mutableState.value
        if (current.isPlaying) {
            generation += 1
            engine?.stop()
            mutableState.value = current.copy(isPlaying = false)
            return
        }
        if (!initialized) {
            mutableState.value = current.copy(error = "Text-to-speech is still initializing")
            return
        }
        if (chunks.isEmpty()) return

        val index = if (current.completed) 0 else current.chunkIndex
        generation += 1
        mutableState.value = current.copy(
            isPlaying = true,
            chunkIndex = index,
            completed = false,
            error = null
        )
        val offset = if (current.completed) chunks.first().start else resumeOffset
        speakChunk(index, generation, offset)
    }

    fun seekToWord(index: Int) {
        if (words.isEmpty()) return
        val wasPlaying = mutableState.value.isPlaying
        generation += 1
        engine?.stop()
        val targetWord = index.coerceIn(words.indices)
        val targetOffset = words[targetWord].start
        val targetChunk = chunks.indexOfFirst { targetOffset in it.start until it.end }
            .coerceAtLeast(0)
        mutableState.value = mutableState.value.copy(
            chunkIndex = targetChunk,
            wordIndex = targetWord,
            wordStart = words[targetWord].start,
            wordEnd = words[targetWord].end,
            isPlaying = wasPlaying,
            completed = false,
            error = null
        )
        resumeOffset = targetOffset
        if (wasPlaying) {
            mutableState.value = mutableState.value.copy(isPlaying = true)
            speakChunk(targetChunk, generation, targetOffset)
        }
    }

    fun shutdown() {
        generation += 1
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private fun speakChunk(index: Int, utteranceGeneration: Int, startOffset: Int? = null) {
        val chunk = chunks[index]
        val offset = (startOffset ?: chunk.start).coerceIn(chunk.start, chunk.end)
        activeUtteranceOffset = offset
        val result = engine?.speak(
            chunk.text.substring(offset - chunk.start),
            TextToSpeech.QUEUE_FLUSH,
            null,
            "$utteranceGeneration:$index"
        ) ?: TextToSpeech.ERROR
        if (result == TextToSpeech.ERROR) {
            mutableState.value = mutableState.value.copy(
                isPlaying = false,
                error = "Couldn't start text-to-speech"
            )
        }
    }

    private fun handleSpeechError(utteranceId: String?) {
        val utteranceGeneration = utteranceId
            ?.substringBefore(':')
            ?.toIntOrNull() ?: return
        if (utteranceGeneration != generation) return
        mutableState.value = mutableState.value.copy(
            isPlaying = false,
            error = "Text-to-speech couldn't read this section"
        )
    }
}
