package it.evoluzione.app.dev

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class WorkoutDocumentImportTest {
    @Test
    fun recognizesOnlyLabelsInSyntheticPhoto() = verify(false)
    @Test
    fun recognizesOnlyLabelsInSyntheticRasterPdf() = verify(true)

    private fun verify(pdf: Boolean) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val fixture = sheet()
        val out = ByteArrayOutputStream()
        try {
            if (pdf) {
                val doc = PdfDocument()
                try {
                    val page = doc.startPage(PdfDocument.PageInfo.Builder(fixture.width, fixture.height, 1).create())
                    page.canvas.drawBitmap(fixture, 0f, 0f, null)
                    doc.finishPage(page)
                    doc.writeTo(out)
                } finally { doc.close() }
            } else {
                check(fixture.compress(Bitmap.CompressFormat.PNG, 100, out))
            }
        } finally { fixture.recycle() }

        val uri = putFixture(ctx, if (pdf) "pdf" else "png", out.toByteArray())
        try {
            val result = runBlocking {
                withTimeout(55_000) { WorkoutDocumentImporter(ctx).planDays(uri, pdf) }
            }
            assertEquals(listOf("Giorno A", "Giorno B"), result)
        } finally {
            ctx.contentResolver.delete(uri, null, null)
        }
    }

    private fun sheet(): Bitmap {
        val bitmap = Bitmap.createBitmap(1200, 760, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            textSize = 58f
        }
        listOf("Giorno A", "Squat 3 x 8", "Giorno B", "Rematore 3 x 10").forEachIndexed { i, line ->
            canvas.drawText(line, 72f, (125 + 148*i).toFloat(), paint)
        }
        return bitmap
    }

    private fun putFixture(ctx: Context, ext: String, data: ByteArray): Uri {
        val cr = ctx.contentResolver
        val pending = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "evo-ci-${UUID.randomUUID()}.$ext")
            put(MediaStore.MediaColumns.MIME_TYPE, if(ext=="pdf") "application/pdf" else "image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = checkNotNull(cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, pending))
        try {
            checkNotNull(cr.openOutputStream(uri)).use { it.write(data) }
            check(cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },null,null)==1)
            return uri
        } catch (e: Exception) {
            cr.delete(uri,null,null)
            throw e
        }
    }
}
