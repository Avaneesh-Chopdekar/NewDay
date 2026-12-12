package `in`.avaneeshc.newday.ui.screens

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.app.PendingIntent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.annotation.RequiresApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt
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

private const val ESTIMATED_MILLIS_PER_WORD = 300L
private const val TITLE_PAUSE_MILLIS = 400L

internal fun speechPageDurationMs(wordCount: Int): Long =
    wordCount.coerceAtLeast(0) * ESTIMATED_MILLIS_PER_WORD

internal fun speechPagePositionMs(wordIndex: Int, wordCount: Int): Long {
    if (wordCount <= 1) return 0L
    val lastWordIndex = wordCount - 1
    return wordIndex.coerceIn(0, lastWordIndex) *
        speechPageDurationMs(wordCount) / lastWordIndex
}

internal fun wordIndexForMediaPosition(positionMs: Long, wordCount: Int): Int {
    if (wordCount <= 1) return 0
    val pageDuration = speechPageDurationMs(wordCount)
    val boundedPosition = positionMs.coerceIn(0L, pageDuration)
    return (boundedPosition.toDouble() / pageDuration * (wordCount - 1))
        .roundToInt()
}

internal fun splitSpeechText(text: String, maxChunkLength: Int = 3500): List<String> =
    buildSpeechChunks(text, maxChunkLength).map(SpeechChunk::text)

internal fun normalizeSpeechText(text: String): String {
    val normalizedLines = text
        .replace(Regex("(?<=\\p{L})-\\s+(?=\\p{Ll})"), "")
        .replace(Regex("\\r\\n?"), "\n")
        .lineSequence()
        .map { line -> line.replace(Regex("[\\t\\x0B\\f ]+"), " ").trim() }
        .filter(String::isNotEmpty)
        .toList()
    if (normalizedLines.isEmpty()) return ""

    val firstLine = normalizedLines.first()
    val hasTitle = normalizedLines.size > 1 &&
        firstLine.length <= 60 &&
        firstLine.split(Regex("\\s+")).size <= 8 &&
        firstLine.lastOrNull()?.let { it !in ".!?。！？:;" } == true
    return if (hasTitle) {
        "$firstLine\n${normalizedLines.drop(1).joinToString(" ")}"
    } else {
        normalizedLines.joinToString(" ")
    }
}

private fun buildSpeechChunks(text: String, maxChunkLength: Int): List<SpeechChunk> {
    val wordMatches = Regex("\\S+").findAll(text).toList()
    if (wordMatches.isEmpty()) return emptyList()

    val chunks = mutableListOf<SpeechChunk>()
    val firstLineEnd = text.indexOf('\n')
        .takeIf { it > wordMatches.first().range.first && wordMatches.any { word -> word.range.first > it } }
    var chunkStart = wordMatches.first().range.first
    var chunkEnd = chunkStart
    for (match in wordMatches) {
        val wordEnd = match.range.last + 1
        if (
            firstLineEnd != null &&
            chunkEnd > chunkStart &&
            chunkEnd <= firstLineEnd &&
            match.range.first > firstLineEnd
        ) {
            chunks += SpeechChunk(text.substring(chunkStart, chunkEnd), chunkStart, chunkEnd)
            chunkStart = match.range.first
        }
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

class PageSpeechController(
    context: Context,
    private val bookTitle: String,
    private val onPreviousPage: () -> Unit = {},
    private val onNextPage: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val speechHandler = Handler(Looper.getMainLooper())
    private val mutableState = MutableStateFlow(SpeechPlaybackState())
    val state: StateFlow<SpeechPlaybackState> = mutableState
    private val chunks = mutableListOf<SpeechChunk>()
    private val words = mutableListOf<SpeechWord>()
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val speechAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val mediaArtwork by lazy { loadMediaArtwork(context) }
    private val mediaSession = MediaSession(context, "NewDay speech").apply {
        setFlags(
            MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
        )
        setPlaybackToLocal(speechAudioAttributes)
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() = startPlayback()

            override fun onPause() = pausePlayback()

            override fun onSeekTo(pos: Long) {
                seekToWord(wordIndexForMediaPosition(pos, words.size))
            }

            override fun onSkipToPrevious() = onPreviousPage()

            override fun onSkipToNext() = onNextPage()
        }, Handler(Looper.getMainLooper()))
        setMetadata(buildMediaMetadata(pageNumber = 0, wordCount = 0))
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { intent ->
            setSessionActivity(
                PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
        }
    }
    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener(::onAudioFocusChange)
    private val audioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(speechAudioAttributes)
            .setOnAudioFocusChangeListener(audioFocusListener, Handler(Looper.getMainLooper()))
            .setAcceptsDelayedFocusGain(false)
            .build()
    }
    @Volatile
    private var activeUtteranceOffset = 0
    private var resumeOffset = 0
    private var engine: TextToSpeech? = null
    private var initialized = false
    private var resumeAfterFocusGain = false
    private var hasAudioFocus = false
    private var mediaServiceStarted = false
    private var mediaServiceForeground = false
    private var currentPage = 0
    private var pauseAfterTitle = false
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
                engine?.setAudioAttributes(speechAudioAttributes)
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
            updateState(mutableState.value.copy(
                isReady = initialized,
                error = if (initialized) {
                    null
                } else {
                    "Text-to-speech language data is unavailable on this device"
                }
            ))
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
                        updateState(mutableState.value.copy(
                            wordIndex = wordIndex,
                            wordStart = words[wordIndex].start,
                            wordEnd = words[wordIndex].end
                        ))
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
                        resumeOffset = words[nextWordIndex].start
                        updateState(mutableState.value.copy(
                            chunkIndex = nextIndex,
                            wordIndex = nextWordIndex,
                            wordStart = words[nextWordIndex].start,
                            wordEnd = words[nextWordIndex].end
                        ))
                        if (nextIndex == 1 && pauseAfterTitle) {
                            speechHandler.postDelayed({
                                if (
                                    utteranceGeneration == generation &&
                                    mutableState.value.isPlaying
                                ) {
                                    speakChunk(nextIndex, utteranceGeneration)
                                }
                            }, TITLE_PAUSE_MILLIS)
                        } else {
                            speakChunk(nextIndex, utteranceGeneration)
                        }
                    } else {
                        updateState(mutableState.value.copy(
                            isPlaying = false,
                            completed = true
                        ))
                        abandonAudioFocus()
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

    private fun buildMediaMetadata(pageNumber: Int, wordCount: Int): MediaMetadata =
        MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, bookTitle)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, bookTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "NewDay")
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "Page $pageNumber")
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, "Page $pageNumber")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, speechPageDurationMs(wordCount))
            .putBitmap(MediaMetadata.METADATA_KEY_ART, mediaArtwork)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, mediaArtwork)
            .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, mediaArtwork)
            .build()

    private fun loadMediaArtwork(context: Context): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(context.packageName)
        val bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun setText(text: String, pageNumber: Int? = null) {
        if (pageNumber != null) currentPage = pageNumber
        generation += 1
        engine?.stop()
        resumeAfterFocusGain = false
        abandonAudioFocus()
        chunks.clear()
        chunks += buildSpeechChunks(text, maxChunkLength = 3500)
        val firstLineEnd = text.indexOf('\n')
        pauseAfterTitle = firstLineEnd > 0 &&
            text.substring(0, firstLineEnd).isNotBlank() &&
            text.substring(firstLineEnd + 1).isNotBlank()
        words.clear()
        words += Regex("\\S+").findAll(text).map { match ->
            SpeechWord(match.range.first, match.range.last + 1)
        }
        resumeOffset = words.firstOrNull()?.start ?: 0
        mediaSession.setMetadata(buildMediaMetadata(currentPage, words.size))
        updateState(mutableState.value.copy(
            isPlaying = false,
            chunkIndex = 0,
            chunkCount = chunks.size,
            wordIndex = 0,
            wordCount = words.size,
            wordStart = words.firstOrNull()?.start ?: -1,
            wordEnd = words.firstOrNull()?.end ?: -1,
            completed = false,
            error = null
        ))
    }

    fun togglePlayback() {
        if (mutableState.value.isPlaying) pausePlayback() else startPlayback()
    }

    private fun startPlayback(requestFocus: Boolean = true) {
        val current = mutableState.value
        if (current.isPlaying) return
        if (!initialized) {
            updateState(current.copy(error = "Text-to-speech is still initializing"))
            return
        }
        if (chunks.isEmpty()) return
        if (requestFocus && !requestAudioFocus()) {
            updateState(current.copy(
                isPlaying = false,
                error = "Couldn't get audio focus to start reading"
            ))
            return
        }

        val index = if (current.completed) 0 else current.chunkIndex
        generation += 1
        resumeAfterFocusGain = false
        mediaSession.isActive = true
        updateState(current.copy(
            isPlaying = true,
            chunkIndex = index,
            wordIndex = if (current.completed) 0 else current.wordIndex,
            wordStart = if (current.completed) words.first().start else current.wordStart,
            wordEnd = if (current.completed) words.first().end else current.wordEnd,
            completed = false,
            error = null
        ))
        val offset = if (current.completed) chunks.first().start else resumeOffset
        speakChunk(index, generation, offset)
    }

    private fun pausePlayback() {
        resumeAfterFocusGain = false
        mutableState.value.wordIndex
            .takeIf { it in words.indices }
            ?.let { resumeOffset = words[it].start }
        if (!mutableState.value.isPlaying) {
            abandonAudioFocus()
            return
        }
        generation += 1
        engine?.stop()
        updateState(mutableState.value.copy(isPlaying = false))
        abandonAudioFocus()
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
        updateState(mutableState.value.copy(
            chunkIndex = targetChunk,
            wordIndex = targetWord,
            wordStart = words[targetWord].start,
            wordEnd = words[targetWord].end,
            isPlaying = wasPlaying,
            completed = false,
            error = null
        ))
        resumeOffset = targetOffset
        if (wasPlaying) {
            updateState(mutableState.value.copy(isPlaying = true))
            speakChunk(targetChunk, generation, targetOffset)
        }
    }

    fun shutdown() {
        generation += 1
        speechHandler.removeCallbacksAndMessages(null)
        engine?.stop()
        abandonAudioFocus()
        engine?.shutdown()
        engine = null
        mediaSession.isActive = false
        stopMediaService()
        mediaSession.release()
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
            updateState(mutableState.value.copy(
                isPlaying = false,
                error = "Couldn't start text-to-speech"
            ))
            abandonAudioFocus()
        }
    }

    private fun handleSpeechError(utteranceId: String?) {
        val utteranceGeneration = utteranceId
            ?.substringBefore(':')
            ?.toIntOrNull() ?: return
        if (utteranceGeneration != generation) return
        updateState(mutableState.value.copy(
            isPlaying = false,
            error = "Text-to-speech couldn't read this section"
        ))
        abandonAudioFocus()
    }

    private fun updateState(state: SpeechPlaybackState) {
        mutableState.value = state
        val position = speechPagePositionMs(state.wordIndex, state.wordCount)
        val playbackStatus = when {
            state.isPlaying -> PlaybackState.STATE_PLAYING
            state.completed -> PlaybackState.STATE_STOPPED
            else -> PlaybackState.STATE_PAUSED
        }
        mediaSession.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SKIP_TO_NEXT
                )
                .setState(
                    playbackStatus,
                    position,
                    if (state.isPlaying) 1f else 0f,
                    SystemClock.elapsedRealtime()
                )
                .build()
        )
        when {
            state.isPlaying && !mediaServiceForeground -> {
                mediaServiceStarted = true
                mediaServiceForeground = true
                SpeechMediaService.update(
                    context = appContext,
                    sessionToken = mediaSession.sessionToken,
                    title = bookTitle,
                    page = currentPage,
                    isPlaying = true,
                    isForeground = true
                )
            }
            !state.isPlaying && mediaServiceStarted -> {
                SpeechMediaService.update(
                    context = appContext,
                    sessionToken = mediaSession.sessionToken,
                    title = bookTitle,
                    page = currentPage,
                    isPlaying = false,
                    isForeground = mediaServiceForeground
                )
            }
        }
    }

    private fun stopMediaService() {
        if (!mediaServiceStarted) return
        mediaServiceStarted = false
        mediaServiceForeground = false
        SpeechMediaService.stop(appContext)
    }

    private fun requestAudioFocus(): Boolean {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager.requestAudioFocus(audioFocusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                audioFocusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(audioFocusListener)
        }
        hasAudioFocus = false
    }

    private fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeAfterFocusGain) {
                    resumeAfterFocusGain = false
                    startPlayback(requestFocus = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                resumeAfterFocusGain = mutableState.value.isPlaying
                pauseForAudioFocusLoss(abandonFocus = false)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeAfterFocusGain = false
                pauseForAudioFocusLoss(abandonFocus = true)
            }
        }
    }

    private fun pauseForAudioFocusLoss(abandonFocus: Boolean) {
        if (!mutableState.value.isPlaying) return
        mutableState.value.wordIndex
            .takeIf { it in words.indices }
            ?.let { resumeOffset = words[it].start }
        generation += 1
        engine?.stop()
        updateState(mutableState.value.copy(isPlaying = false))
        if (abandonFocus) abandonAudioFocus()
    }
}
