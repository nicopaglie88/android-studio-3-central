package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.backup.ExcelExportViewModel
import it.evoluzione.evo4.ui.backup.ImportPreflightViewModel
import it.evoluzione.evo4.ui.backup.JsonSchemaViewModel

/**
 * Lotto 760 (E30-a): cablaggio dei ViewModel Backup/Export
 * (Excel, schema JSON, preflight di import), estratto da
 * MainActivity a comportamento invariato: stesse SharedPreferences,
 * stesse chiavi, stesso repository passato al preflight.
 */
fun createExcelExportViewModel(context: Context): ExcelExportViewModel {
    val excelExportPrefs = context.getSharedPreferences("evo4_excel", Context.MODE_PRIVATE)
    return it.evoluzione.evo4.ui.backup.ExcelExportViewModel(object : it.evoluzione.evo4.ui.backup.ExcelExportStore {
        override fun readRaw(): String? = excelExportPrefs.getString("sheets", null)
        override fun writeRaw(raw: String) {
            excelExportPrefs.edit().putString("sheets", raw).apply()
        }
    })
}

fun createJsonSchemaViewModel(context: Context): JsonSchemaViewModel {
    val jsonSchemaPrefs = context.getSharedPreferences("evo4_jsonschema", Context.MODE_PRIVATE)
    return it.evoluzione.evo4.ui.backup.JsonSchemaViewModel(object : it.evoluzione.evo4.ui.backup.JsonSchemaStore {
        override fun readRaw(): String? = jsonSchemaPrefs.getString("document", null)
        override fun writeRaw(raw: String) {
            jsonSchemaPrefs.edit().putString("document", raw).apply()
        }
    })
}

fun createImportPreflightViewModel(context: Context, repository: EvoRepository): ImportPreflightViewModel {
    val importPreflightPrefs = context.getSharedPreferences("evo4_importpreflight", Context.MODE_PRIVATE)
    return it.evoluzione.evo4.ui.backup.ImportPreflightViewModel(object : it.evoluzione.evo4.ui.backup.ImportPreflightStore {
        override fun readDocumentRaw(): String? = importPreflightPrefs.getString("document", null)
        override fun writeDocumentRaw(raw: String) {
            importPreflightPrefs.edit().putString("document", raw).apply()
        }
        override fun readResolutionsRaw(): String? = importPreflightPrefs.getString("resolutions", null)
        override fun writeResolutionsRaw(raw: String) {
            importPreflightPrefs.edit().putString("resolutions", raw).apply()
        }
        override fun readConfirmationRaw(): String? = importPreflightPrefs.getString("confirmation", null)
        override fun writeConfirmationRaw(raw: String) {
            importPreflightPrefs.edit().putString("confirmation", raw).apply()
        }
    }, repository)
}
