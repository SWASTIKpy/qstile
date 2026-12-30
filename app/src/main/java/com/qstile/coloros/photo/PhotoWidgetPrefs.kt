package com.qstile.coloros.photo

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.random.Random

data class PhotoImportResult(
    val addedPaths: List<String>,
    val firstError: String?
)

enum class PhotoShape(val key: String) {
    SQUIRCLE("squircle"),
    CIRCLE("circle");

    companion object {
        fun fromKey(value: String?): PhotoShape =
            entries.firstOrNull { it.key == value } ?: SQUIRCLE
    }
}

enum class ShuffleMode(val key: String) {
    OFF("off"),
    ON_UNLOCK("unlock"),
    HOURLY("hourly");

    fun next(): ShuffleMode = when (this) {
        OFF -> ON_UNLOCK
        ON_UNLOCK -> HOURLY
        HOURLY -> OFF
    }

    companion object {
        fun fromKey(value: String?): ShuffleMode =
            entries.firstOrNull { it.key == value } ?: ON_UNLOCK
    }
}

data class PhotoWidgetConfig(
    val appWidgetId: Int,
    val photoPaths: List<String>,
    val currentIndex: Int,
    val shuffleMode: ShuffleMode,
    val grayscale: Boolean,
    val frameEnabled: Boolean,
    val lastShuffleMs: Long
) {
    val activePhotoPath: String?
        get() = if (photoPaths.isEmpty()) null else photoPaths[currentIndex.coerceIn(0, photoPaths.lastIndex)]
}

/**
 * Per-widget local photo persistence using app-private filesDir/widget_photos/<storageKey>/.
 * Supports a "draft" storage key when opened before pinning, migrating seamlessly on pin.
 * Zero storage permissions, zero network, zero background alarms.
 */
object PhotoWidgetPrefs {
    private const val PREFS_NAME = "photo_widget_prefs"
    private const val PHOTOS_ROOT_DIR = "widget_photos"
    const val DRAFT_KEY = "draft"
    private const val MAX_PHOTO_DIM_PX = 720
    private const val PATH_SEP = "\n"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun keyPhotos(key: String) = "photos_$key"
    private fun legacyKeyPaths(key: String) = "paths_$key"
    private fun keyIndex(key: String) = "index_$key"
    private fun keyShuffle(key: String) = "shuffle_$key"
    private fun keyGrayscale(key: String) = "gray_$key"
    private fun keyFrame(key: String) = "frame_$key"
    private fun keyLastShuffle(key: String) = "last_shuffle_$key"

    fun storageKeyFor(appWidgetId: Int): String =
        if (appWidgetId != 0) appWidgetId.toString() else DRAFT_KEY

    fun widgetDir(context: Context, storageKey: String): File =
        File(File(context.applicationContext.filesDir, PHOTOS_ROOT_DIR), storageKey)

    fun getConfig(context: Context, appWidgetId: Int): PhotoWidgetConfig =
        getConfigByKey(context, storageKeyFor(appWidgetId), appWidgetId)

    fun getConfigByKey(
        context: Context,
        storageKey: String,
        appWidgetId: Int = storageKey.toIntOrNull() ?: 0
    ): PhotoWidgetConfig {
        val sp = prefs(context)
        val rawPhotos = sp.getString(keyPhotos(storageKey), null)
            ?: sp.getString(legacyKeyPaths(storageKey), "").orEmpty()
        val validPaths = rawPhotos
            .split(PATH_SEP)
            .filter { path ->
                if (path.isBlank()) return@filter false
                val file = File(path)
                file.exists() && file.length() > 0L
            }

        val rawIndex = sp.getInt(keyIndex(storageKey), 0)
        val safeIndex = if (validPaths.isEmpty()) 0 else rawIndex.coerceIn(0, validPaths.lastIndex)

        return PhotoWidgetConfig(
            appWidgetId = appWidgetId,
            photoPaths = validPaths,
            currentIndex = safeIndex,
            shuffleMode = ShuffleMode.fromKey(
                sp.getString(keyShuffle(storageKey), ShuffleMode.ON_UNLOCK.key)
            ),
            grayscale = sp.getBoolean(keyGrayscale(storageKey), false),
            frameEnabled = sp.getBoolean(keyFrame(storageKey), true),
            lastShuffleMs = sp.getLong(keyLastShuffle(storageKey), 0L)
        )
    }

    fun saveDisplayOptions(
        context: Context,
        storageKey: String,
        shuffleMode: ShuffleMode,
        grayscale: Boolean,
        frameEnabled: Boolean
    ) {
        prefs(context).edit()
            .putString(keyShuffle(storageKey), shuffleMode.key)
            .putBoolean(keyGrayscale(storageKey), grayscale)
            .putBoolean(keyFrame(storageKey), frameEnabled)
            .apply()
    }

    /**
     * Imports user-picked URIs immediately via ImageDecoder (API 28+ native HEIC / Ultra HDR /
     * WebP / PNG + auto EXIF rotation) into local SDR JPEG files (<= 720px, quality 90).
     * Must be called on Dispatchers.IO via Activity lifecycleScope.
     */
    fun importPhotos(context: Context, storageKey: String, uris: List<Uri>): PhotoImportResult {
        val appContext = context.applicationContext
        val dir = widgetDir(appContext, storageKey).apply { mkdirs() }
        val sp = prefs(appContext)
        val current = getConfigByKey(appContext, storageKey).photoPaths.toMutableList()
        val added = mutableListOf<String>()
        var firstError: String? = null
        val timestamp = System.currentTimeMillis()

        uris.forEachIndexed { idx, uri ->
            val outcome = runCatching {
                decodeToLocalJpeg(appContext, dir, uri, timestamp, idx)
            }
            outcome.onSuccess { savedPath ->
                current.add(savedPath)
                added.add(savedPath)
            }.onFailure { err ->
                if (firstError == null) {
                    firstError = "${err.javaClass.simpleName}: ${err.message ?: "decode failed"}"
                }
            }
        }

        if (added.isNotEmpty()) {
            sp.edit()
                .putString(keyPhotos(storageKey), current.joinToString(PATH_SEP))
                .apply()
        }
        return PhotoImportResult(addedPaths = added, firstError = firstError)
    }

    fun removePhoto(context: Context, storageKey: String, path: String) {
        val sp = prefs(context)
        val config = getConfigByKey(context, storageKey)
        val updated = config.photoPaths.filter { it != path }
        runCatching { File(path).delete() }

        val newIndex = if (updated.isEmpty()) 0 else config.currentIndex.coerceIn(0, updated.lastIndex)
        sp.edit()
            .putString(keyPhotos(storageKey), updated.joinToString(PATH_SEP))
            .putInt(keyIndex(storageKey), newIndex)
            .apply()
    }

    /**
     * Migrates any photos & display options saved under "draft" to a freshly pinned appWidgetId.
     * Leaves draft empty after moving so the next unconfigured widget starts clean.
     */
    fun migrateDraftIfNeeded(context: Context, newAppWidgetId: Int): Boolean {
        if (newAppWidgetId == 0) return false
        val targetKey = newAppWidgetId.toString()
        val existing = getConfigByKey(context, targetKey, newAppWidgetId)
        if (existing.photoPaths.isNotEmpty()) return false

        val draft = getConfigByKey(context, DRAFT_KEY, 0)
        if (draft.photoPaths.isEmpty()) return false

        val targetDir = widgetDir(context, targetKey).apply { mkdirs() }
        val movedPaths = mutableListOf<String>()
        for (srcPath in draft.photoPaths) {
            val src = File(srcPath)
            if (!src.isFile) continue
            val dest = File(targetDir, src.name)
            runCatching {
                src.copyTo(dest, overwrite = true)
                src.delete()
                movedPaths.add(dest.absolutePath)
            }
        }
        if (movedPaths.isEmpty()) return false

        prefs(context).edit()
            .putString(keyPhotos(targetKey), movedPaths.joinToString(PATH_SEP))
            .putInt(keyIndex(targetKey), 0)
            .putString(keyShuffle(targetKey), draft.shuffleMode.key)
            .putBoolean(keyGrayscale(targetKey), draft.grayscale)
            .putBoolean(keyFrame(targetKey), draft.frameEnabled)
            .putLong(keyLastShuffle(targetKey), System.currentTimeMillis())
            .remove(keyPhotos(DRAFT_KEY))
            .remove(legacyKeyPaths(DRAFT_KEY))
            .remove(keyIndex(DRAFT_KEY))
            .apply()
        runCatching { widgetDir(context, DRAFT_KEY).deleteRecursively() }
        return true
    }

    fun stepPhoto(
        context: Context,
        appWidgetId: Int,
        delta: Int,
        randomShuffle: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val key = storageKeyFor(appWidgetId)
        val config = getConfigByKey(context, key, appWidgetId)
        val count = config.photoPaths.size
        if (count <= 1) return false

        val nextIndex = if (randomShuffle) {
            var candidate = Random.nextInt(count)
            if (candidate == config.currentIndex) {
                candidate = (config.currentIndex + 1) % count
            }
            candidate
        } else {
            ((config.currentIndex + delta) % count + count) % count
        }

        prefs(context).edit()
            .putInt(keyIndex(key), nextIndex)
            .putLong(keyLastShuffle(key), nowMs)
            .apply()
        return true
    }

    fun clearWidget(context: Context, appWidgetId: Int) {
        val key = storageKeyFor(appWidgetId)
        runCatching { widgetDir(context, key).deleteRecursively() }
        prefs(context).edit()
            .remove(keyPhotos(key))
            .remove(legacyKeyPaths(key))
            .remove(keyIndex(key))
            .remove(keyShuffle(key))
            .remove(keyGrayscale(key))
            .remove(keyFrame(key))
            .remove(keyLastShuffle(key))
            .apply()
    }

    private fun decodeToLocalJpeg(
        context: Context,
        dir: File,
        uri: Uri,
        timestamp: Long,
        index: Int
    ): String {
        val decoded: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val maxSide = maxOf(info.size.width, info.size.height)
                if (maxSide > MAX_PHOTO_DIM_PX) {
                    decoder.setTargetSampleSize((maxSide + MAX_PHOTO_DIM_PX - 1) / MAX_PHOTO_DIM_PX)
                }
                // Software allocator is required for JPEG compression & software Canvas drawing
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.isMutableRequired = false
            }
        } else {
            val orientation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Empty image stream")

            val maxRaw = max(bounds.outWidth, bounds.outHeight)
            if (maxRaw <= 0) error("Invalid image dimensions")

            var sampleSize = 1
            while (maxRaw / sampleSize > MAX_PHOTO_DIM_PX * 2) {
                sampleSize *= 2
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                )
            } ?: error("BitmapFactory returned null")

            val rotated = applyExifRotation(rawBitmap, orientation)
            if (rotated !== rawBitmap) rawBitmap.recycle()
            rotated
        }

        val finalBitmap = scaleDownIfNeeded(decoded, MAX_PHOTO_DIM_PX)
        if (finalBitmap !== decoded) decoded.recycle()

        val outFile = File(dir, "img_${timestamp}_$index.jpg")
        FileOutputStream(outFile).use { out ->
            val ok = finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            if (!ok) error("JPEG compress failed")
        }
        finalBitmap.recycle()
        if (!outFile.exists() || outFile.length() <= 0L) error("Saved file is empty")
        return outFile.absolutePath
    }

    private fun applyExifRotation(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val factor = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * factor).toInt().coerceAtLeast(1)
        val targetH = (source.height * factor).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }
}
