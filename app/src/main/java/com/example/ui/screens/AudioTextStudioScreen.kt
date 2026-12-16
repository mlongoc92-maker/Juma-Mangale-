package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.MediaExportHelper
import com.example.ui.StudioViewModel
import com.example.ui.TextToolState
import com.example.ui.YouTubeToolState
import com.example.ui.components.CloudSavedBadge
import com.example.ui.components.GeneratePrimaryButton
import com.example.ui.components.StudioChipRow
import com.example.ui.components.StudioErrorCard
import com.example.ui.components.StudioLoadingCard
import com.example.ui.components.StudioToolId
import com.example.ui.components.TextShareAndCopyBar
import com.example.ui.components.ToolTopHeader
import com.example.ui.components.copyTextToClipboard
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.StudioStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioTextStudioScreen(
    mode: StudioToolId,
    viewModel: StudioViewModel,
    strings: StudioStrings,
    language: AppLanguage,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val songState by viewModel.songState.collectAsStateWithLifecycle()
    val musicState by viewModel.musicState.collectAsStateWithLifecycle()
    val youTubeState by viewModel.youTubeState.collectAsStateWithLifecycle()

    val (title, subtitle, accent) = when (mode) {
        StudioToolId.SONG_WRITER -> Triple(strings.toolSongWriter, strings.toolSongWriterDesc, Color(0xFF8C7AE6))
        StudioToolId.MUSIC_ASSISTANT -> Triple(strings.toolMusicAssistant, strings.toolMusicAssistantDesc, Color(0xFF2ED573))
        else -> Triple(strings.toolYouTubeDesc, strings.toolYouTubeDescDesc, Color(0xFFFF4757))
    }

    // Song Writer state
    val songGenres = listOf("Bongo Flava", "Hip Hop", "Gospel", "Singeli", "Mapenzi / Love")
    var selectedSongGenre by remember { mutableStateOf(songGenres.first()) }
    val songLanguages = listOf("Kiswahili", "English", "Swahili & English Mix")
    var selectedSongLang by remember { mutableStateOf(songLanguages.first()) }
    val moods = listOf("Energetic", "Emotional", "Romantic", "Worship", "Street / Hard")
    var selectedMood by remember { mutableStateOf(moods.first()) }

    // Music Assistant state
    val beatGenres = listOf("Bongo Flava", "Singeli", "Amapiano", "Afrobeats", "Hip Hop", "Gospel")
    var selectedBeatGenre by remember { mutableStateOf(beatGenres.first()) }
    var bpmSlider by remember { mutableFloatStateOf(102f) }

    // YouTube SEO state
    val platforms = listOf("YouTube + TikTok", "YouTube Long", "YouTube Shorts", "TikTok")
    var selectedPlatform by remember { mutableStateOf(platforms.first()) }

    var inputPrompt by remember(mode) { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("audio_text_studio_${mode.name.lowercase()}")
    ) {
        ToolTopHeader(
            title = title,
            subtitle = subtitle,
            accent = accent,
            backContentDescription = strings.backBtn,
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (mode) {
                StudioToolId.SONG_WRITER -> {
                    Text(strings.songGenreLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = songGenres,
                        selected = selectedSongGenre,
                        labelOf = { it },
                        onSelect = { selectedSongGenre = it }
                    )
                    Text(strings.songLanguageLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = songLanguages,
                        selected = selectedSongLang,
                        labelOf = { it },
                        onSelect = { selectedSongLang = it }
                    )
                    Text(strings.musicMoodLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = moods,
                        selected = selectedMood,
                        labelOf = { it },
                        onSelect = { selectedMood = it }
                    )
                }

                StudioToolId.MUSIC_ASSISTANT -> {
                    Text(strings.musicGenreLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = beatGenres,
                        selected = selectedBeatGenre,
                        labelOf = { it },
                        onSelect = {
                            selectedBeatGenre = it
                            bpmSlider = when (it) {
                                "Singeli" -> 180f
                                "Amapiano" -> 112f
                                "Bongo Flava" -> 98f
                                "Hip Hop" -> 92f
                                else -> 108f
                            }
                        }
                    )
                    Text(strings.musicMoodLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = moods,
                        selected = selectedMood,
                        labelOf = { it },
                        onSelect = { selectedMood = it }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.musicBpmLabel, style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${bpmSlider.roundToInt()} BPM",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = bpmSlider,
                        onValueChange = { bpmSlider = it },
                        valueRange = 70f..200f
                    )
                }

                else -> {
                    Text(strings.youtubePlatformLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = platforms,
                        selected = selectedPlatform,
                        labelOf = { it },
                        onSelect = { selectedPlatform = it }
                    )
                    Text(strings.songLanguageLabel, style = MaterialTheme.typography.labelLarge)
                    StudioChipRow(
                        items = songLanguages,
                        selected = selectedSongLang,
                        labelOf = { it },
                        onSelect = { selectedSongLang = it }
                    )
                }
            }

            val fieldLabel = when (mode) {
                StudioToolId.SONG_WRITER -> strings.songTopicLabel
                StudioToolId.YOUTUBE_SEO -> strings.youtubeTopicLabel
                else -> strings.promptLabel
            }

            OutlinedTextField(
                value = inputPrompt,
                onValueChange = { inputPrompt = it },
                label = { Text(fieldLabel) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("text_studio_input")
            )

            val isLoading = when (mode) {
                StudioToolId.SONG_WRITER -> songState is TextToolState.Loading
                StudioToolId.MUSIC_ASSISTANT -> musicState is TextToolState.Loading
                else -> youTubeState is YouTubeToolState.Loading
            }

            GeneratePrimaryButton(
                label = strings.generateBtn,
                loadingLabel = strings.generatingBtn,
                isLoading = isLoading,
                enabled = inputPrompt.isNotBlank(),
                testTag = "text_generate_button",
                onClick = {
                    when (mode) {
                        StudioToolId.SONG_WRITER -> viewModel.generateSongLyrics(
                            genre = selectedSongGenre,
                            topic = inputPrompt,
                            lyricsLanguage = selectedSongLang,
                            mood = selectedMood,
                            uiLanguage = language
                        )
                        StudioToolId.MUSIC_ASSISTANT -> viewModel.generateMusicIdea(
                            genre = selectedBeatGenre,
                            mood = selectedMood,
                            bpm = bpmSlider.roundToInt(),
                            idea = inputPrompt,
                            uiLanguage = language
                        )
                        else -> viewModel.generateYouTubeSeo(
                            platform = selectedPlatform,
                            topic = inputPrompt,
                            postLanguage = selectedSongLang,
                            uiLanguage = language
                        )
                    }
                }
            )

            if (mode == StudioToolId.YOUTUBE_SEO) {
                when (val state = youTubeState) {
                    is YouTubeToolState.Idle -> Unit
                    is YouTubeToolState.Loading -> StudioLoadingCard(hint = strings.loadingTextHint)
                    is YouTubeToolState.Error -> StudioErrorCard(state.message, strings.retryBtn)
                    is YouTubeToolState.Success -> {
                        CloudSavedBadge(state.savedDocId, state.saveWarning, strings)

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Viral Titles (Tap to Copy)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                state.pack.titles.forEach { t ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                copyTextToClipboard(context, "Title", t)
                                                onShowMessage(strings.copiedMsg)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = t,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.ContentCopy,
                                                contentDescription = strings.copyBtn,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "YouTube Description",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = state.pack.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                Text(
                                    text = "TikTok Caption",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = state.pack.tiktokCaption,
                                    style = MaterialTheme.typography.bodyMedium
                                )

                                Text(
                                    text = "Hashtags",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.pack.hashtags.forEach { tag ->
                                        AssistChip(
                                            onClick = {
                                                copyTextToClipboard(context, "Hashtag", tag)
                                                onShowMessage(strings.copiedMsg)
                                            },
                                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                TextShareAndCopyBar(
                                    strings = strings,
                                    onCopy = {
                                        copyTextToClipboard(context, state.title, state.formattedText)
                                        onShowMessage(strings.copiedMsg)
                                    },
                                    onShareWhatsApp = {
                                        MediaExportHelper.shareTextContent(
                                            context, state.formattedText, state.title,
                                            MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareTikTok = {
                                        MediaExportHelper.shareTextContent(
                                            context, state.formattedText, state.title,
                                            MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareYouTube = {
                                        MediaExportHelper.shareTextContent(
                                            context, state.formattedText, state.title,
                                            MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareMore = {
                                        MediaExportHelper.shareTextContent(
                                            context, state.formattedText, state.title,
                                            emptyList(), strings.shareBtn
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                val activeState = if (mode == StudioToolId.SONG_WRITER) songState else musicState
                when (activeState) {
                    is TextToolState.Idle -> Unit
                    is TextToolState.Loading -> StudioLoadingCard(hint = strings.loadingTextHint)
                    is TextToolState.Streaming -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = activeState.text,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is TextToolState.Error -> StudioErrorCard(activeState.message, strings.retryBtn)
                    is TextToolState.Success -> {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CloudSavedBadge(activeState.savedDocId, activeState.saveWarning, strings)
                                Text(
                                    text = activeState.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = activeState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("generated_text_output")
                                )
                                TextShareAndCopyBar(
                                    strings = strings,
                                    onCopy = {
                                        copyTextToClipboard(context, activeState.title, activeState.text)
                                        onShowMessage(strings.copiedMsg)
                                    },
                                    onShareWhatsApp = {
                                        MediaExportHelper.shareTextContent(
                                            context, activeState.text, activeState.title,
                                            MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareTikTok = {
                                        MediaExportHelper.shareTextContent(
                                            context, activeState.text, activeState.title,
                                            MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareYouTube = {
                                        MediaExportHelper.shareTextContent(
                                            context, activeState.text, activeState.title,
                                            MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn
                                        )
                                    },
                                    onShareMore = {
                                        MediaExportHelper.shareTextContent(
                                            context, activeState.text, activeState.title,
                                            emptyList(), strings.shareBtn
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
