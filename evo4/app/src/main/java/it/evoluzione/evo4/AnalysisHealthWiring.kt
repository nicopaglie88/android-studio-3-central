package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.dimagrimento.WeightLossExtrasStore
import it.evoluzione.evo4.ui.dimagrimento.WeightLossStore
import it.evoluzione.evo4.ui.dimagrimento.WeightLossViewModel
import it.evoluzione.evo4.ui.evoluzione.FreshnessStore
import it.evoluzione.evo4.ui.evoluzione.FreshnessViewModel
import it.evoluzione.evo4.ui.grafici.ChartsStore
import it.evoluzione.evo4.ui.grafici.ChartsViewModel
import it.evoluzione.evo4.ui.healthconnect.HcGranularityStore
import it.evoluzione.evo4.ui.healthconnect.HcGranularityViewModel
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncStore
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncViewModel

/**
 * Lotto 763 (E30-a): cablaggio dei ViewModel Dimagrimento,
 * Grafici, granularita' e storico Health Connect e Freschezza,
 * estratto da MainActivity a comportamento invariato: stesse
 * SharedPreferences e chiavi.
 */
fun createWeightLossViewModel(context: Context): WeightLossViewModel {
    val weightLossPrefs = context.getSharedPreferences("evo4_dimagrimento", Context.MODE_PRIVATE)
    return WeightLossViewModel(object : WeightLossStore {
        override fun readPointsRaw(): String? = weightLossPrefs.getString("points", null)
        override fun writePointsRaw(raw: String) {
            weightLossPrefs.edit().putString("points", raw).apply()
        }
    }, object : WeightLossExtrasStore {
        override fun readTargetRaw(): String? = weightLossPrefs.getString("target", null)
        override fun writeTargetRaw(raw: String) {
            weightLossPrefs.edit().putString("target", raw).apply()
        }
        override fun readPhotosRaw(): String? = weightLossPrefs.getString("photos", null)
        override fun writePhotosRaw(raw: String) {
            weightLossPrefs.edit().putString("photos", raw).apply()
        }
    })
}

fun createChartsViewModel(context: Context): ChartsViewModel {
    val chartsPrefs = context.getSharedPreferences("evo4_grafici", Context.MODE_PRIVATE)
    return ChartsViewModel(object : ChartsStore {
        override fun readPointsRaw(): String? = chartsPrefs.getString("points", null)
        override fun writePointsRaw(raw: String) {
            chartsPrefs.edit().putString("points", raw).apply()
        }
        override fun readSettingsRaw(): String? = chartsPrefs.getString("settings", null)
        override fun writeSettingsRaw(raw: String) {
            chartsPrefs.edit().putString("settings", raw).apply()
        }
    })
}

fun createHcGranularityViewModel(context: Context): HcGranularityViewModel {
    val hcGranularityPrefs = context.getSharedPreferences("evo4_hcgranularita", Context.MODE_PRIVATE)
    return HcGranularityViewModel(object : HcGranularityStore {
        override fun readSamplesRaw(): String? = hcGranularityPrefs.getString("samples", null)
        override fun writeSamplesRaw(raw: String) {
            hcGranularityPrefs.edit().putString("samples", raw).apply()
        }
        override fun readPermissionsRaw(): String? = hcGranularityPrefs.getString("permissions", null)
        override fun writePermissionsRaw(raw: String) {
            hcGranularityPrefs.edit().putString("permissions", raw).apply()
        }
    })
}

fun createHcHistorySyncViewModel(context: Context): HcHistorySyncViewModel {
    val hcSyncPrefs = context.getSharedPreferences("evo4_hcsync", Context.MODE_PRIVATE)
    return HcHistorySyncViewModel(object : HcHistorySyncStore {
        override fun readPermissionsRaw(): String? = hcSyncPrefs.getString("permissions", null)
        override fun writePermissionsRaw(raw: String) {
            hcSyncPrefs.edit().putString("permissions", raw).apply()
        }
        override fun readPendingRaw(): String? = hcSyncPrefs.getString("pending", null)
        override fun writePendingRaw(raw: String) {
            hcSyncPrefs.edit().putString("pending", raw).apply()
        }
        override fun readHistoryRaw(): String? = hcSyncPrefs.getString("history", null)
        override fun writeHistoryRaw(raw: String) {
            hcSyncPrefs.edit().putString("history", raw).apply()
        }
        override fun readLastSyncRaw(): String? = hcSyncPrefs.getString("lastsync", null)
        override fun writeLastSyncRaw(raw: String) {
            hcSyncPrefs.edit().putString("lastsync", raw).apply()
        }
        override fun readEndDateRaw(): String? = hcSyncPrefs.getString("enddate", null)
        override fun writeEndDateRaw(raw: String) {
            hcSyncPrefs.edit().putString("enddate", raw).apply()
        }
    })
}

fun createFreshnessViewModel(context: Context): FreshnessViewModel {
    val freshnessPrefs = context.getSharedPreferences("evo4_freschezza", Context.MODE_PRIVATE)
    return FreshnessViewModel(object : FreshnessStore {
        override fun readRecordsRaw(): String? = freshnessPrefs.getString("records", null)
        override fun writeRecordsRaw(raw: String) {
            freshnessPrefs.edit().putString("records", raw).apply()
        }
        override fun readReferenceRaw(): String? = freshnessPrefs.getString("reference", null)
        override fun writeReferenceRaw(raw: String) {
            freshnessPrefs.edit().putString("reference", raw).apply()
        }
    })
}
