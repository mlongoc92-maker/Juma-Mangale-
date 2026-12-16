package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object MediaExportHelper {

    private const val GALLERY_DIR = "mtalibani_gallery"
    private const val SHARED_DIR = "shared_media"

    fun galleryDirectory(context: Context): File {
        val dir = File(context.filesDir, GALLERY_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getLocalFile(context: Context, fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val file = File(galleryDirectory(context), fileName)
        return if (file.exists()) file else null
    }

    suspend fun saveBitmapToAppFiles(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): File = withContext(Dispatchers.IO) {
        val file = File(galleryDirectory(context), fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file
    }

    suspend fun loadBitmapFromAppFiles(context: Context, fileName: String?): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = getLocalFile(context, fileName) ?: return@withContext null
            BitmapFactory.decodeFile(file.absolutePath)
        }

    suspend fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1536
    ): Bitmap? = withContext(Dispatchers.IO) {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        var sampleSize = 1
        while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@withContext null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = rotateBitmapIfRequired(decoded, orientation)
        scaleDownIfNeeded(rotated, maxDimension)
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimension && h <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun rotateBitmapIfRequired(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    suspend fun bitmapToCompressedBase64(
        bitmap: Bitmap,
        maxDimension: Int = 960,
        maxBase64Chars: Int = 650_000
    ): String = withContext(Dispatchers.Default) {
        var working = scaleDownIfNeeded(bitmap, maxDimension)
        val qualities = listOf(82, 70, 56, 42)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            working.compress(Bitmap.CompressFormat.JPEG, q, out)
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (encoded.length <= maxBase64Chars) {
                return@withContext encoded
            }
        }
        working = scaleDownIfNeeded(working, 640)
        val out = ByteArrayOutputStream()
        working.compress(Bitmap.CompressFormat.JPEG, 50, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun base64ToBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    suspend fun exportBitmapToDeviceGallery(
        context: Context,
        bitmap: Bitmap,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
                .ifBlank { "mtalibani_art" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/MtalibaniAIStudio"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore image entry")
            resolver.openOutputStream(uri)?.use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    error("Failed to write PNG bitmap")
                }
            } ?: error("Failed to open image output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun exportVideoToDeviceGallery(
        context: Context,
        videoFile: File,
        displayName: String
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40)
                .ifBlank { "mtalibani_video" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Video.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_MOVIES}/MtalibaniAIStudio"
                    )
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore video entry")
            resolver.openOutputStream(uri)?.use { out ->
                videoFile.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Failed to open video output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        }
    }

    suspend fun prepareShareableImageFile(
        context: Context,
        bitmap: Bitmap,
        namePrefix: String
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SHARED_DIR).apply { if (!exists()) mkdirs() }
        val file = File(dir, "${namePrefix}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        file
    }

    fun shareMediaFile(
        context: Context,
        file: File,
        mimeType: String,
        caption: String?,
        targetPackages: List<String> = emptyList(),
        chooserTitle: String
    ) {
        val authority = "${BuildConfig.APPLICATION_ID}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!caption.isNullOrBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val pm = context.packageManager
        for (pkg in targetPackages) {
            val targeted = Intent(baseIntent).apply { setPackage(pkg) }
            if (targeted.resolveActivity(pm) != null) {
                context.startActivity(targeted)
                return
            }
        }
        context.startActivity(Intent.createChooser(baseIntent, chooserTitle))
    }

    fun shareTextContent(
        context: Context,
        text: String,
        subject: String?,
        targetPackages: List<String> = emptyList(),
        chooserTitle: String
    ) {
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!subject.isNullOrBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, subject)
            }
        }
        val pm = context.packageManager
        for (pkg in targetPackages) {
            val targeted = Intent(baseIntent).apply { setPackage(pkg) }
            if (targeted.resolveActivity(pm) != null) {
                context.startActivity(targeted)
                return
            }
        }
        context.startActivity(Intent.createChooser(baseIntent, chooserTitle))
    }

    val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
    val TIKTOK_PACKAGES = listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")
    val YOUTUBE_PACKAGES = listOf("com.google.android.youtube")
}
