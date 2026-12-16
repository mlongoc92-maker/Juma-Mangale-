package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiStudioService
import com.example.ai.StudioAspectRatio
import com.example.data.CloudGalleryRepository
import com.example.data.CreationItem
import com.example.data.CreationKind
import com.example.data.YouTubeSeoPack
import com.example.media.CameraMotionStyle
import com.example.media.MediaExportHelper
import com.example.media.VideoAspect
import com.example.media.VideoMp4Synthesizer
import com.example.ui.i18n.AppLanguage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "StudioViewModel"

sealed interface GalleryUiState {
    data object Loading : GalleryUiState
    data class Success(val items: List<CreationItem>) : GalleryUiState
    data class Error(val message: String) : GalleryUiState
}

sealed interface VisualToolState {
    data object Idle : VisualToolState
    data object Loading : VisualToolState
    data class Success(
        val bitmap: Bitmap,
        val title: String,
        val savedDocId: String?,
        val saveWarning: String? = null
    ) : VisualToolState
    data class Error(val message: String) : VisualToolState
}

sealed interface VideoToolState {
    data object Idle : VideoToolState
    data object Loading : VideoToolState
    data class Success(
        val videoFile: File,
        val thumbnail: Bitmap,
        val title: String,
        val scriptSummary: String,
        val savedDocId: String?,
        val saveWarning: String? = null
    ) : VideoToolState
    data class Error(val message: String) : VideoToolState
}

sealed interface TextToolState {
    data object Idle : TextToolState
    data object Loading : TextToolState
    data class Streaming(val text: String) : TextToolState
    data class Success(
        val text: String,
        val title: String,
        val savedDocId: String?,
        val saveWarning: String? = null
    ) : TextToolState
    data class Error(val message: String) : TextToolState
}

sealed interface YouTubeToolState {
    data object Idle : YouTubeToolState
    data object Loading : YouTubeToolState
    data class Success(
        val pack: YouTubeSeoPack,
        val formattedText: String,
        val title: String,
        val savedDocId: String?,
        val saveWarning: String? = null
    ) : YouTubeToolState
    data class Error(val message: String) : YouTubeToolState
}

class StudioViewModel(
    private val galleryRepository: CloudGalleryRepository,
    private val geminiService: GeminiStudioService,
    private val appContext: Context,
    private val currentUserId: String
) : ViewModel() {

    val galleryState: StateFlow<GalleryUiState> = galleryRepository
        .observeCreations(currentUserId)
        .map<List<CreationItem>, GalleryUiState> { GalleryUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud gallery", rootError)
            emit(GalleryUiState.Error(rootError.localizedMessage ?: "Failed to load Cloud Gallery"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = GalleryUiState.Loading
        )

    private val _imageGenState = MutableStateFlow<VisualToolState>(VisualToolState.Idle)
    val imageGenState: StateFlow<VisualToolState> = _imageGenState.asStateFlow()

    private val _posterState = MutableStateFlow<VisualToolState>(VisualToolState.Idle)
    val posterState: StateFlow<VisualToolState> = _posterState.asStateFlow()

    private val _photoEditState = MutableStateFlow<VisualToolState>(VisualToolState.Idle)
    val photoEditState: StateFlow<VisualToolState> = _photoEditState.asStateFlow()

    private val _videoGenState = MutableStateFlow<VideoToolState>(VideoToolState.Idle)
    val videoGenState: StateFlow<VideoToolState> = _videoGenState.asStateFlow()

    private val _imageToVideoState = MutableStateFlow<VideoToolState>(VideoToolState.Idle)
    val imageToVideoState: StateFlow<VideoToolState> = _imageToVideoState.asStateFlow()

    private val _songState = MutableStateFlow<TextToolState>(TextToolState.Idle)
    val songState: StateFlow<TextToolState> = _songState.asStateFlow()

    private val _musicState = MutableStateFlow<TextToolState>(TextToolState.Idle)
    val musicState: StateFlow<TextToolState> = _musicState.asStateFlow()

    private val _youTubeState = MutableStateFlow<YouTubeToolState>(YouTubeToolState.Idle)
    val youTubeState: StateFlow<YouTubeToolState> = _youTubeState.asStateFlow()

    fun generateImage(prompt: String, stylePreset: String, aspectRatio: StudioAspectRatio) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _imageGenState.value = VisualToolState.Loading
            try {
                val bitmap = geminiService.generateImage(prompt, stylePreset, aspectRatio)
                val title = prompt.trim().take(60)
                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.IMAGE,
                    title = title,
                    prompt = prompt,
                    subtitle = stylePreset.ifBlank { "AI Image" },
                    bitmap = bitmap,
                    aspectRatio = aspectRatio.label
                )
                _imageGenState.value = VisualToolState.Success(
                    bitmap = bitmap,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _imageGenState.value = VisualToolState.Error("Generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _imageGenState.value = VisualToolState.Error(e.localizedMessage ?: "Image generation failed.")
            }
        }
    }

    fun generatePoster(
        category: String,
        headline: String,
        subtitle: String,
        visualPrompt: String,
        aspectRatio: StudioAspectRatio
    ) {
        if (headline.isBlank() && visualPrompt.isBlank()) return
        viewModelScope.launch {
            _posterState.value = VisualToolState.Loading
            try {
                val bitmap = geminiService.generatePoster(
                    category = category,
                    headline = headline,
                    subtitle = subtitle,
                    visualPrompt = visualPrompt,
                    aspectRatio = aspectRatio
                )
                val title = headline.trim().ifBlank { "$category Poster" }.take(80)
                val combinedPrompt = listOfNotNull(
                    headline.takeIf { it.isNotBlank() },
                    subtitle.takeIf { it.isNotBlank() },
                    visualPrompt.takeIf { it.isNotBlank() }
                ).joinToString(" • ")

                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.POSTER,
                    title = title,
                    prompt = combinedPrompt,
                    subtitle = category,
                    bitmap = bitmap,
                    aspectRatio = aspectRatio.label
                )
                _posterState.value = VisualToolState.Success(
                    bitmap = bitmap,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Poster generation timed out", e)
                _posterState.value = VisualToolState.Error("Poster generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Poster generation failed", e)
                _posterState.value = VisualToolState.Error(e.localizedMessage ?: "Poster generation failed.")
            }
        }
    }

    fun editPhoto(
        sourceBitmap: Bitmap,
        preset: String,
        customInstruction: String
    ) {
        viewModelScope.launch {
            _photoEditState.value = VisualToolState.Loading
            try {
                val edited = geminiService.editPhoto(sourceBitmap, preset, customInstruction)
                val title = (customInstruction.ifBlank { preset }).take(70)
                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.PHOTO_EDIT,
                    title = title,
                    prompt = customInstruction.ifBlank { preset },
                    subtitle = preset,
                    bitmap = edited,
                    aspectRatio = "Original"
                )
                _photoEditState.value = VisualToolState.Success(
                    bitmap = edited,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Photo edit timed out", e)
                _photoEditState.value = VisualToolState.Error("Photo editing timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo edit failed", e)
                _photoEditState.value = VisualToolState.Error(e.localizedMessage ?: "Photo editing failed.")
            }
        }
    }

    fun generateVideo(
        isImageToVideo: Boolean,
        prompt: String,
        sourceBitmap: Bitmap?,
        style: String,
        aspect: VideoAspect,
        motionStyle: CameraMotionStyle,
        durationSeconds: Int,
        uiLanguage: AppLanguage
    ) {
        if (!isImageToVideo && prompt.isBlank() && sourceBitmap == null) return
        if (isImageToVideo && sourceBitmap == null) return

        val targetFlow = if (isImageToVideo) _imageToVideoState else _videoGenState
        val studioAspect = when (aspect) {
            VideoAspect.PORTRAIT_9_16 -> StudioAspectRatio.PORTRAIT_9_16
            VideoAspect.LANDSCAPE_16_9 -> StudioAspectRatio.LANDSCAPE_16_9
            VideoAspect.SQUARE_1_1 -> StudioAspectRatio.SQUARE_1_1
        }

        viewModelScope.launch {
            targetFlow.value = VideoToolState.Loading
            try {
                val (plan, frames) = geminiService.generateVideoStoryboardAndFrames(
                    prompt = prompt,
                    sourceBitmap = sourceBitmap,
                    style = style,
                    aspectRatio = studioAspect,
                    uiLanguage = uiLanguage
                )
                val mp4Name = "mtalibani_vid_${System.currentTimeMillis()}.mp4"
                val captions = plan.scenes.map { it.caption }
                val videoFile = VideoMp4Synthesizer.synthesizeMp4(
                    context = appContext,
                    frames = frames,
                    captions = captions,
                    aspect = aspect,
                    motionStyle = motionStyle,
                    durationSeconds = durationSeconds,
                    outputFileName = mp4Name
                )

                val scriptSummary = buildString {
                    appendLine(plan.videoTitle)
                    appendLine(plan.motionNote)
                    appendLine()
                    plan.scenes.forEach { scene ->
                        appendLine("Scene ${scene.sceneNumber}: ${scene.caption}")
                        appendLine(scene.visualPrompt)
                        appendLine()
                    }
                }.trim()

                val coverThumb = frames.first()
                val saveRes = galleryRepository.saveCreation(
                    kind = if (isImageToVideo) CreationKind.IMAGE_TO_VIDEO else CreationKind.VIDEO,
                    title = plan.videoTitle.ifBlank { "AI Video" }.take(120),
                    prompt = prompt.ifBlank { "Image to Video ($style)" },
                    textContent = scriptSummary,
                    subtitle = "$style • ${aspect.label} • ${durationSeconds}s",
                    bitmap = coverThumb,
                    localFileName = mp4Name,
                    aspectRatio = aspect.label
                )

                targetFlow.value = VideoToolState.Success(
                    videoFile = videoFile,
                    thumbnail = coverThumb,
                    title = plan.videoTitle,
                    scriptSummary = scriptSummary,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video generation timed out", e)
                targetFlow.value = VideoToolState.Error("Video generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video generation failed", e)
                targetFlow.value = VideoToolState.Error(e.localizedMessage ?: "Video generation failed.")
            }
        }
    }

    suspend fun reRenderVideoForGalleryItem(item: CreationItem): Result<File> {
        return try {
            val thumb = MediaExportHelper.loadBitmapFromAppFiles(appContext, item.localFileName)
                ?: MediaExportHelper.base64ToBitmap(item.imageBase64)
                ?: error("No preview artwork found for this video item.")

            val aspect = when (item.aspectRatio) {
                "16:9" -> VideoAspect.LANDSCAPE_16_9
                "1:1" -> VideoAspect.SQUARE_1_1
                else -> VideoAspect.PORTRAIT_9_16
            }
            val captions = item.textContent
                ?.lines()
                ?.filter { it.startsWith("Scene ") }
                ?.map { it.substringAfter(":").trim() }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(item.title)

            val mp4Name = "mtalibani_vid_${item.id.ifBlank { System.currentTimeMillis().toString() }}.mp4"
            val file = VideoMp4Synthesizer.synthesizeMp4(
                context = appContext,
                frames = listOf(thumb),
                captions = captions,
                aspect = aspect,
                motionStyle = CameraMotionStyle.CINEMATIC_DRIFT,
                durationSeconds = 5,
                outputFileName = mp4Name
            )
            if (item.id.isNotBlank()) {
                galleryRepository.updateLocalFileName(item.id, mp4Name)
            }
            Result.success(file)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateSongLyrics(
        genre: String,
        topic: String,
        lyricsLanguage: String,
        mood: String,
        uiLanguage: AppLanguage
    ) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _songState.value = TextToolState.Loading
            try {
                var latest = ""
                geminiService.streamSongLyrics(genre, topic, lyricsLanguage, mood, uiLanguage)
                    .collect { partial ->
                        latest = partial
                        _songState.value = TextToolState.Streaming(partial)
                    }
                val title = "$genre: ${topic.trim().take(45)}"
                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.SONG,
                    title = title,
                    prompt = topic,
                    textContent = latest,
                    subtitle = "$genre • $lyricsLanguage"
                )
                _songState.value = TextToolState.Success(
                    text = latest,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Song writing timed out", e)
                _songState.value = TextToolState.Error("Song generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Song writing failed", e)
                _songState.value = TextToolState.Error(e.localizedMessage ?: "Song generation failed.")
            }
        }
    }

    fun generateMusicIdea(
        genre: String,
        mood: String,
        bpm: Int,
        idea: String,
        uiLanguage: AppLanguage
    ) {
        if (idea.isBlank()) return
        viewModelScope.launch {
            _musicState.value = TextToolState.Loading
            try {
                var latest = ""
                geminiService.streamMusicAssistant(genre, mood, bpm, idea, uiLanguage)
                    .collect { partial ->
                        latest = partial
                        _musicState.value = TextToolState.Streaming(partial)
                    }
                val title = "$genre Beat ($bpm BPM)"
                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.MUSIC,
                    title = title,
                    prompt = idea,
                    textContent = latest,
                    subtitle = "$genre • $mood • $bpm BPM"
                )
                _musicState.value = TextToolState.Success(
                    text = latest,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Music assistant timed out", e)
                _musicState.value = TextToolState.Error("Music assistant timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Music assistant failed", e)
                _musicState.value = TextToolState.Error(e.localizedMessage ?: "Music assistant failed.")
            }
        }
    }

    fun generateYouTubeSeo(
        platform: String,
        topic: String,
        postLanguage: String,
        uiLanguage: AppLanguage
    ) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _youTubeState.value = YouTubeToolState.Loading
            try {
                val pack = geminiService.generateYouTubeSeo(platform, topic, postLanguage, uiLanguage)
                val formatted = buildString {
                    appendLine("TITLES:")
                    pack.titles.forEachIndexed { i, t -> appendLine("${i + 1}. $t") }
                    appendLine()
                    appendLine("YOUTUBE DESCRIPTION:")
                    appendLine(pack.description)
                    appendLine()
                    appendLine("TIKTOK CAPTION:")
                    appendLine(pack.tiktokCaption)
                    appendLine()
                    appendLine("HASHTAGS:")
                    appendLine(pack.hashtags.joinToString(" "))
                    appendLine()
                    appendLine("KEYWORDS:")
                    appendLine(pack.keywords.joinToString(", "))
                }
                val title = pack.titles.firstOrNull()?.take(80) ?: "$platform SEO Pack"
                val saveRes = galleryRepository.saveCreation(
                    kind = CreationKind.YOUTUBE,
                    title = title,
                    prompt = topic,
                    textContent = formatted,
                    subtitle = "$platform • $postLanguage"
                )
                _youTubeState.value = YouTubeToolState.Success(
                    pack = pack,
                    formattedText = formatted,
                    title = title,
                    savedDocId = saveRes.getOrNull(),
                    saveWarning = saveRes.exceptionOrNull()?.localizedMessage
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "YouTube SEO timed out", e)
                _youTubeState.value = YouTubeToolState.Error("SEO generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "YouTube SEO failed", e)
                _youTubeState.value = YouTubeToolState.Error(e.localizedMessage ?: "SEO generation failed.")
            }
        }
    }

    fun toggleFavorite(item: CreationItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            galleryRepository.toggleFavorite(item.id, !item.favorite)
        }
    }

    fun deleteCreation(item: CreationItem) {
        if (item.id.isBlank()) return
        viewModelScope.launch {
            galleryRepository.deleteCreation(item.id, item.localFileName)
        }
    }

    companion object {
        fun provideFactory(
            appContext: Context,
            galleryRepository: CloudGalleryRepository,
            currentUserId: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                StudioViewModel(
                    galleryRepository = galleryRepository,
                    geminiService = GeminiStudioService(),
                    appContext = appContext.applicationContext,
                    currentUserId = currentUserId
                )
            }
        }
    }
}
