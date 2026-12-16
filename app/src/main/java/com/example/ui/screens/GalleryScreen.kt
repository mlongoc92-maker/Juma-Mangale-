package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.CreationItem
import com.example.data.CreationKind
import com.example.media.MediaExportHelper
import com.example.ui.GalleryUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.MediaShareAndDownloadBar
import com.example.ui.components.StudioErrorCard
import com.example.ui.components.StudioLoadingCard
import com.example.ui.components.TextShareAndCopyBar
import com.example.ui.components.copyTextToClipboard
import com.example.ui.components.shareBitmapToTarget
import com.example.ui.components.shareVideoToTarget
import com.example.ui.i18n.StudioStrings
import kotlinx.coroutines.launch
import java.io.File

enum class GalleryFilter {
    ALL,
    FAVORITES,
    IMAGES,
    POSTERS,
    PHOTO_EDIT,
    VIDEOS,
    SONGS,
    MUSIC,
    YOUTUBE
}

@Composable
fun GalleryScreen(
    galleryState: GalleryUiState,
    viewModel: StudioViewModel,
    strings: StudioStrings,
    selectedItem: CreationItem?,
    onSelectItem: (CreationItem?) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var activeFilter by remember { mutableStateOf(GalleryFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("my_gallery_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.navGallery,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudDone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Firebase Cloud",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text("Search...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gallery_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GalleryFilter.entries.forEach { filter ->
                    val label = when (filter) {
                        GalleryFilter.ALL -> strings.allFilter
                        GalleryFilter.FAVORITES -> "★"
                        GalleryFilter.IMAGES -> strings.imagesFilter
                        GalleryFilter.POSTERS -> strings.postersFilter
                        GalleryFilter.PHOTO_EDIT -> strings.editedFilter
                        GalleryFilter.VIDEOS -> strings.videosFilter
                        GalleryFilter.SONGS -> strings.songsFilter
                        GalleryFilter.MUSIC -> strings.musicFilter
                        GalleryFilter.YOUTUBE -> strings.youtubeFilter
                    }
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(label) },
                        modifier = Modifier.testTag("gallery_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        when (galleryState) {
            is GalleryUiState.Loading -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    StudioLoadingCard(hint = strings.cloudSyncActive)
                }
            }
            is GalleryUiState.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    StudioErrorCard(message = galleryState.message, retryLabel = strings.retryBtn)
                }
            }
            is GalleryUiState.Success -> {
                val filtered = remember(galleryState.items, activeFilter, searchQuery) {
                    galleryState.items.filter { item ->
                        val kind = item.parsedKind()
                        val matchesFilter = when (activeFilter) {
                            GalleryFilter.ALL -> true
                            GalleryFilter.FAVORITES -> item.favorite
                            GalleryFilter.IMAGES -> kind == CreationKind.IMAGE
                            GalleryFilter.POSTERS -> kind == CreationKind.POSTER
                            GalleryFilter.PHOTO_EDIT -> kind == CreationKind.PHOTO_EDIT
                            GalleryFilter.VIDEOS -> kind == CreationKind.VIDEO || kind == CreationKind.IMAGE_TO_VIDEO
                            GalleryFilter.SONGS -> kind == CreationKind.SONG
                            GalleryFilter.MUSIC -> kind == CreationKind.MUSIC
                            GalleryFilter.YOUTUBE -> kind == CreationKind.YOUTUBE
                        }
                        val q = searchQuery.trim().lowercase()
                        val matchesSearch = q.isBlank() ||
                            item.title.lowercase().contains(q) ||
                            item.prompt.lowercase().contains(q) ||
                            (item.subtitle?.lowercase()?.contains(q) == true)
                        matchesFilter && matchesSearch
                    }
                }

                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.emptyGalleryTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.emptyGallerySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            GalleryItemCard(
                                item = item,
                                onOpen = { onSelectItem(item) },
                                onToggleFavorite = { viewModel.toggleFavorite(item) }
                            )
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    if (selectedItem != null) {
        GalleryDetailDialog(
            item = selectedItem,
            viewModel = viewModel,
            strings = strings,
            onDismiss = { onSelectItem(null) },
            onShowMessage = onShowMessage,
            onDeleted = { onSelectItem(null) }
        )
    }
}

@Composable
private fun GalleryItemCard(
    item: CreationItem,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val thumb = remember(item.id, item.imageBase64) {
        MediaExportHelper.base64ToBitmap(item.imageBase64)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpen)
            .testTag("gallery_card_${item.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (item.parsedKind().isVideo) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xAA0B0E17)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = item.kind,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.subtitle ?: item.kind,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.textContent?.take(80) ?: item.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("gallery_fav_${item.id}")
            ) {
                Icon(
                    imageVector = if (item.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (item.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GalleryDetailDialog(
    item: CreationItem,
    viewModel: StudioViewModel,
    strings: StudioStrings,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val kind = item.parsedKind()

    var fullBitmap by remember(item.id) {
        mutableStateOf<Bitmap?>(MediaExportHelper.base64ToBitmap(item.imageBase64))
    }
    var videoFile by remember(item.id, item.localFileName) {
        mutableStateOf<File?>(
            if (kind.isVideo) MediaExportHelper.getLocalFile(context, item.localFileName) else null
        )
    }
    var isRenderingVideo by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                        Icon(
                            imageVector = if (item.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (item.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = strings.backBtn)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (kind.isVideo) {
                        val activeVideo = videoFile
                        if (activeVideo != null) {
                            Mp4VideoPlayerBox(videoFile = activeVideo)
                        } else {
                            if (fullBitmap != null) {
                                Image(
                                    bitmap = fullBitmap!!.asImageBitmap(),
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                            }
                            Button(
                                onClick = {
                                    isRenderingVideo = true
                                    scope.launch {
                                        val res = viewModel.reRenderVideoForGalleryItem(item)
                                        isRenderingVideo = false
                                        if (res.isSuccess) {
                                            videoFile = res.getOrNull()
                                        } else {
                                            onShowMessage(res.exceptionOrNull()?.localizedMessage ?: "Failed to render MP4")
                                        }
                                    }
                                },
                                enabled = !isRenderingVideo,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                if (isRenderingVideo) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                } else {
                                    Icon(Icons.Filled.MovieCreation, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(strings.reRenderVideoBtn)
                            }
                        }
                    } else if (fullBitmap != null) {
                        Image(
                            bitmap = fullBitmap!!.asImageBitmap(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }

                    if (!item.textContent.isNullOrBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Text(
                                text = item.textContent,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else if (item.prompt.isNotBlank()) {
                        Text(
                            text = item.prompt,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (kind.isVideo && videoFile != null) {
                        val vf = videoFile!!
                        MediaShareAndDownloadBar(
                            strings = strings,
                            onDownload = {
                                scope.launch {
                                    val res = MediaExportHelper.exportVideoToDeviceGallery(context, vf, item.title)
                                    onShowMessage(if (res.isSuccess) strings.downloadedMsg else "Download failed")
                                }
                            },
                            onShareWhatsApp = {
                                shareVideoToTarget(context, vf, item.title, MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn)
                            },
                            onShareTikTok = {
                                shareVideoToTarget(context, vf, item.title, MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn)
                            },
                            onShareYouTube = {
                                shareVideoToTarget(context, vf, item.title, MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn)
                            },
                            onShareMore = {
                                shareVideoToTarget(context, vf, item.title, emptyList(), strings.shareBtn)
                            }
                        )
                    } else if (fullBitmap != null) {
                        val bmp = fullBitmap!!
                        MediaShareAndDownloadBar(
                            strings = strings,
                            onDownload = {
                                scope.launch {
                                    val res = MediaExportHelper.exportBitmapToDeviceGallery(context, bmp, item.title)
                                    onShowMessage(if (res.isSuccess) strings.downloadedMsg else "Download failed")
                                }
                            },
                            onShareWhatsApp = {
                                scope.launch { shareBitmapToTarget(context, bmp, item.title, MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn) }
                            },
                            onShareTikTok = {
                                scope.launch { shareBitmapToTarget(context, bmp, item.title, MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn) }
                            },
                            onShareYouTube = {
                                scope.launch { shareBitmapToTarget(context, bmp, item.title, MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn) }
                            },
                            onShareMore = {
                                scope.launch { shareBitmapToTarget(context, bmp, item.title, emptyList(), strings.shareBtn) }
                            }
                        )
                    } else if (!item.textContent.isNullOrBlank()) {
                        TextShareAndCopyBar(
                            strings = strings,
                            onCopy = {
                                copyTextToClipboard(context, item.title, item.textContent)
                                onShowMessage(strings.copiedMsg)
                            },
                            onShareWhatsApp = {
                                MediaExportHelper.shareTextContent(context, item.textContent, item.title, MediaExportHelper.WHATSAPP_PACKAGES, strings.shareBtn)
                            },
                            onShareTikTok = {
                                MediaExportHelper.shareTextContent(context, item.textContent, item.title, MediaExportHelper.TIKTOK_PACKAGES, strings.shareBtn)
                            },
                            onShareYouTube = {
                                MediaExportHelper.shareTextContent(context, item.textContent, item.title, MediaExportHelper.YOUTUBE_PACKAGES, strings.shareBtn)
                            },
                            onShareMore = {
                                MediaExportHelper.shareTextContent(context, item.textContent, item.title, emptyList(), strings.shareBtn)
                            }
                        )
                    }

                    TextButton(
                        onClick = {
                            viewModel.deleteCreation(item)
                            onDeleted()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_gallery_item_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.deleteBtn, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
