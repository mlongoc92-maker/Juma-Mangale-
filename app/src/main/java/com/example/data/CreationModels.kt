package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class CreationKind {
    IMAGE,
    POSTER,
    PHOTO_EDIT,
    VIDEO,
    IMAGE_TO_VIDEO,
    SONG,
    MUSIC,
    YOUTUBE;

    val isVisual: Boolean
        get() = this == IMAGE || this == POSTER || this == PHOTO_EDIT || this == VIDEO || this == IMAGE_TO_VIDEO

    val isVideo: Boolean
        get() = this == VIDEO || this == IMAGE_TO_VIDEO

    companion object {
        fun fromRaw(raw: String?): CreationKind =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

@Keep
@IgnoreExtraProperties
data class CreationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val kind: String = CreationKind.IMAGE.name,
    val title: String = "",
    val prompt: String = "",
    val textContent: String? = null,
    val subtitle: String? = null,
    val imageBase64: String? = null,
    val localFileName: String? = null,
    val aspectRatio: String? = null,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedKind(): CreationKind = CreationKind.fromRaw(kind)
}

data class YouTubeSeoPack(
    val titles: List<String>,
    val description: String,
    val tiktokCaption: String,
    val hashtags: List<String>,
    val keywords: List<String>
)

data class VideoScenePlan(
    val sceneNumber: Int,
    val visualPrompt: String,
    val caption: String
)

data class VideoDirectorPlan(
    val videoTitle: String,
    val motionNote: String,
    val scenes: List<VideoScenePlan>
)
