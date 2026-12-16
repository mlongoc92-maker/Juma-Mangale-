package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.CameraMotionStyle
import com.example.media.MediaExportHelper
import com.example.media.VideoAspect
import com.example.ui.StudioViewModel
import com.example.ui.VideoToolState
import com.example.ui.components.CloudSavedBadge
import com.example.ui.components.GeneratePrimaryButton
import com.example.ui.components.MediaShareAndDownloadBar
import com.example.ui.components.StudioChipRow
import com.example.ui.components.StudioErrorCard
import com.example.ui.components.StudioLoadingCard
import com.example.ui.components.ToolTopHeader
import com.example.ui.components.shareVideoToTarget
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.StudioStrings
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun VideoStudioScreen(
    isImageToVideo: Boolean,
    viewModel: StudioViewModel,
    strings: StudioStrings,
    language: AppLanguage,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val uiState by if (isImageToVideo) {
        viewModel.imageToVideoState.collectAsStateWithLifecycle()
    } else {
        viewModel.videoGenState.collectAsStateWithLifecycle()
    }

    val title = if (isImageToVideo) strings.toolImageToVideo else strings.toolVideoGen
    val subtitle = if (isImageToVideo) strings.toolImageToVideoDesc else strings.toolVideoGenDesc
    val accent = if (isImageToVideo) Color(0xFF00D2D3) else Color(0xFFFF8F40)

    var promptText by remember(isImageToVideo) { mutableStateOf("") }
    var uploadedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val durations = listOf(4, 6, 9)
    var selectedDuration by remember { mutableIntStateOf(6) }

    val styles = listOf("Cinematic", "Music Video", "Afro-Neon", "Documentary")
    var selectedStyle by remember { mutableStateOf(styles.first()) }

    var selectedAspect by remember { mutableStateOf(VideoAspect.PORTRAIT_9_16) }
    var selectedMotion by remember { mutableStateOf(CameraMotionStyle.CINEMATIC_DRIFT) }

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
            .testTag(if (isImageToVideo) "image_to_video_screen" else "video_generator_screen")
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
            if (isImageToVideo) {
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
                                .heightIn(max = 200.dp)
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
                            .testTag("video_upload_photo_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (uploadedBitmap == null) strings.uploadPhotoBtn else strings.changePhotoBtn)
                    }
                }
            }

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                label = { Text(strings.promptLabel) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_prompt_input")
            )

            Text(strings.videoStyleLabel, style = MaterialTheme.typography.labelLarge)
            StudioChipRow(
                items = styles,
                selected = selectedStyle,
                labelOf = { it },
                onSelect = { selectedStyle = it }
            )

            Text(strings.videoDurationLabel, style = MaterialTheme.typography.labelLarge)
            StudioChipRow(
                items = durations,
                selected = selectedDuration,
                labelOf = { "${it}s" },
                onSelect = { selectedDuration = it }
            )

            Text(strings.videoMotionLabel, style = MaterialTheme.typography.labelLarge)
            StudioChipRow(
                items = CameraMotionStyle.entries,
                selected = selectedMotion,
                labelOf = {
                    when (it) {
                        CameraMotionStyle.ZOOM_IN -> "Zoom In"
                        CameraMotionStyle.PAN_ACROSS -> "Pan"
                        CameraMotionStyle.CINEMATIC_DRIFT -> "Cinematic Drift"
                    }
                },
                onSelect = { selectedMotion = it }
            )

            StudioChipRow(
                items = VideoAspect.entries,
                selected = selectedAspect,
                labelOf = { it.label },
                onSelect = { selectedAspect = it }
            )

            val canGenerate = if (isImageToVideo) {
                uploadedBitmap != null
            } else {
                promptText.isNotBlank() || uploadedBitmap != null
            }

            GeneratePrimaryButton(
                label = strings.generateBtn,
                loadingLabel = strings.generatingBtn,
                isLoading = uiState is VideoToolState.Loading,
                enabled = canGenerate,
                testTag = "video_generate_button",
                onClick = {
                    viewModel.generateVideo(
                        isImageToVideo = isImageToVideo,
                        prompt = promptText,
                        sourceBitmap = uploadedBitmap,
                        style = selectedStyle,
                        aspect = selectedAspect,
                        motionStyle = selectedMotion,
                        durationSeconds = selectedDuration,
                        uiLanguage = language
                    )
                }
            )

            when (val state = uiState) {
                is VideoToolState.Idle -> Unit
                is VideoToolState.Loading -> {
                    StudioLoadingCard(hint = strings.loadingVideoHint)
                }
                is VideoToolState.Error -> {
                    StudioErrorCard(
                        message = state.message,
                        retryLabel = strings.retryBtn
                    )
                }
                is VideoToolState.Success -> {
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
                            Text(
                                text = state.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Mp4VideoPlayerBox(videoFile = state.videoFile)

                            Text(
                                text = state.scriptSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            MediaShareAndDownloadBar(
                                strings = strings,
                                onDownload = {
                                    scope.launch {
                                        val res = MediaExportHelper.exportVideoToDeviceGallery(
                                            context = context,
                                            videoFile = state.videoFile,
                                            displayName = state.title
                                        )
                                        onShowMessage(
                                            if (res.isSuccess) strings.downloadedMsg
                                            else res.exceptionOrNull()?.localizedMessage ?: "Download failed"
                                        )
                                    }
                                },
                                onShareWhatsApp = {
                                    shareVideoToTarget(
                                        context, state.videoFile, state.title,
                                        MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn
                                    )
                                },
                                onShareTikTok = {
                                    shareVideoToTarget(
                                        context, state.videoFile, state.title,
                                        MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn
                                    )
                                },
                                onShareYouTube = {
                                    shareVideoToTarget(
                                        context, state.videoFile, state.title,
                                        MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn
                                    )
                                },
                                onShareMore = {
                                    shareVideoToTarget(
                                        context, state.videoFile, state.title,
                                        emptyList(), strings.shareBtn
                                    )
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

@Composable
fun Mp4VideoPlayerBox(videoFile: File) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                val controller = MediaController(ctx)
                controller.setAnchorView(this)
                setMediaController(controller)
                setVideoURI(Uri.fromFile(videoFile))
                setOnPreparedListener { mp ->
                    mp.isLooping = true
                    start()
                }
            }
        },
        update = { view ->
            val targetUri = Uri.fromFile(videoFile)
            if (view.tag != targetUri.toString()) {
                view.tag = targetUri.toString()
                view.setVideoURI(targetUri)
                view.start()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
            .clip(RoundedCornerShape(16.dp))
            .testTag("mp4_video_player")
    )
}
