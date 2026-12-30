package com.trinity.sample.engine

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font
import android.graphics.fonts.FontFamily
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.annotation.FontRes
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import com.trinity.sample.R
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * The fonts for titles and captions: the ones in the app and the user's own. A letter that a font
 * does not have comes from a font that goes with it, or else from the phone's own.
 */
object TextFonts {
    /** [joined] has the Arabic and Urdu letters that go with a font without them. */
    class Ready(val id: String, @StringRes val label: Int, @FontRes val file: Int?, @FontRes val joined: Int? = null)

    /** A font file the user added. */
    data class Own(val id: String, val name: String)

    /** Their licences are in docs/licenses. Projects save the id. */
    val ready = listOf(
        Ready("system", R.string.font_plain, null),
        Ready("lexend", R.string.font_modern, R.font.lexend_bold, R.font.title_lalezar),
        Ready("anton", R.string.font_strong, R.font.title_anton, R.font.title_lalezar),
        Ready("bebas", R.string.font_tall, R.font.title_bebas, R.font.title_lalezar),
        Ready("titan", R.string.font_bubble, R.font.title_titan, R.font.title_lalezar),
        Ready("bangers", R.string.font_comic, R.font.title_bangers, R.font.title_lalezar),
        Ready("dm_serif", R.string.font_elegant, R.font.title_dm_serif, R.font.title_lateef),
        Ready("pacifico", R.string.font_brush, R.font.title_pacifico, R.font.title_nastaliq),
        Ready("patrick", R.string.font_handwriting, R.font.title_patrick_hand, R.font.title_nastaliq),
        Ready("courier", R.string.font_typewriter, R.font.title_courier_prime, R.font.title_lateef),
        Ready("righteous", R.string.font_retro, R.font.title_righteous, R.font.title_lalezar),
        Ready("monoton", R.string.font_tube, R.font.title_monoton, R.font.title_lalezar),
        Ready("nastaliq", R.string.font_nastaliq, R.font.title_nastaliq),
        Ready("lalezar", R.string.font_lalezar, R.font.title_lalezar),
        Ready("lateef", R.string.font_lateef, R.font.title_lateef)
    )

    private const val OWN = "own:"
    private const val MAX_BYTES = 30L * 1024 * 1024

    private var app: Context? = null
    private val opened = ConcurrentHashMap<String, Typeface>()
    private val plain: Typeface by lazy { Typeface.create("sans-serif", Typeface.BOLD) }

    fun init(context: Context) {
        app = context.applicationContext
    }

    /** Fast after the first time. An unknown or removed font gives the plain one. */
    fun typeface(id: String): Typeface {
        opened[id]?.let { return it }
        val context = app ?: return plain
        val font = runCatching {
            if (id.startsWith(OWN)) open(File(folder(context), id.removePrefix(OWN)))
            else ready.find { it.id == id }?.let { open(context, it) }
        }.getOrNull() ?: return plain
        opened[id] = font
        return font
    }

    private fun open(context: Context, font: Ready): Typeface? {
        val file = font.file ?: return null
        // Older phones show their own Urdu letters instead.
        if (font.joined == null || Build.VERSION.SDK_INT < 29) return ResourcesCompat.getFont(context, file)
        fun family(id: Int) = FontFamily.Builder(Font.Builder(context.resources, id).build()).build()
        return Typeface.CustomFallbackBuilder(family(file)).addCustomFallback(family(font.joined)).setSystemFallback("sans-serif").build()
    }

    // --- The user's own fonts ---

    fun own(): List<Own> = app?.let { folder(it).listFiles() }.orEmpty()
        .filter { it.isFont }.sortedByDescending { it.lastModified() }.map { Own(OWN + it.name, it.nameWithoutExtension) }

    /** Copies a font file into the app. Null if the file is not a font. Call it away from the main thread. */
    fun add(uri: Uri): Own? {
        val context = app ?: return null
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
        return runCatching { context.contentResolver.openInputStream(uri)?.use { add(name, it) } }.getOrNull()
    }

    internal fun add(fileName: String, input: java.io.InputStream): Own? {
        val folder = folder(app ?: return null).apply { mkdirs() }
        val temp = File.createTempFile("font", ".tmp", folder)
        try {
            temp.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var size = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    size += count
                    if (size > MAX_BYTES) return null
                    out.write(buffer, 0, count)
                }
            }
            val font = open(temp) ?: return null
            // The letters of any language can stay in the name; what a path could misread cannot.
            val base = fileName.substringAfterLast('/').substringBeforeLast('.').replace(Regex("[\\p{Cntrl}\\\\:*?\"<>|/]"), " ").trim().trim('.').take(40).ifEmpty { "Font" }
            val names = generateSequence(1) { it + 1 }.map { File(folder, if (it == 1) "$base.ttf" else "$base $it.ttf") }
            // The same file again is the same font, not a second one.
            val file = names.first { !it.exists() || it.length() == temp.length() && it.readBytes().contentEquals(temp.readBytes()) }
            if (!file.exists() && !temp.renameTo(file)) return null
            opened[OWN + file.name] = font
            return Own(OWN + file.name, file.nameWithoutExtension)
        } finally {
            temp.delete()
        }
    }

    /** Titles in this font are drawn in the plain one from now on. */
    fun remove(own: Own) {
        File(folder(app ?: return), own.id.removePrefix(OWN)).delete()
        opened.remove(own.id)
    }

    private fun folder(context: Context) = File(context.filesDir, "fonts")

    private val File.isFont get() = extension == "ttf"

    /** Android gives the plain font for a broken file on some versions, so the start of the file is checked too. */
    private fun open(file: File): Typeface? {
        val start = file.inputStream().use { stream -> ByteArray(4).also { if (stream.read(it) < 4) return null } }
        val isFont = start.contentEquals(byteArrayOf(0, 1, 0, 0)) || String(start, Charsets.ISO_8859_1) in listOf("OTTO", "true", "ttcf")
        if (!isFont) return null
        return if (Build.VERSION.SDK_INT >= 26) Typeface.Builder(file).build() else Typeface.createFromFile(file)
    }
}
