package it.roadpilot.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import it.roadpilot.preview.OfflinePreviewPack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

@Composable
internal fun OfflineMapImportCard() {
    val context = LocalContext.current.applicationContext
    val enabled by produceState(false, context) {
        value = withContext(Dispatchers.IO) { OfflinePreviewPack.hasBundledManifest(context) }
    }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !busy) {
            busy = true
            status = "Verifica della mappa…"
            scope.launch {
                try {
                    status = if (stageOfflineMapImport(context, uri))
                        "Mappa offline verificata. Riapri Road Pilot su Android Auto."
                    else "File non compatibile, non valido o spazio insufficiente."
                } finally {
                    busy = false
                }
            }
        }
    }
    if (!enabled) return
    Column {
        Text("Mappa offline di prova")
        Button(enabled = !busy, onClick = {
            try {
                picker.launch("application/zip")
            } catch (_: android.content.ActivityNotFoundException) {
                status = "Il selettore di file non è disponibile."
            }
        }) { Text("Scegli mappa offline") }
        status?.let { Text(it) }
    }
}

private suspend fun stageOfflineMapImport(context: Context, uri: Uri): Boolean =
    withContext(Dispatchers.IO) {
        if (uri.scheme != "content") return@withContext false
        var tmp: File? = null
        try {
            val file = File.createTempFile("road_preview_", ".zip", context.cacheDir)
            tmp = file
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext false
            input.use { from ->
                file.outputStream().use { to ->
                    val buffer = ByteArray(32_768)
                    var size = 0L
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = from.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        size += count
                        if (size > OfflinePreviewPack.PACK_TOTAL_CAP) return@withContext false
                        to.write(buffer, 0, count)
                    }
                }
            }
            coroutineContext.ensureActive()
            OfflinePreviewPack.importArchive(context, file) != null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        } finally {
            tmp?.delete()
        }
    }
