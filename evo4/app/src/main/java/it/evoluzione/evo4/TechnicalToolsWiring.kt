package it.evoluzione.evo4

import android.content.Context
import it.evoluzione.evo4.ui.accessibilita.AccessibilityStore
import it.evoluzione.evo4.ui.accessibilita.AccessibilityViewModel
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesStore
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesViewModel
import it.evoluzione.evo4.ui.carico.PerceivedLoadStore
import it.evoluzione.evo4.ui.carico.PerceivedLoadViewModel
import it.evoluzione.evo4.ui.copiapasti.MealCopyViewModel
import it.evoluzione.evo4.ui.copiapasti.MealTemplateStore
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsStore
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsViewModel
import it.evoluzione.evo4.ui.formule.FormulasStore
import it.evoluzione.evo4.ui.formule.FormulasViewModel
import it.evoluzione.evo4.ui.guidachat.ChatGuideStore
import it.evoluzione.evo4.ui.guidachat.ChatGuideViewModel
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationStore
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationViewModel
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceStore
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceViewModel
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessStore
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessViewModel
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesStore
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesViewModel
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaStore
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaViewModel
import it.evoluzione.evo4.ui.statosync.SyncStatusStore
import it.evoluzione.evo4.ui.statosync.SyncStatusViewModel
import it.evoluzione.evo4.ui.widget.WidgetShortcutsStore
import it.evoluzione.evo4.ui.widget.WidgetShortcutsViewModel

/**
 * Lotto 793 (E30-a): cablaggio dei ViewModel dell'area tecnica
 * (accessibilita', personalizzazione, carico, formule, stato
 * sync, guida chat, screenshot QA, flussi maestro, accettazione,
 * widget, prove) e della copia pasti, estratto da MainActivity
 * a comportamento invariato: stesse SharedPreferences e chiavi.
 */

fun createAccessibilityViewModel(context: Context): AccessibilityViewModel {
    val a11yPrefs = context.getSharedPreferences("evo4_accessibilita", Context.MODE_PRIVATE)
    return AccessibilityViewModel(object : AccessibilityStore {
        override fun readThemeRaw(): String? = a11yPrefs.getString("theme", null)
        override fun writeThemeRaw(raw: String) { a11yPrefs.edit().putString("theme", raw).apply() }
        override fun readIconRaw(): String? = a11yPrefs.getString("icon", null)
        override fun writeIconRaw(raw: String) { a11yPrefs.edit().putString("icon", raw).apply() }
        override fun readPairsRaw(): String? = a11yPrefs.getString("pairs", null)
        override fun writePairsRaw(raw: String) { a11yPrefs.edit().putString("pairs", raw).apply() }
        override fun readTargetsRaw(): String? = a11yPrefs.getString("targets", null)
        override fun writeTargetsRaw(raw: String) { a11yPrefs.edit().putString("targets", raw).apply() }
        override fun readSamplesRaw(): String? = a11yPrefs.getString("samples", null)
        override fun writeSamplesRaw(raw: String) { a11yPrefs.edit().putString("samples", raw).apply() }
        override fun readScaleRaw(): String? = a11yPrefs.getString("scale", null)
        override fun writeScaleRaw(raw: String) { a11yPrefs.edit().putString("scale", raw).apply() }
    })
}

fun createPersonalizationViewModel(context: Context): PersonalizationViewModel {
    val persPrefs = context.getSharedPreferences("evo4_personalizzazione", Context.MODE_PRIVATE)
    return PersonalizationViewModel(object : PersonalizationStore {
        override fun readThemeRaw(): String? = persPrefs.getString("theme", null)
        override fun writeThemeRaw(raw: String) { persPrefs.edit().putString("theme", raw).apply() }
        override fun readDensityRaw(): String? = persPrefs.getString("density", null)
        override fun writeDensityRaw(raw: String) { persPrefs.edit().putString("density", raw).apply() }
        override fun readHapticsRaw(): String? = persPrefs.getString("haptics", null)
        override fun writeHapticsRaw(raw: String) { persPrefs.edit().putString("haptics", raw).apply() }
        override fun readSamplesRaw(): String? = persPrefs.getString("samples", null)
        override fun writeSamplesRaw(raw: String) { persPrefs.edit().putString("samples", raw).apply() }
        override fun readOrderRaw(): String? = persPrefs.getString("order", null)
        override fun writeOrderRaw(raw: String) { persPrefs.edit().putString("order", raw).apply() }
    })
}

fun createPerceivedLoadViewModel(context: Context): PerceivedLoadViewModel {
    val caricoPrefs = context.getSharedPreferences("evo4_carico", Context.MODE_PRIVATE)
    return PerceivedLoadViewModel(object : PerceivedLoadStore {
        override fun readScreenRaw(): String? = caricoPrefs.getString("screen", null)
        override fun writeScreenRaw(raw: String) { caricoPrefs.edit().putString("screen", raw).apply() }
        override fun readLoadingRaw(): String? = caricoPrefs.getString("loading", null)
        override fun writeLoadingRaw(raw: String) { caricoPrefs.edit().putString("loading", raw).apply() }
        override fun readPlaceholdersRaw(): String? = caricoPrefs.getString("placeholders", null)
        override fun writePlaceholdersRaw(raw: String) { caricoPrefs.edit().putString("placeholders", raw).apply() }
        override fun readAnimationsRaw(): String? = caricoPrefs.getString("animations", null)
        override fun writeAnimationsRaw(raw: String) { caricoPrefs.edit().putString("animations", raw).apply() }
    })
}

fun createFormulasViewModel(context: Context): FormulasViewModel {
    val formulePrefs = context.getSharedPreferences("evo4_formule", Context.MODE_PRIVATE)
    return FormulasViewModel(object : FormulasStore {
        override fun readBaselineRaw(): String? = formulePrefs.getString("baseline", null)
        override fun writeBaselineRaw(raw: String) { formulePrefs.edit().putString("baseline", raw).apply() }
        override fun readModifiedRaw(): String? = formulePrefs.getString("modified", null)
        override fun writeModifiedRaw(raw: String) { formulePrefs.edit().putString("modified", raw).apply() }
        override fun readInputsRaw(): String? = formulePrefs.getString("inputs", null)
        override fun writeInputsRaw(raw: String) { formulePrefs.edit().putString("inputs", raw).apply() }
    })
}

fun createSyncStatusViewModel(context: Context): SyncStatusViewModel {
    val statoSyncPrefs = context.getSharedPreferences("evo4_statosync", Context.MODE_PRIVATE)
    return SyncStatusViewModel(object : SyncStatusStore {
        override fun readEventsRaw(): String? = statoSyncPrefs.getString("events", null)
        override fun writeEventsRaw(raw: String) { statoSyncPrefs.edit().putString("events", raw).apply() }
        override fun readReferenceRaw(): String? = statoSyncPrefs.getString("reference", null)
        override fun writeReferenceRaw(raw: String) { statoSyncPrefs.edit().putString("reference", raw).apply() }
    })
}

fun createChatGuideViewModel(context: Context): ChatGuideViewModel {
    val guidaChatPrefs = context.getSharedPreferences("evo4_guidachat", Context.MODE_PRIVATE)
    return ChatGuideViewModel(object : ChatGuideStore {
        override fun readProposalRaw(): String? = guidaChatPrefs.getString("proposal", null)
        override fun writeProposalRaw(raw: String) { guidaChatPrefs.edit().putString("proposal", raw).apply() }
        override fun readA11yRaw(): String? = guidaChatPrefs.getString("a11y", null)
        override fun writeA11yRaw(raw: String) { guidaChatPrefs.edit().putString("a11y", raw).apply() }
    })
}

fun createScreenshotQaViewModel(context: Context): ScreenshotQaViewModel {
    val screenshotQaPrefs = context.getSharedPreferences("evo4_screenshotqa", Context.MODE_PRIVATE)
    return ScreenshotQaViewModel(object : ScreenshotQaStore {
        override fun readToolRaw(): String? = screenshotQaPrefs.getString("tool", null)
        override fun writeToolRaw(raw: String) { screenshotQaPrefs.edit().putString("tool", raw).apply() }
        override fun readResultsRaw(): String? = screenshotQaPrefs.getString("results", null)
        override fun writeResultsRaw(raw: String) { screenshotQaPrefs.edit().putString("results", raw).apply() }
    })
}

fun createMasterFlowsViewModel(context: Context): MasterFlowsViewModel {
    val masterFlowsPrefs = context.getSharedPreferences("evo4_flussimaestro", Context.MODE_PRIVATE)
    return MasterFlowsViewModel(object : MasterFlowsStore {
        override fun readResultsRaw(): String? = masterFlowsPrefs.getString("results", null)
        override fun writeResultsRaw(raw: String) { masterFlowsPrefs.edit().putString("results", raw).apply() }
    })
}

fun createAcceptanceGatesViewModel(context: Context): AcceptanceGatesViewModel {
    val acceptanceGatesPrefs = context.getSharedPreferences("evo4_accettazione", Context.MODE_PRIVATE)
    return AcceptanceGatesViewModel(object : AcceptanceGatesStore {
        override fun readResultsRaw(): String? = acceptanceGatesPrefs.getString("results", null)
        override fun writeResultsRaw(raw: String) { acceptanceGatesPrefs.edit().putString("results", raw).apply() }
    })
}

fun createWidgetShortcutsViewModel(context: Context): WidgetShortcutsViewModel {
    val widgetPrefs = context.getSharedPreferences("evo4_widget", Context.MODE_PRIVATE)
    return WidgetShortcutsViewModel(object : WidgetShortcutsStore {
        override fun readDataRaw(): String? = widgetPrefs.getString("data", null)
        override fun writeDataRaw(raw: String) { widgetPrefs.edit().putString("data", raw).apply() }
        override fun readRoutesRaw(): String? = widgetPrefs.getString("routes", null)
        override fun writeRoutesRaw(raw: String) { widgetPrefs.edit().putString("routes", raw).apply() }
    }, object : it.evoluzione.evo4.ui.widget.WidgetFeedStore {
        override fun writeFedAtRaw(raw: String) { widgetPrefs.edit().putString("fed_at", raw).apply() }
    })
}

fun createChecklistEvidenceViewModel(context: Context): ChecklistEvidenceViewModel {
    val provePrefs = context.getSharedPreferences("evo4_prove", Context.MODE_PRIVATE)
    return ChecklistEvidenceViewModel(object : ChecklistEvidenceStore {
        override fun readEvidenceRaw(): String? = provePrefs.getString("evidence", null)
        override fun writeEvidenceRaw(raw: String) { provePrefs.edit().putString("evidence", raw).apply() }
    })
}

fun createDeviceTestReadinessViewModel(context: Context): DeviceTestReadinessViewModel {
    val provePrefs = context.getSharedPreferences("evo4_prove", Context.MODE_PRIVATE)
    return DeviceTestReadinessViewModel(object : DeviceTestReadinessStore {
        override fun readDeclaredRaw(): String? = provePrefs.getString("readiness", null)
        override fun writeDeclaredRaw(raw: String) { provePrefs.edit().putString("readiness", raw).apply() }
    }, object : ChecklistEvidenceStore {
        override fun readEvidenceRaw(): String? = provePrefs.getString("evidence", null)
        override fun writeEvidenceRaw(raw: String) { provePrefs.edit().putString("evidence", raw).apply() }
    })
}

fun createRemoteNoveltiesViewModel(context: Context): RemoteNoveltiesViewModel {
    val provePrefs = context.getSharedPreferences("evo4_prove", Context.MODE_PRIVATE)
    return RemoteNoveltiesViewModel(object : RemoteNoveltiesStore {
        override fun readVerifiedRaw(): String? = provePrefs.getString("remote_novelties", null)
        override fun writeVerifiedRaw(raw: String) { provePrefs.edit().putString("remote_novelties", raw).apply() }
    })
}

fun createMealCopyViewModel(context: Context): MealCopyViewModel {
    val mealCopyPrefs = context.getSharedPreferences("evo4_copiapasti", Context.MODE_PRIVATE)
    return MealCopyViewModel(object : MealTemplateStore {
        override fun readRaw(): String? = mealCopyPrefs.getString("templates", null)
        override fun writeRaw(raw: String) {
            mealCopyPrefs.edit().putString("templates", raw).apply()
        }
    })
}
