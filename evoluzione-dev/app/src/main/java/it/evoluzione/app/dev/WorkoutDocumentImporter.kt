package it.evoluzione.app.dev

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

internal class WorkoutDocumentImporter(private val context: Context) {
    private val cache get() = context.cacheDir
    private val resolver get() = context.contentResolver

    private suspend fun transcribe(uri: Uri, pdf: Boolean): String = withContext(Dispatchers.IO) {
        check(uri.scheme == "content") { "Unsupported URI" }
        val mime = resolver.getType(uri)
        check(if (pdf) mime == "application/pdf" else mime?.startsWith("image/") == true) { "Unsupported content type" }
        val engine = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            if (!pdf) {
                val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                    val width = info.size.width
                    val height = info.size.height
                    val scale = minOf(1.0, EDGE.toDouble() / maxOf(width, height))
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
                    decoder.setTargetSize((width * scale).roundToInt().coerceAtLeast(1), (height * scale).roundToInt().coerceAtLeast(1))
                }
                engine.process(InputImage.fromBitmap(bitmap, 0)).await().text
            } else {
                val staged = File.createTempFile("plan_", ".pdf", cache)
                try {
                    resolver.openInputStream(uri)?.use { input ->
                        staged.outputStream().use { out ->
                            val buf = ByteArray(32 * 1024)
                            var bytes = 0L
                            while (true) {
                                ensureActive()
                                val count = input.read(buf)
                                if (count < 0) break
                                bytes += count
                                require(bytes <= MAX_PDF_BYTES) { "PDF file too large" }
                                out.write(buf, 0, count)
                            }
                        }
                    } ?: error("Document unavailable")
                    val fd = ParcelFileDescriptor.open(staged, ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = try { PdfRenderer(fd) } catch (e: Exception) { fd.close(); throw e }
                    renderer.use {
                        val pages = it.pageCount
                        require(pages in 1..MAX_PAGES) { "Unsupported page count" }
                        buildString {
                            for (i in 0 until pages) {
                                ensureActive()
                                // Limit rendered memory independently from the PDF's page dimensions.
                                val bitmap = it.openPage(i).use { page ->
                                    val scale = EDGE.toDouble() / maxOf(page.width, page.height)
                                    Bitmap.createBitmap((page.width*scale).roundToInt().coerceAtLeast(1),
                                        (page.height*scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).also { pixels ->
                                        pixels.eraseColor(Color.WHITE)
                                        val transform = Matrix().apply { setScale(scale.toFloat(), scale.toFloat()) }
                                        page.render(pixels, null, transform, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    }
                                }
                                val text = engine.process(InputImage.fromBitmap(bitmap, 0)).await().text
                                if (length + text.length + 1 > MAX_TEXT_BYTES) error("Too many lines")
                                appendLine(text)
                            }
                        }
                    }
                } finally { staged.delete() }
            }
        } finally { engine.close() }
    }

    suspend fun planDays(uri: Uri, isPdf: Boolean): List<String> {
        val text = transcribe(uri, isPdf)
        return WorkoutPlanDays.parse(text)
    }

    private companion object {
        const val EDGE = 1600
        const val MAX_PDF_BYTES = 16L * 1024 * 1024
        const val MAX_PAGES = 10
        const val MAX_TEXT_BYTES = 32_768
    }
}
