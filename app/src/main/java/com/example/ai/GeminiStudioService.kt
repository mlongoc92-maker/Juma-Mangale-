package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.VideoDirectorPlan
import com.example.data.VideoScenePlan
import com.example.data.YouTubeSeoPack
import com.example.media.MediaExportHelper
import com.example.ui.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiStudioService"
private const val PRIMARY_TEXT_TIMEOUT_MS = 25_000L
private const val FALLBACK_TEXT_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class StudioAspectRatio(val label: String, val sdkRatio: AspectRatio) {
    SQUARE_1_1("1:1", AspectRatio.SQUARE_1x1),
    LANDSCAPE_16_9("16:9", AspectRatio.LANDSCAPE_16x9),
    PORTRAIT_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    PORTRAIT_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    LANDSCAPE_4_3("4:3", AspectRatio.LANDSCAPE_4x3)
}

class GeminiStudioService {

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val youTubeSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "titles" to Schema.array(
                    items = Schema.string(),
                    description = "5 catchy viral titles for the video"
                ),
                "description" to Schema.string(
                    description = "Complete SEO YouTube description with hook, overview, chapter template, and call to action"
                ),
                "tiktokCaption" to Schema.string(
                    description = "Short punchy TikTok caption with emojis and CTA"
                ),
                "hashtags" to Schema.array(
                    items = Schema.string(),
                    description = "10-15 relevant hashtags starting with #"
                ),
                "keywords" to Schema.array(
                    items = Schema.string(),
                    description = "10 SEO search tags/keywords"
                )
            )
        )
    }

    private fun youTubeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = youTubeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryYouTubeModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = youTubeConfig(ThinkingLevel.LOW))
    }

    private val fallbackYouTubeModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = youTubeConfig(ThinkingLevel.MINIMAL))
    }

    private val videoPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "videoTitle" to Schema.string(description = "Short catchy title for the video"),
                "motionNote" to Schema.string(description = "Brief cinematic camera direction note"),
                "scenes" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "sceneNumber" to Schema.integer(description = "1-indexed scene number"),
                            "visualPrompt" to Schema.string(description = "Detailed visual description for generating this scene frame"),
                            "caption" to Schema.string(description = "Short 3-8 word subtitle caption for this scene")
                        )
                    ),
                    description = "3 sequential video scenes"
                )
            )
        )
    }

    private fun videoPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = videoPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryVideoPlanModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", generationConfig = videoPlanConfig(ThinkingLevel.LOW))
    }

    private val fallbackVideoPlanModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", generationConfig = videoPlanConfig(ThinkingLevel.MINIMAL))
    }

    private fun createImageModel(
        modelName: String,
        aspectRatio: StudioAspectRatio?
    ): GenerativeModel {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            if (aspectRatio != null) {
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(aspectRatio.sdkRatio)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        }
        return Firebase.ai.generativeModel(modelName = modelName, generationConfig = config)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runTextWithFallback(
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TEXT_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary text model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary text model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TEXT_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateImage(
        prompt: String,
        stylePreset: String,
        aspectRatio: StudioAspectRatio
    ): Bitmap {
        val fullPrompt = buildString {
            append(prompt.trim())
            if (stylePreset.isNotBlank()) {
                append(". Visual style: ")
                append(stylePreset)
            }
            append(". High quality, rich detail, professional lighting, crisp composition.")
        }
        val primary = createImageModel("gemini-nano-banana-2.1", aspectRatio)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = primary.generateContent(fullPrompt)
            extractImage(response.candidates.firstOrNull()?.content?.parts)
                ?: error("Model did not return an image. Please refine your prompt.")
        }
    }

    suspend fun generatePoster(
        category: String,
        headline: String,
        subtitle: String,
        visualPrompt: String,
        aspectRatio: StudioAspectRatio
    ): Bitmap {
        val fullPrompt = buildString {
            append("Design a bold, modern, professional $category poster. ")
            if (headline.isNotBlank()) {
                append("Render this main headline text clearly, sharply, and legibly with zero spelling errors: \"${headline.trim()}\". ")
            }
            if (subtitle.isNotBlank()) {
                append("Also include clean readable secondary text: \"${subtitle.trim()}\". ")
            }
            if (visualPrompt.isNotBlank()) {
                append("Visual design & imagery: ${visualPrompt.trim()}. ")
            }
            append("Strong typographic hierarchy, high contrast readable lettering, vibrant studio lighting, commercial graphic design quality.")
        }

        val proModel = createImageModel("gemini-3-pro-image", aspectRatio)
        val fastModel = createImageModel("gemini-nano-banana-2.1", aspectRatio)

        return try {
            withTimeout(IMAGE_TIMEOUT_MS) {
                val response = proModel.generateContent(fullPrompt)
                extractImage(response.candidates.firstOrNull()?.content?.parts)
                    ?: error("Poster generation returned empty image.")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Pro poster model timed out; falling back to nano-banana-2.1", e)
            withTimeout(IMAGE_TIMEOUT_MS) {
                val response = fastModel.generateContent(fullPrompt)
                extractImage(response.candidates.firstOrNull()?.content?.parts)
                    ?: error("Poster generation returned empty image.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Pro poster model transient failure; falling back to nano-banana-2.1", e)
            withTimeout(IMAGE_TIMEOUT_MS) {
                val response = fastModel.generateContent(fullPrompt)
                extractImage(response.candidates.firstOrNull()?.content?.parts)
                    ?: error("Poster generation returned empty image.")
            }
        }
    }

    suspend fun editPhoto(
        sourceBitmap: Bitmap,
        editPreset: String,
        customInstruction: String
    ): Bitmap {
        val scaledInput = MediaExportHelper.scaleDownIfNeeded(sourceBitmap, 1280)
        val instruction = buildString {
            append("Edit this photograph carefully. ")
            append("CRITICAL IDENTITY RULE: Preserve the exact face, facial features, eyes, nose, mouth, skin tone, and identity of the person without altering who they are. ")
            if (editPreset.isNotBlank()) {
                append("Requested enhancement mode: $editPreset. ")
            }
            if (customInstruction.isNotBlank()) {
                append("Additional instructions: ${customInstruction.trim()}. ")
            }
            append("Make the final photo look crisp, natural, photorealistic, and professionally retouched.")
        }
        val editModel = createImageModel("gemini-nano-banana-2.1", null)
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = editModel.generateContent(
                content {
                    image(scaledInput)
                    text(instruction)
                }
            )
            extractImage(response.candidates.firstOrNull()?.content?.parts)
                ?: error("Photo edit did not return an edited image.")
        }
    }

    fun streamSongLyrics(
        genre: String,
        topic: String,
        lyricsLanguage: String,
        mood: String,
        uiLanguage: AppLanguage
    ): Flow<String> = flow {
        val uiInstr = if (uiLanguage == AppLanguage.SWAHILI) {
            "Andika maelezo mafupi ya utangulizi kwa Kiswahili."
        } else {
            "Include a short intro note in English."
        }
        val prompt = """
            You are an award-winning East African & international hit songwriter.
            Write a complete, rhythmically catchy song with strong hooks and authentic flow.
            Genre: $genre (if Bongo Flava or Singeli, nail the authentic Tanzanian cadence and energy!).
            Topic / Story: $topic
            Lyrics Language: $lyricsLanguage
            Mood / Vibe: $mood
            $uiInstr

            Structure clearly with headings:
            - Song Title
            - Tempo & Style Note
            - [Intro]
            - [Verse 1]
            - [Chorus]
            - [Verse 2]
            - [Bridge]
            - [Chorus]
            - [Outro]
        """.trimIndent()

        val result = runTextWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (result.isBlank()) {
            error("Model returned empty lyrics.")
        }
    }

    fun streamMusicAssistant(
        genre: String,
        mood: String,
        bpm: Int,
        idea: String,
        uiLanguage: AppLanguage
    ): Flow<String> = flow {
        val langNote = if (uiLanguage == AppLanguage.SWAHILI) {
            "Jibu kwa Kiswahili fasaha (huku ukiweka sehemu ya 'AI Music Generator Prompt' kwa Kiingereza ili itumike vizuri kwenye Suno/Udio/DAW)."
        } else {
            "Respond in clear English."
        }
        val prompt = """
            You are an expert music producer & beatmaker (Bongo Flava, Singeli, Afrobeats, Amapiano, Hip Hop, Gospel).
            $langNote

            Create a complete production blueprint for:
            - Genre: $genre
            - Mood: $mood
            - Target Tempo: $bpm BPM
            - Producer Idea: $idea

            Include these structured sections:
            1. Beat Concept & Groove
            2. Drum Pattern Guide (Kick, Snare/Rim, Hi-Hats, Percussion/Log Drum)
            3. Key, Scale & Chord Progression (with bar breakdown)
            4. Lead Melody & Bassline Ideas
            5. Song Arrangement Roadmap (Intro -> Hook -> Verse -> Drop -> Outro)
            6. Ready-to-Copy AI Music Generator Prompt (concise, rich tags for Suno/Udio)
        """.trimIndent()

        val result = runTextWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(buffer.toString())
                }
            }
            buffer.toString()
        }
        if (result.isBlank()) {
            error("Model returned empty music plan.")
        }
    }

    suspend fun generateYouTubeSeo(
        platform: String,
        topic: String,
        postLanguage: String,
        uiLanguage: AppLanguage
    ): YouTubeSeoPack {
        val prompt = """
            Generate a high-converting social media SEO pack for $platform.
            Content Language: $postLanguage
            Video Topic / Details: $topic
            ${if (uiLanguage == AppLanguage.SWAHILI) "Optimize naturally for East African & global audiences." else ""}

            Return valid JSON matching the schema with:
            - 5 clickable viral titles
            - A well-formatted YouTube description (hook, summary, timestamps placeholder, subscribe CTA)
            - A punchy TikTok caption
            - 12 relevant hashtags starting with #
            - 10 SEO search keywords
        """.trimIndent()

        val jsonString = runTextWithFallback(
            primary = primaryYouTubeModel,
            fallback = fallbackYouTubeModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) error("Model returned empty SEO pack.")

        val json = JSONObject(jsonString)
        val titlesArr = json.getJSONArray("titles")
        val hashtagsArr = json.getJSONArray("hashtags")
        val keywordsArr = json.getJSONArray("keywords")

        return YouTubeSeoPack(
            titles = (0 until titlesArr.length()).map { titlesArr.getString(it) },
            description = json.getString("description"),
            tiktokCaption = json.getString("tiktokCaption"),
            hashtags = (0 until hashtagsArr.length()).map { hashtagsArr.getString(it) },
            keywords = (0 until keywordsArr.length()).map { keywordsArr.getString(it) }
        )
    }

    suspend fun generateVideoStoryboardAndFrames(
        prompt: String,
        sourceBitmap: Bitmap?,
        style: String,
        aspectRatio: StudioAspectRatio,
        uiLanguage: AppLanguage
    ): Pair<VideoDirectorPlan, List<Bitmap>> {
        val captionLang = if (uiLanguage == AppLanguage.SWAHILI) "Swahili" else "English"
        val planPrompt = """
            You are a creative video director. Plan a 3-scene short video based on:
            User Brief: ${prompt.ifBlank { "Animate this photo smoothly with cinematic life" }}
            Visual Style: $style
            Has Reference Photo: ${sourceBitmap != null}
            Caption Language: $captionLang

            Return exactly 3 sequential scenes in JSON. Each scene needs:
            - sceneNumber (1, 2, 3)
            - visualPrompt (cinematic continuity description; if reference photo exists, keep the exact same person/face/outfit/environment with natural subtle movement)
            - caption (short 3-7 word overlay subtitle in $captionLang)
        """.trimIndent()

        val jsonString = runTextWithFallback(
            primary = primaryVideoPlanModel,
            fallback = fallbackVideoPlanModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(planPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) error("Failed to generate video storyboard plan.")

        val json = JSONObject(jsonString)
        val scenesArr = json.getJSONArray("scenes")
        val scenes = (0 until scenesArr.length()).map { idx ->
            val obj = scenesArr.getJSONObject(idx)
            VideoScenePlan(
                sceneNumber = obj.optInt("sceneNumber", idx + 1),
                visualPrompt = obj.getString("visualPrompt"),
                caption = obj.getString("caption")
            )
        }
        val plan = VideoDirectorPlan(
            videoTitle = json.getString("videoTitle"),
            motionNote = json.getString("motionNote"),
            scenes = scenes
        )

        val frames = mutableListOf<Bitmap>()
        val imageModel = createImageModel("gemini-nano-banana-2.1", aspectRatio)

        if (sourceBitmap != null) {
            val scaledRef = MediaExportHelper.scaleDownIfNeeded(sourceBitmap, 1280)
            frames.add(scaledRef)
            // Generate 2 continuation motion frames grounded on the user's photo to preserve face & environment
            for (sceneIdx in 1 until minOf(3, scenes.size)) {
                val scene = scenes[sceneIdx]
                val continuationPrompt = """
                    Create the next cinematic video frame continuing directly from this photo.
                    CRITICAL: Keep the exact same person, exact facial features, exact clothing, and same surrounding environment/background.
                    Apply subtle natural camera/pose motion: ${scene.visualPrompt}. Style: $style.
                """.trimIndent()
                val generated = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(
                        content {
                            image(scaledRef)
                            text(continuationPrompt)
                        }
                    )
                    extractImage(response.candidates.firstOrNull()?.content?.parts)
                }
                if (generated != null) {
                    frames.add(generated)
                }
            }
        } else {
            for (scene in scenes.take(3)) {
                val framePrompt = "${scene.visualPrompt}. Style: $style. Cinematic lighting, consistent subject and atmosphere."
                val generated = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = imageModel.generateContent(framePrompt)
                    extractImage(response.candidates.firstOrNull()?.content?.parts)
                }
                if (generated != null) {
                    frames.add(generated)
                }
            }
        }

        if (frames.isEmpty()) {
            error("No video frames could be generated.")
        }
        return plan to frames
    }

    private fun extractImage(parts: List<com.google.firebase.ai.type.Part>?): Bitmap? {
        return parts?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
    }
}
