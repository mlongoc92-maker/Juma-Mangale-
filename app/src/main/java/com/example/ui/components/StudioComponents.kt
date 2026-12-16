package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.MediaExportHelper
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioGold
import java.io.File

enum class StudioToolId {
    IMAGE_GEN,
    POSTER_MAKER,
    PHOTO_EDIT,
    SONG_WRITER,
    VIDEO_GEN,
    MUSIC_ASSISTANT,
    YOUTUBE_SEO,
    IMAGE_TO_VIDEO
}

data class StudioToolMeta(
    val id: StudioToolId,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

fun buildStudioTools(strings: StudioStrings): List<StudioToolMeta> = listOf(
    StudioToolMeta(
        id = StudioToolId.IMAGE_GEN,
        title = strings.toolImageGen,
        subtitle = strings.toolImageGenDesc,
        icon = Icons.Filled.Image,
        accent = StudioGold
    ),
    StudioToolMeta(
        id = StudioToolId.POSTER_MAKER,
        title = strings.toolPosterMaker,
        subtitle = strings.toolPosterMakerDesc,
        icon = Icons.Filled.Brush,
        accent = StudioCoral
    ),
    StudioToolMeta(
        id = StudioToolId.PHOTO_EDIT,
        title = strings.toolPhotoEdit,
        subtitle = strings.toolPhotoEditDesc,
        icon = Icons.Filled.AutoFixHigh,
        accent = StudioCyan
    ),
    StudioToolMeta(
        id = StudioToolId.SONG_WRITER,
        title = strings.toolSongWriter,
        subtitle = strings.toolSongWriterDesc,
        icon = Icons.Filled.MusicNote,
        accent = Color(0xFF8C7AE6)
    ),
    StudioToolMeta(
        id = StudioToolId.VIDEO_GEN,
        title = strings.toolVideoGen,
        subtitle = strings.toolVideoGenDesc,
        icon = Icons.Filled.MovieCreation,
        accent = Color(0xFFFF8F40)
    ),
    StudioToolMeta(
        id = StudioToolId.MUSIC_ASSISTANT,
        title = strings.toolMusicAssistant,
        subtitle = strings.toolMusicAssistantDesc,
        icon = Icons.Filled.GraphicEq,
        accent = Color(0xFF2ED573)
    ),
    StudioToolMeta(
        id = StudioToolId.YOUTUBE_SEO,
        title = strings.toolYouTubeDesc,
        subtitle = strings.toolYouTubeDescDesc,
        icon = Icons.Filled.SmartDisplay,
        accent = Color(0xFFFF4757)
    ),
    StudioToolMeta(
        id = StudioToolId.IMAGE_TO_VIDEO,
        title = strings.toolImageToVideo,
        subtitle = strings.toolImageToVideoDesc,
        icon = Icons.Filled.VideoCameraBack,
        accent = Color(0xFF00D2D3)
    )
)

@Composable
fun ToolTopHeader(
    title: String,
    subtitle: String,
    accent: Color,
    backContentDescription: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("tool_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = backContentDescription
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(12.dp))
    }
}

@Composable
fun GeneratePrimaryButton(
    label: String,
    loadingLabel: String,
    isLoading: Boolean,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = loadingLabel, style = MaterialTheme.typography.labelLarge)
        } else {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun StudioLoadingCard(hint: String) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )
    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.surfaceContainer
        ),
        start = Offset(shift - 300f, 0f),
        end = Offset(shift, 300f)
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(shimmerBrush)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun StudioErrorCard(
    message: String,
    retryLabel: String,
    onRetry: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(retryLabel)
                }
            }
        }
    }
}

@Composable
fun CloudSavedBadge(
    savedDocId: String?,
    warning: String?,
    strings: StudioStrings
) {
    if (savedDocId != null) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
            shape = RoundedCornerShape(50),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.savedToGalleryMsg,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    } else if (!warning.isNullOrBlank()) {
        Text(
            text = warning,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun <T> StudioChipRow(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(item) },
                label = {
                    Text(
                        text = labelOf(item),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    }
}

@Composable
fun MediaShareAndDownloadBar(
    strings: StudioStrings,
    onDownload: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShareTikTok: () -> Unit,
    onShareYouTube: () -> Unit,
    onShareMore: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = onDownload,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("download_media_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.downloadBtn, fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SocialPlatformButton(
                label = strings.shareWhatsApp,
                icon = Icons.Filled.Share,
                containerColor = Color(0xFF1F6E43),
                contentColor = Color.White,
                testTag = "share_whatsapp_btn",
                onClick = onShareWhatsApp
            )
            SocialPlatformButton(
                label = strings.shareTikTok,
                icon = Icons.Filled.PlayCircle,
                containerColor = Color(0xFF1E2233),
                contentColor = Color.White,
                testTag = "share_tiktok_btn",
                onClick = onShareTikTok
            )
            SocialPlatformButton(
                label = strings.shareYouTube,
                icon = Icons.Filled.SmartDisplay,
                containerColor = Color(0xFFB71C1C),
                contentColor = Color.White,
                testTag = "share_youtube_btn",
                onClick = onShareYouTube
            )
            OutlinedButton(
                onClick = onShareMore,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("share_more_btn"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.shareMore, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun TextShareAndCopyBar(
    strings: StudioStrings,
    onCopy: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShareTikTok: () -> Unit,
    onShareYouTube: () -> Unit,
    onShareMore: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = onCopy,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("copy_text_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.copyBtn, fontWeight = FontWeight.SemiBold)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SocialPlatformButton(
                label = strings.shareWhatsApp,
                icon = Icons.Filled.Share,
                containerColor = Color(0xFF1F6E43),
                contentColor = Color.White,
                testTag = "share_text_whatsapp_btn",
                onClick = onShareWhatsApp
            )
            SocialPlatformButton(
                label = strings.shareTikTok,
                icon = Icons.Filled.PlayCircle,
                containerColor = Color(0xFF1E2233),
                contentColor = Color.White,
                testTag = "share_text_tiktok_btn",
                onClick = onShareTikTok
            )
            SocialPlatformButton(
                label = strings.shareYouTube,
                icon = Icons.Filled.SmartDisplay,
                containerColor = Color(0xFFB71C1C),
                contentColor = Color.White,
                testTag = "share_text_youtube_btn",
                onClick = onShareYouTube
            )
            OutlinedButton(
                onClick = onShareMore,
                modifier = Modifier.height(48.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.shareMore, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SocialPlatformButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        contentPadding = PaddingValues(horizontal = 14.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

suspend fun shareBitmapToTarget(
    context: Context,
    bitmap: Bitmap,
    title: String,
    targetPackages: List<String>,
    chooserTitle: String
) {
    val file = MediaExportHelper.prepareShareableImageFile(context, bitmap, "mtalibani")
    MediaExportHelper.shareMediaFile(
        context = context,
        file = file,
        mimeType = "image/png",
        caption = title,
        targetPackages = targetPackages,
        chooserTitle = chooserTitle
    )
}

fun shareVideoToTarget(
    context: Context,
    videoFile: File,
    title: String,
    targetPackages: List<String>,
    chooserTitle: String
) {
    MediaExportHelper.shareMediaFile(
        context = context,
        file = videoFile,
        mimeType = "video/mp4",
        caption = title,
        targetPackages = targetPackages,
        chooserTitle = chooserTitle
    )
}
