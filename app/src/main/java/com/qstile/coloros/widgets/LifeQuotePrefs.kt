package com.qstile.coloros.widgets

import android.content.Context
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
import java.time.LocalDate
import java.time.Period
import kotlin.math.max
import org.json.JSONArray
import org.json.JSONObject

enum class QuoteImagePreset(val key: String) {
    GARGANTUA("gargantua"),
    M87("m87"),
    CUSTOM("custom");

    companion object {
        fun fromKey(value: String?): QuoteImagePreset =
            entries.firstOrNull { it.key == value } ?: GARGANTUA
    }
}

enum class QuoteFontStyle(val key: String, val label: String) {
    EDITORIAL_SERIF("serif", "Editorial Serif"),
    MODERN_THIN("thin", "Modern Thin"),
    MINIMAL_MONO("mono", "Minimal Mono"),
    NOTHING_DOTTED("dotted", "Nothing Dotted");

    fun next(): QuoteFontStyle {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromKey(value: String?): QuoteFontStyle =
            entries.firstOrNull { it.key == value } ?: EDITORIAL_SERIF
    }
}

data class LifespanSnapshot(
    val birthDate: LocalDate,
    val expectedDeathAge: Int,
    val currentAge: Int,
    val remainingYears: Int
)

data class QuoteEntry(
    val text: String,
    val author: String = ""
)

data class QuoteWidgetSnapshot(
    val quoteText: String,
    val quoteAuthor: String,
    val quotes: List<QuoteEntry>,
    val activeIndex: Int,
    val rotateDaily: Boolean,
    val fontStyle: QuoteFontStyle,
    val preset: QuoteImagePreset,
    val customPhotoPath: String?
)

/**
 * Pure local SharedPreferences persistence for Time to Live, Time to Die, and Quote widgets.
 * Zero network, zero database, zero background timers.
 */
object LifeQuotePrefs {
    private const val PREFS_NAME = "life_quote_prefs"
    private const val QUOTE_LIST_PREFS_NAME = "quote_widget_prefs"
    private const val KEY_BIRTH_YEAR = "birth_year"
    private const val KEY_BIRTH_MONTH = "birth_month"
    private const val KEY_BIRTH_DAY = "birth_day"
    private const val KEY_DEATH_AGE = "expected_death_age"
    private const val KEY_QUOTE_TEXT = "quote_text"
    private const val KEY_QUOTES_JSON = "quotes_json"
    private const val KEY_GLOBAL_QUOTES_JSON = "global_quotes_json"
    private const val KEY_CURRENT_QUOTE_INDEX = "current_quote_index"
    private const val KEY_ROTATE_DAILY = "rotate_quote_daily"
    private const val KEY_LAST_QUOTE_EPOCH_DAY = "last_quote_epoch_day"
    private const val KEY_FONT_STYLE = "quote_font_style"
    private const val KEY_QUOTE_PRESET = "quote_image_preset"
    private const val KEY_CUSTOM_PHOTO_PATH = "quote_custom_photo_path"

    private const val CUSTOM_PHOTO_FILENAME = "quote_custom_bg.jpg"

    const val DEFAULT_DEATH_AGE = 80
    const val MIN_DEATH_AGE = 20
    const val MAX_DEATH_AGE = 120
    const val DEFAULT_QUOTE = "Time is what we want most, but use worst."

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun quoteListPrefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(QUOTE_LIST_PREFS_NAME, Context.MODE_PRIVATE)

    fun getBirthDate(context: Context): LocalDate {
        val sp = prefs(context)
        val year = sp.getInt(KEY_BIRTH_YEAR, 2002).coerceIn(1900, LocalDate.now().year)
        val month = sp.getInt(KEY_BIRTH_MONTH, 1).coerceIn(1, 12)
        val maxDay = LocalDate.of(year, month, 1).lengthOfMonth()
        val day = sp.getInt(KEY_BIRTH_DAY, 1).coerceIn(1, maxDay)
        return LocalDate.of(year, month, day)
    }

    fun setBirthDate(context: Context, date: LocalDate) {
        prefs(context).edit()
            .putInt(KEY_BIRTH_YEAR, date.year)
            .putInt(KEY_BIRTH_MONTH, date.monthValue)
            .putInt(KEY_BIRTH_DAY, date.dayOfMonth)
            .apply()
        LifeQuoteWidgetUpdater.refreshLifespanWidgets(context)
    }

    fun getExpectedDeathAge(context: Context): Int =
        prefs(context).getInt(KEY_DEATH_AGE, DEFAULT_DEATH_AGE).coerceIn(MIN_DEATH_AGE, MAX_DEATH_AGE)

    fun setExpectedDeathAge(context: Context, age: Int) {
        val safe = age.coerceIn(MIN_DEATH_AGE, MAX_DEATH_AGE)
        prefs(context).edit().putInt(KEY_DEATH_AGE, safe).apply()
        LifeQuoteWidgetUpdater.refreshLifespanWidgets(context)
    }

    fun getLifespanSnapshot(context: Context): LifespanSnapshot {
        val birth = getBirthDate(context)
        val deathAge = getExpectedDeathAge(context)
        val rawAge = Period.between(birth, LocalDate.now()).years.coerceAtLeast(0)
        val currentAge = rawAge.coerceIn(0, deathAge)
        val remaining = (deathAge - currentAge).coerceAtLeast(0)
        return LifespanSnapshot(
            birthDate = birth,
            expectedDeathAge = deathAge,
            currentAge = currentAge,
            remainingYears = remaining
        )
    }

    fun getQuotes(context: Context): List<QuoteEntry> {
        val qsp = quoteListPrefs(context)
        if (!qsp.contains(KEY_GLOBAL_QUOTES_JSON)) {
            val sp = prefs(context)
            // Seamless migration from previous quotes_json or single legacy quote_text
            val migratedRaw = sp.getString(KEY_QUOTES_JSON, null)
            val seeded = if (!migratedRaw.isNullOrBlank()) {
                parseQuotesJson(migratedRaw)
            } else {
                val legacy = sp.getString(KEY_QUOTE_TEXT, null)?.trim()?.takeIf { it.isNotEmpty() }
                listOf(QuoteEntry(legacy ?: DEFAULT_QUOTE))
            }
            saveQuotesRaw(qsp, seeded)
            sp.edit()
                .putInt(KEY_CURRENT_QUOTE_INDEX, 0)
                .putLong(KEY_LAST_QUOTE_EPOCH_DAY, LocalDate.now().toEpochDay())
                .apply()
            return seeded
        }

        val raw = qsp.getString(KEY_GLOBAL_QUOTES_JSON, "[]") ?: "[]"
        return parseQuotesJson(raw)
    }

    private fun parseQuotesJson(raw: String): List<QuoteEntry> {
        val out = mutableListOf<QuoteEntry>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i)
                val text = obj?.optString("text", "")?.trim().orEmpty()
                val author = obj?.optString("author", "")?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    out.add(QuoteEntry(text = text, author = author))
                }
            }
        } catch (_: Throwable) {
            // Corrupt JSON falls back safely to empty list
        }
        return out
    }

    private fun saveQuotesRaw(sp: SharedPreferences, list: List<QuoteEntry>) {
        val arr = JSONArray()
        for (entry in list) {
            val cleaned = entry.text.trim()
            if (cleaned.isNotEmpty()) {
                val obj = JSONObject().put("text", cleaned)
                val cleanAuthor = entry.author.trim()
                if (cleanAuthor.isNotEmpty()) {
                    obj.put("author", cleanAuthor)
                }
                arr.put(obj)
            }
        }
        sp.edit().putString(KEY_GLOBAL_QUOTES_JSON, arr.toString()).apply()
    }

    fun getQuoteSnapshot(context: Context): QuoteWidgetSnapshot {
        val sp = prefs(context)
        val quotes = getQuotes(context)
        val safeIndex = if (quotes.isEmpty()) {
            0
        } else {
            sp.getInt(KEY_CURRENT_QUOTE_INDEX, 0).coerceIn(0, quotes.lastIndex)
        }
        val activeEntry = quotes.getOrNull(safeIndex)
        val activeText = activeEntry?.text ?: "Tap to add a quote"
        val activeAuthor = activeEntry?.author.orEmpty()
        val rotateDaily = sp.getBoolean(KEY_ROTATE_DAILY, true)
        val fontStyle = QuoteFontStyle.fromKey(sp.getString(KEY_FONT_STYLE, QuoteFontStyle.EDITORIAL_SERIF.key))
        val storedPreset = QuoteImagePreset.fromKey(sp.getString(KEY_QUOTE_PRESET, QuoteImagePreset.GARGANTUA.key))
        val customPath = sp.getString(KEY_CUSTOM_PHOTO_PATH, null)?.takeIf { File(it).isFile }
        val effectivePreset = if (storedPreset == QuoteImagePreset.CUSTOM && customPath == null) {
            QuoteImagePreset.GARGANTUA
        } else {
            storedPreset
        }
        return QuoteWidgetSnapshot(
            quoteText = activeText,
            quoteAuthor = activeAuthor,
            quotes = quotes,
            activeIndex = safeIndex,
            rotateDaily = rotateDaily,
            fontStyle = fontStyle,
            preset = effectivePreset,
            customPhotoPath = customPath
        )
    }

    fun addQuote(context: Context, text: String, author: String = "") {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val qsp = quoteListPrefs(context)
        val sp = prefs(context)
        val list = getQuotes(context).toMutableList()
        list.add(QuoteEntry(text = cleaned, author = author.trim()))
        saveQuotesRaw(qsp, list)
        sp.edit().putInt(KEY_CURRENT_QUOTE_INDEX, list.lastIndex).apply()
        LifeQuoteWidgetUpdater.notifyQuoteDataChangedAndRefresh(context)
    }

    fun updateQuote(
        context: Context,
        index: Int,
        text: String,
        author: String = "",
        selectAsActive: Boolean = true
    ) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val qsp = quoteListPrefs(context)
        val sp = prefs(context)
        val list = getQuotes(context).toMutableList()
        if (index !in list.indices) return
        list[index] = QuoteEntry(text = cleaned, author = author.trim())
        saveQuotesRaw(qsp, list)
        if (selectAsActive) {
            sp.edit().putInt(KEY_CURRENT_QUOTE_INDEX, index).apply()
        }
        LifeQuoteWidgetUpdater.notifyQuoteDataChangedAndRefresh(context)
    }

    fun setQuoteFontStyle(context: Context, style: QuoteFontStyle) {
        prefs(context).edit().putString(KEY_FONT_STYLE, style.key).apply()
        LifeQuoteWidgetUpdater.refreshQuoteWidgets(context)
    }

    fun cycleQuoteFontStyle(context: Context): QuoteFontStyle {
        val next = getQuoteSnapshot(context).fontStyle.next()
        setQuoteFontStyle(context, next)
        return next
    }

    fun deleteQuote(context: Context, index: Int) {
        val qsp = quoteListPrefs(context)
        val sp = prefs(context)
        val list = getQuotes(context).toMutableList()
        if (index !in list.indices) return
        list.removeAt(index)
        saveQuotesRaw(qsp, list)
        val newIndex = if (list.isEmpty()) {
            0
        } else {
            sp.getInt(KEY_CURRENT_QUOTE_INDEX, 0).coerceIn(0, list.lastIndex)
        }
        sp.edit().putInt(KEY_CURRENT_QUOTE_INDEX, newIndex).apply()
        LifeQuoteWidgetUpdater.notifyQuoteDataChangedAndRefresh(context)
    }

    fun setActiveQuoteIndex(context: Context, index: Int) {
        val quotes = getQuotes(context)
        if (quotes.isEmpty()) return
        val safe = index.coerceIn(0, quotes.lastIndex)
        prefs(context).edit().putInt(KEY_CURRENT_QUOTE_INDEX, safe).apply()
        LifeQuoteWidgetUpdater.refreshQuoteWidgets(context)
    }

    fun stepQuote(context: Context, delta: Int): Int {
        val quotes = getQuotes(context)
        if (quotes.size <= 1) return 0
        val sp = prefs(context)
        val current = sp.getInt(KEY_CURRENT_QUOTE_INDEX, 0).coerceIn(0, quotes.lastIndex)
        val next = ((current + delta) % quotes.size + quotes.size) % quotes.size
        sp.edit().putInt(KEY_CURRENT_QUOTE_INDEX, next).apply()
        return next
    }

    fun setRotateDaily(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ROTATE_DAILY, enabled).apply()
    }

    /**
     * Zero-battery daily rotation called lazily on unlock / date change / passive widget update.
     * @return true if the active quote index advanced to the next entry.
     */
    fun maybeRotateDaily(context: Context): Boolean {
        val sp = prefs(context)
        if (!sp.getBoolean(KEY_ROTATE_DAILY, true)) return false
        val quotes = getQuotes(context)
        if (quotes.size <= 1) return false

        val todayEpoch = LocalDate.now().toEpochDay()
        val lastEpoch = sp.getLong(KEY_LAST_QUOTE_EPOCH_DAY, 0L)
        if (lastEpoch == 0L) {
            sp.edit().putLong(KEY_LAST_QUOTE_EPOCH_DAY, todayEpoch).apply()
            return false
        }
        if (todayEpoch == lastEpoch) return false

        val current = sp.getInt(KEY_CURRENT_QUOTE_INDEX, 0).coerceIn(0, quotes.lastIndex)
        val next = (current + 1) % quotes.size
        sp.edit()
            .putInt(KEY_CURRENT_QUOTE_INDEX, next)
            .putLong(KEY_LAST_QUOTE_EPOCH_DAY, todayEpoch)
            .apply()
        return true
    }

    fun setQuoteText(context: Context, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        val list = getQuotes(context)
        if (list.isEmpty()) {
            addQuote(context, cleaned)
        } else {
            updateQuote(context, prefs(context).getInt(KEY_CURRENT_QUOTE_INDEX, 0).coerceIn(0, list.lastIndex), cleaned)
        }
    }

    fun setQuotePreset(context: Context, preset: QuoteImagePreset) {
        prefs(context).edit().putString(KEY_QUOTE_PRESET, preset.key).apply()
        LifeQuoteWidgetUpdater.refreshQuoteWidgets(context)
    }

    /**
     * Decodes a user-picked photo immediately via ImageDecoder (API 28+ native HEIC / Ultra HDR /
     * WebP / PNG + auto EXIF rotation) into an app-private SDR JPEG (<= 1024px, quality 90).
     * Must be called off the main thread (Dispatchers.IO via Activity lifecycleScope).
     *
     * @return null on success, or a concise error description on failure.
     */
    fun saveCustomPhoto(context: Context, uri: Uri): String? {
        val appContext = context.applicationContext
        val maxDim = 1024
        return try {
            val decoded: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > maxDim) {
                        decoder.setTargetSampleSize((maxSide + maxDim - 1) / maxDim)
                    }
                    // Software allocator is required for JPEG compression & software Canvas drawing
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                }
            } else {
                val orientation = runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return "Empty image stream"

                val maxRaw = max(bounds.outWidth, bounds.outHeight)
                if (maxRaw <= 0) return "Invalid image dimensions"

                var sampleSize = 1
                while (maxRaw / sampleSize > maxDim * 2) {
                    sampleSize *= 2
                }
                val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(
                        stream,
                        null,
                        BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        }
                    )
                } ?: return "BitmapFactory returned null"

                val rotated = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(90f) }, true)
                    ExifInterface.ORIENTATION_ROTATE_180 -> Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(180f) }, true)
                    ExifInterface.ORIENTATION_ROTATE_270 -> Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(270f) }, true)
                    else -> raw
                }
                if (rotated !== raw) raw.recycle()
                rotated
            }

            val largest = max(decoded.width, decoded.height)
            val finalBitmap = if (largest > maxDim) {
                val factor = maxDim.toFloat() / largest.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * factor).toInt().coerceAtLeast(1),
                    (decoded.height * factor).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }
            if (finalBitmap !== decoded) decoded.recycle()

            val oldPath = prefs(appContext).getString(KEY_CUSTOM_PHOTO_PATH, null)
            val destFile = File(appContext.filesDir, "quote_custom_bg_${System.currentTimeMillis()}.jpg")
            FileOutputStream(destFile).use { out ->
                val ok = finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                if (!ok) {
                    finalBitmap.recycle()
                    return "JPEG compress failed"
                }
            }
            finalBitmap.recycle()
            if (!destFile.exists() || destFile.length() <= 0L) return "Saved file is empty"

            prefs(appContext).edit()
                .putString(KEY_CUSTOM_PHOTO_PATH, destFile.absolutePath)
                .putString(KEY_QUOTE_PRESET, QuoteImagePreset.CUSTOM.key)
                .apply()

            if (!oldPath.isNullOrBlank() && oldPath != destFile.absolutePath) {
                runCatching { File(oldPath).delete() }
            }
            runCatching { File(appContext.filesDir, CUSTOM_PHOTO_FILENAME).delete() }

            LifeQuoteWidgetUpdater.refreshQuoteWidgets(appContext)
            null
        } catch (err: Throwable) {
            "${err.javaClass.simpleName}: ${err.message ?: "decode failed"}"
        }
    }
}
