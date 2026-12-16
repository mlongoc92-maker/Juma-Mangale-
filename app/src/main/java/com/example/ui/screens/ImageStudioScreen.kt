package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.StudioAspectRatio
import com.example.media.MediaExportHelper
import com.example.ui.StudioViewModel
import com.example.ui.VisualToolState
import com.example.ui.components.CloudSavedBadge
import com.example.ui.components.GeneratePrimaryButton
import com.example.ui.components.MediaShareAndDownloadBar
import com.example.ui.components.StudioChipRow
import com.example.ui.components.StudioErrorCard
import com.example.ui.components.StudioLoadingCard
import com.example.ui.components.StudioToolId
import com.example.ui.components.ToolTopHeader
import com.example.ui.components.shareBitmapToTarget
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioGold
import kotlinx.coroutines.launch

@Composable
fun ImageStudioScreen(
    mode: StudioToolId,
    viewModel: StudioViewModel,
    strings: StudioStrings,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val uiState by when (mode) {
        StudioToolId.POSTER_MAKER -> viewModel.posterState.collectAsStateWithLifecycle()
        StudioToolId.PHOTO_EDIT -> viewModel.photoEditState.collectAsStateWithLifecycle()
        else -> viewModel.imageGenState.collectAsStateWithLifecycle()
    }

    val (title, subtitle, accent) = when (mode) {
        StudioToolId.POSTER_MAKER -> Triple(strings.toolPosterMaker, strings.toolPosterMakerDesc, StudioCoral)
        StudioToolId.PHOTO_EDIT -> Triple(strings.toolPhotoEdit, strings.toolPhotoEditDesc, StudioCyan)
        else -> Triple(strings.toolImageGen, strings.toolImageGenDesc, StudioGold)
    }

    var promptText by remember(mode) { mutableStateOf("") }
    var selectedAspect by remember(mode) {
        mutableStateOf(
            if (mode == StudioToolId.POSTER_MAKER) StudioAspectRatio.PORTRAIT_3_4 else StudioAspectRatio.SQUARE_1_1
        )
    }

    // Image Generator style presets
    val imageStyles = listOf("Photorealistic", "Afro-Luxury 3D", "Neon Studio", "Cinematic", "Digital Art", "Minimalist")
    var selectedImageStyle by remember { mutableStateOf(imageStyles.first()) }

    // Poster Maker fields
    val posterCategories = listOf("Music Cover", "YouTube Thumbnail", "TikTok Promo", "Comedy Show", "Business Ad")
    var selectedPosterCategory by remember { mutableStateOf(posterCategories.first()) }
    var posterHeadline by remember { mutableStateOf("") }
    var posterSubtitle by remember { mutableStateOf("") }

    // Photo Edit fields
    val editPresets = listOf(
        "Enhance Lighting & Studio Glow",
        "Change Background to Luxury Studio",
        "Change Outfit to Modern Smart Casual",
        "Clean Up & Remove Distractions"
    )
    var selectedEditPreset by remember { mutableStateOf(editPresets.first()) }
    var uploadedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = MediaExportHelper.decodeSampledBitmapFromUri(context, uri)
                if (bmp != null) {
                    uploadedBitmap = bmp
                } else {
                    onShowMessage("Could not load selected photo.")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("image_studio_${mode.name.lowercase()}")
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
            if (mode == StudioToolId.PHOTO_EDIT) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.photoEditKeepFaceNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (uploadedBitmap != null) {
                            Image(
                                bitmap = uploadedBitmap!!.asImageBitmap(),
                                contentDescription = strings.uploadPhotoBtn,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("photo_edit_upload_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (uploadedBitmap == null) strings.uploadPhotoBtn else strings.changePhotoBtn)
                        }
                    }
                }

                Text(
                    text = strings.photoEditPresetLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                StudioChipRow(
                    items = editPresets,
                    selected = selectedEditPreset,
                    labelOf = { it },
                    onSelect = { selectedEditPreset = it }
                )
            }

            if (mode == StudioToolId.POSTER_MAKER) {
                Text(
                    text = strings.posterCategoryLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                StudioChipRow(
                    items = posterCategories,
                    selected = selectedPosterCategory,
                    labelOf = { it },
                    onSelect = { cat ->
                        selectedPosterCategory = cat
                        selectedAspect = when (cat) {
                            "YouTube Thumbnail" -> StudioAspectRatio.LANDSCAPE_16_9
                            "TikTok Promo" -> StudioAspectRatio.PORTRAIT_9_16
                            "Music Cover" -> StudioAspectRatio.SQUARE_1_1
                            else -> StudioAspectRatio.PORTRAIT_3_4
                        }
                    }
                )
                OutlinedTextField(
                    value = posterHeadline,
                    onValueChange = { posterHeadline = it },
                    label = { Text(strings.posterTitleLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poster_headline_input")
                )
                OutlinedTextField(
                    value = posterSubtitle,
                    onValueChange = { posterSubtitle = it },
                    label = { Text(strings.posterSubtitleLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poster_subtitle_input")
                )
            }

            if (mode == StudioToolId.IMAGE_GEN) {
                StudioChipRow(
                    items = imageStyles,
                    selected = selectedImageStyle,
                    labelOf = { it },
                    onSelect = { selectedImageStyle = it }
                )
            }

            if (mode != StudioToolId.PHOTO_EDIT) {
                StudioChipRow(
                    items = StudioAspectRatio.entries,
                    selected = selectedAspect,
                    labelOf = { it.label },
                    onSelect = { selectedAspect = it }
                )
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text(strings.promptLabel) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("visual_prompt_input")
            )

            val canGenerate = when (mode) {
                StudioToolId.PHOTO_EDIT -> uploadedBitmap != null
                StudioToolId.POSTER_MAKER -> posterHeadline.isNotBlank() || promptText.isNotBlank()
                else -> promptText.isNotBlank()
            }

            GeneratePrimaryButton(
                label = strings.generateBtn,
                loadingLabel = strings.generatingBtn,
                isLoading = uiState is VisualToolState.Loading,
                enabled = canGenerate,
                testTag = "visual_generate_button",
                onClick = {
                    when (mode) {
                        StudioToolId.IMAGE_GEN -> viewModel.generateImage(
                            prompt = promptText,
                            stylePreset = selectedImageStyle,
                            aspectRatio = selectedAspect
                        )
                        StudioToolId.POSTER_MAKER -> viewModel.generatePoster(
                            category = selectedPosterCategory,
                            headline = posterHeadline,
                            subtitle = posterSubtitle,
                            visualPrompt = promptText,
                            aspectRatio = selectedAspect
                        )
                        StudioToolId.PHOTO_EDIT -> uploadedBitmap?.let { bmp ->
                            viewModel.editPhoto(bmp, selectedEditPreset, promptText)
                        }
                        else -> Unit
                    }
                }
            )

            when (val state = uiState) {
                is VisualToolState.Idle -> Unit
                is VisualToolState.Loading -> {
                    StudioLoadingCard(hint = strings.loadingImageHint)
                }
                is VisualToolState.Error -> {
                    StudioErrorCard(
                        message = state.message,
                        retryLabel = strings.retryBtn,
                        onRetry = {
                            if (canGenerate) {
                                when (mode) {
                                    StudioToolId.IMAGE_GEN -> viewModel.generateImage(promptText, selectedImageStyle, selectedAspect)
                                    StudioToolId.POSTER_MAKER -> viewModel.generatePoster(selectedPosterCategory, posterHeadline, posterSubtitle, promptText, selectedAspect)
                                    StudioToolId.PHOTO_EDIT -> uploadedBitmap?.let { viewModel.editPhoto(it, selectedEditPreset, promptText) }
                                    else -> Unit
                                }
                            }
                        }
                    )
                }
                is VisualToolState.Success -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CloudSavedBadge(
                                savedDocId = state.savedDocId,
                                warning = state.saveWarning,
                                strings = strings
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = state.bitmap.asImageBitmap(),
                                    contentDescription = state.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 420.dp)
                                        .testTag("generated_visual_preview")
                                )
                            }

                            MediaShareAndDownloadBar(
                                strings = strings,
                                onDownload = {
                                    scope.launch {
                                        val res = MediaExportHelper.exportBitmapToDeviceGallery(
                                            context = context,
                                            bitmap = state.bitmap,
                                            displayName = state.title
                                        )
                                        onShowMessage(
                                            if (res.isSuccess) strings.downloadedMsg
                                            else res.exceptionOrNull()?.localizedMessage ?: "Download failed"
                                        )
                                    }
                                },
                                onShareWhatsApp = {
                                    scope.launch {
                                        shareBitmapToTarget(
                                            context, state.bitmap, state.title,
                                            MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn
                                        )
                                    }
                                },
                                onShareTikTok = {
                                    scope.launch {
                                        shareBitmapToTarget(
                                            context, state.bitmap, state.title,
                                            MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn
                                        )
                                    }
                                },
                                onShareYouTube = {
                                    scope.launch {
                                        shareBitmapToTarget(
                                            context, state.bitmap, state.title,
                                            MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn
                                        )
                                    }
                                },
                                onShareMore = {
                                    scope.launch {
                                        shareBitmapToTarget(
                                            context, state.bitmap, state.title,
                                            emptyList(), strings.shareBtn
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
