package it.yoghi.control

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.yoghi.control.core.AggiornamentiLogic
import it.yoghi.control.core.CaricamentoController
import it.yoghi.control.core.CoreLogic
import it.yoghi.control.core.DatiLetti
import it.yoghi.control.core.EsitoPassoSessione
import it.yoghi.control.core.Fascia
import it.yoghi.control.core.LineeLogic
import it.yoghi.control.core.ManifestoParser
import it.yoghi.control.core.NavigazioneSwipeLogic
import it.yoghi.control.core.PonteLogic
import it.yoghi.control.core.SaluteLogic
import it.yoghi.control.core.PresidiLogic
import it.yoghi.control.core.SediLogic
import it.yoghi.control.core.SintesiFasce
import it.yoghi.control.core.SessioneFlow
import it.yoghi.control.core.SessioneStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// YOGHI — struttura di navigazione (lotti L2b/L2/L4, costruzione in corso).
// Regole applicate:
// - Apertura = HOME-CRUSCOTTO (SPECIFICHE §8, direzione Nicola 09:44, forma approvata 09:47).
// - Barra a 5 voci SEMPRE SOTTO in TUTTE le schermate (mockup 53–57):
//   Home · Aggiorn. · Presidi · Sedi · Impostaz.; sviluppatore dentro Impostazioni.
// - Insets di sistema SEMPRE al contenitore radice (targetSdk 35+ edge-to-edge).
// - LED onesti: finché una fonte vera non è collegata, il LED è GRIGIO
//   («stato non ancora letto») — mai verde/rosso dipinti (SPECIFICHE §8, semantica R1).
// Base compilata in CI verde run #1 (L0, 10:22); le aggiunte successive
// (presentazione L2/L4) sono codice scritto, compilazione alla prossima build CI.


// L-LAYOUT (mockup approvati 53–57, Nicola 12:21 — specifica vincolante):
// palette tema scuro EVO, valori copiati dai mockup HTML di chat 4.
private val Sfondo = Color(0xFF0B0E13)
private val Scheda = Color(0xFF1B2331)
private val Bordo = Color(0xFF2A3549)
private val Barra = Color(0xFF141A24)
private val Testo = Color(0xFFD5DCE8)
private val TestoMuto = Color(0xFF8B98AD)
private val TestoChiaro = Color(0xFFC6CFDD)
private val BordoTenue = Color(0xFF1E2838)
private val Verde = Color(0xFF2FCE7E)
private val Ambra = Color(0xFFE8B54D)
private val Rosso = Color(0xFFE5484D)
private val GrigioLed = Color(0xFF5C6B82)
private val SchemaScuro = darkColorScheme(
    primary = Verde, onPrimary = Sfondo,
    background = Sfondo, onBackground = Testo,
    surface = Scheda, onSurface = Testo,
    surfaceVariant = Barra, outline = Bordo,
)

private enum class Schermata { HOME, REMOTE, AGGIORNAMENTI, PRESIDI, SEDI, SEDI_ELENCO, LINEE, APPROVAZIONI, TELEFONO_NUOVO, DETTAGLIO, IMPOSTAZIONI, SVILUPPATORE, ACCESSO, ESTERNO, SALUTE }


/** Versioni installate lette da PackageManager: packageName → versionCode (assente = non installata). */
private fun versioniInstallate(context: Context, packages: List<String>): Map<String, Long> =
    packages.mapNotNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0).longVersionCode }
            .getOrNull()?.let { pkg to it }
    }.toMap()

// L3 · Marcatore locale di auto-aggiornamento YOGHI (SPECIFICHE §2/§0-bis):
// prima dell'invio al ponte si salvano requestId + versionCode bersaglio;
// al primo avvio dopo la sostituzione l'esito si riconcilia dalla versione
// installata (verita) e il marcatore si cancella SOLO a esito mostrato.
// Stato ricostruibile: la sua perdita e coperta da versione + INSTALL_STATUS.
private const val PREFS_L3 = "yoghi_l3"
private const val PREFS_L3_REQUEST_ID = "auto_request_id"
private const val PREFS_L3_TARGET_VC = "auto_target_vc"

private fun salvaMarcatoreAuto(context: Context, richiesta: PonteLogic.RichiestaInstall) {
    context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE).edit()
        .putString(PREFS_L3_REQUEST_ID, richiesta.requestId)
        .putLong(PREFS_L3_TARGET_VC, richiesta.versionCodeAtteso)
        .apply()
}

/** Coppia (requestId, versionCode bersaglio) del marcatore, o null. */
private fun leggiMarcatoreAuto(context: Context): Pair<String, Long>? {
    val prefs = context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE)
    val id = prefs.getString(PREFS_L3_REQUEST_ID, null)?.takeIf { it.isNotBlank() } ?: return null
    if (!prefs.contains(PREFS_L3_TARGET_VC)) return null
    return id to prefs.getLong(PREFS_L3_TARGET_VC, 0L)
}

private fun cancellaMarcatoreAuto(context: Context) {
    context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE).edit()
        .remove(PREFS_L3_REQUEST_ID).remove(PREFS_L3_TARGET_VC).apply()
}

// L3-ESITO-RICONCILIAZIONE (finestra EVO 1196, 2026-12-31): registro delle
// richieste NON auto-riferite prese in carico dal ponte (STARTED). Il
// polling dura 120 s ma lo scarico dei file grandi (EVO ~141 MB) chiude
// l'esito DOPO il timeout: senza registro l'esito definitivo del ponte
// (es. FAILURE firme non coincidono) non arrivava mai in riga e restava il
// generico «Esito non ricevuto». Il registro sopravvive al riavvio e la
// riconciliazione lo chiude con l'esito correlato o con la versione.
// Stato ricostruibile (§0-bis): la sua perdita e coperta da installStatus.
private const val PREFS_L3_PENDENTI = "pendenti"

private fun salvaPendente(context: Context, richiesta: PonteLogic.RichiestaInstall) {
    val prefs = context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE)
    val voce = "${richiesta.packageName}|${richiesta.requestId}|${richiesta.versionCodeAtteso}"
    val altre = leggiPendenti(context).filter { it.first != richiesta.packageName }
        .joinToString(";") { "${it.first}|${it.second}|${it.third}" }
    prefs.edit().putString(PREFS_L3_PENDENTI, listOf(altre, voce).filter { it.isNotBlank() }.joinToString(";")).apply()
}

/** Triple (packageName, requestId, versionCodeAtteso) delle richieste in volo. */
private fun leggiPendenti(context: Context): List<Triple<String, String, Long>> {
    val grezzo = context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE)
        .getString(PREFS_L3_PENDENTI, null)?.takeIf { it.isNotBlank() } ?: return emptyList()
    return grezzo.split(";").mapNotNull { voce ->
        val parti = voce.split("|")
        if (parti.size != 3) null
        else parti[2].toLongOrNull()?.let { Triple(parti[0], parti[1], it) }
    }
}

private fun cancellaPendente(context: Context, packageName: String) {
    val prefs = context.getSharedPreferences(PREFS_L3, Context.MODE_PRIVATE)
    val restanti = leggiPendenti(context).filter { it.first != packageName }
    prefs.edit().putString(
        PREFS_L3_PENDENTI,
        restanti.joinToString(";") { "${it.first}|${it.second}|${it.third}" }
    ).apply()
}

class MainActivity : ComponentActivity() {

    companion object {
        // L-NOTIF passo (d): extra del tap sulla notifica, consumato
        // da YoghiApp (atterraggio sulla sezione giusta, §11).
        const val EXTRA_SEZIONE = "it.yoghi.control.SEZIONE"
        const val EXTRA_SEZIONE_AGGIORNAMENTI = "aggiornamenti"
        const val EXTRA_SEZIONE_PRESIDI = "presidi"
    }

    // L-NOTIF passo (d): sezione chiesta dal tap su una notifica.
    // Stato osservabile di Compose: onNewIntent lo aggiorna e YoghiApp
    // atterra sulla sezione, poi lo consuma (niente ri-atterraggi).
    private var sezioneRichiesta by mutableStateOf<String?>(null)

    // L-NOTIF passo (d): permesso runtime POST_NOTIFICATIONS (Android 13+).
    // Senza, il giro gira ma le notifiche non si vedono: si chiede una
    // volta all'avvio; un rifiuto non viene ri-sollecitato a ogni apertura.
    private val richiediPermessoNotifiche = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* esito non bloccante: senza permesso semplicemente non si notifica */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sezioneRichiesta = intent?.getStringExtra(EXTRA_SEZIONE)
        // L-NOTIF passo (b): arma il giro notifiche periodico (~15 min,
        // KEEP — le riaperture non lo spostano né lo duplicano, §11).
        it.yoghi.control.notif.NotifWorker.arma(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            richiediPermessoNotifiche.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = SchemaScuro) {
                Surface(modifier = Modifier.fillMaxSize(), color = Sfondo) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        YoghiApp(
                            sezioneRichiesta = sezioneRichiesta,
                            onSezioneConsumata = { sezioneRichiesta = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sezioneRichiesta = intent.getStringExtra(EXTRA_SEZIONE)
    }
}

@Composable
private fun YoghiApp(
    sezioneRichiesta: String? = null,
    onSezioneConsumata: () -> Unit = {},
) {
    var schermata by remember { mutableStateOf(Schermata.HOME) }
    // Sedi a gruppi (mockup 58-59): gruppo aperto nella sua schermata dedicata.
    var gruppoSedi by remember { mutableStateOf<String?>(null) }
    // L-TAP-DETTAGLIO: scheda aperta da una singola voce + sua origine.
    var dettaglioAperto by remember { mutableStateOf<it.yoghi.control.core.DettaglioLogic.Dettaglio?>(null) }
    var origineDettaglio by remember { mutableStateOf(Schermata.HOME) }
    // L-NOTIF passo (d): consumo del deep link da notifica — tap su
    // «Aggiornamenti disponibili» → Aggiornamenti; tap su allarme/rientro
    // → Presidi (§11). Consumato subito: rotazioni/ricomposizioni non
    // devono ri-forzare la sezione.
    LaunchedEffect(sezioneRichiesta) {
        when (sezioneRichiesta) {
            MainActivity.EXTRA_SEZIONE_AGGIORNAMENTI -> schermata = Schermata.AGGIORNAMENTI
            MainActivity.EXTRA_SEZIONE_PRESIDI -> schermata = Schermata.PRESIDI
            null -> Unit
            else -> Unit
        }
        if (sezioneRichiesta != null) onSezioneConsumata()
    }
    // L1 collegato (giro 11:11): sessione propria YOGHI → trasporto → parser → UI.
    val context = LocalContext.current
    val controller = remember { CaricamentoController(SessioneStore(context)) }
    val scope = rememberCoroutineScope()
    var dati by remember { mutableStateOf<DatiLetti?>(null) }
    var caricamento by remember { mutableStateOf(false) }
    var testoAccesso by remember { mutableStateOf<String?>(null) }
    // L3 · Stato UI del ponte (SPECIFICHE §2/§4): Remote e seriale, quindi
    // UNA sola installazione attiva alla volta; i testi per riga restano
    // finche la riga non viene ri-letta dal manifesto. Mai «Aggiornato»
    // prima dell'esito correlato dal requestId (PonteLogic.testoEsito).
    val ponteClient = remember { it.yoghi.control.bridge.PonteRemoteClient(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { ponteClient.chiudi() } }
    var installazioneAttiva by remember { mutableStateOf<PonteLogic.RichiestaInstall?>(null) }
    var testiInstallazione by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // Caso Remote auto-aggiornato: l'esecutore non puo leggere il proprio
    // esito — chiusura derivata dalla versione installata (dichiarata).
    var richiestaRemote by remember { mutableStateOf<PonteLogic.RichiestaInstall?>(null) }

    fun impostaTestoInstallazione(packageName: String, testo: String) {
        testiInstallazione = testiInstallazione + (packageName to testo)
    }

    // Definita PRIMA degli usi L3: il polling esito (sotto) la chiama —
    // una funzione locale Kotlin deve essere dichiarata prima dell'uso
    // (CI run 52843011242: Unresolved reference 'ricarica' alla riga del polling).
    fun ricarica() {
        if (caricamento) return
        caricamento = true
        scope.launch {
            val nuovi = withContext(Dispatchers.IO) { controller.carica(System.currentTimeMillis()) }
            // L-SEDI-VUOTO (difesa app, finestra 0.12): una sezione sedi
            // gia popolata NON viene mai sostituita da una vuota sulla
            // stessa lettura riuscita — si conservano le ultime righe
            // buone e la sezione dichiara la sostituzione (S9: nessun
            // vuoto muto). Il vuoto resta valido solo come primo stato.
            val precedenti = dati
            dati = if (
                nuovi.sedi != null && nuovi.sedi.isEmpty() &&
                precedenti?.sedi?.isNotEmpty() == true
            ) {
                nuovi.copy(sedi = precedenti.sedi, sediVuoteSostituite = true)
            } else {
                nuovi
            }
            caricamento = false
        }
    }
    LaunchedEffect(Unit) { ricarica() }

    // L3 · Tap «Aggiorna»: bind -> INSTALL (solo da offerta valida, gia
    // filtrata da PonteLogic.richiesta). Ponte assente = stato distinto.
    fun avviaInstallazione(riga: AggiornamentiLogic.RigaAggiornamento) {
        if (installazioneAttiva != null) return
        val richiesta = PonteLogic.richiesta(riga) ?: return
        // Caso auto-riferito: marcatore PRIMA dell'invio (SPECIFICHE §2).
        if (richiesta.packageName == context.packageName) {
            salvaMarcatoreAuto(context, richiesta)
        }
        impostaTestoInstallazione(richiesta.packageName, "Collego al ponte…")
        scope.launch {
            val connesso = withContext(Dispatchers.IO) { ponteClient.connetti() }
            if (!connesso) {
                impostaTestoInstallazione(
                    richiesta.packageName,
                    "Ponte non disponibile — Yoghi Remote non raggiungibile"
                )
                if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
                return@launch
            }
            val risposta = withContext(Dispatchers.IO) {
                ponteClient.install(
                    richiesta.url, richiesta.sha256, richiesta.packageName,
                    richiesta.versionCodeAtteso, richiesta.requestId,
                )
            }
            when (PonteLogic.presaInCarico(risposta)) {
                PonteLogic.PresaInCarico.STARTED -> {
                    // L3-ESITO-RICONCILIAZIONE: ogni presa in carico non
                    // auto-riferita entra nel registro pendenti.
                    if (richiesta.packageName != context.packageName) {
                        salvaPendente(context, richiesta)
                    }
                    if (richiesta.packageName == it.yoghi.control.bridge.PonteRemoteClient.REMOTE_PACKAGE) {
                        richiestaRemote = richiesta
                        impostaTestoInstallazione(
                            richiesta.packageName,
                            "Avviato — esito non leggibile dall'esecutore"
                        )
                    } else {
                        installazioneAttiva = richiesta
                        impostaTestoInstallazione(richiesta.packageName, "Installo…")
                    }
                }
                PonteLogic.PresaInCarico.BUSY ->
                    impostaTestoInstallazione(
                        richiesta.packageName,
                        "In coda · Remote sta installando un'altra app"
                    )
                PonteLogic.PresaInCarico.INVALID -> {
                    impostaTestoInstallazione(
                        richiesta.packageName,
                        "Richiesta non valida per il ponte — non installata"
                    )
                    if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
                }
                PonteLogic.PresaInCarico.IGNOTA -> {
                    impostaTestoInstallazione(
                        richiesta.packageName,
                        "Presa in carico non confermata dal ponte"
                    )
                    if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
                }
            }
        }
    }

    // L3 · Polling esito: SOLO installStatus correlato chiude la riga;
    // timeout dichiarato 120 s -> «esito non ricevuto» (SPECIFICHE §4).
    LaunchedEffect(installazioneAttiva) {
        val richiesta = installazioneAttiva ?: return@LaunchedEffect
        val inizioMs = System.currentTimeMillis()
        var poll = 0
        while (System.currentTimeMillis() - inizioMs < 120_000) {
            delay(3_000)
            poll++
            val json = withContext(Dispatchers.IO) { ponteClient.installStatus() }
            val stato = PonteLogic.statoInstall(json)
            // L3-AVVIO-FANTASMA (micro-finestra punto 1, 2026-12-31): uno
            // STARTED senza seguito — dopo ~12 s lo stato del ponte non
            // mostra traccia del nostro requestId e non e occupato: la
            // richiesta non e in carico, inutile attendere i 120 s e
            // rendere il generico «esito non ricevuto».
            if (poll >= 4 && stato != null && stato.requestId != richiesta.requestId && !stato.busy) {
                impostaTestoInstallazione(
                    richiesta.packageName,
                    "Il ponte non ha in carico la richiesta — non installata"
                )
                if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
                installazioneAttiva = null
                return@LaunchedEffect
            }
            val testo = PonteLogic.testoEsito(stato, richiesta)
            if (testo != null) {
                impostaTestoInstallazione(richiesta.packageName, testo)
                cancellaPendente(context, richiesta.packageName)
                // L3-FIX-RESA: l'esito specifico correlato e definitivo —
                // il marcatore si cancella QUI, prima di ricarica(), cosi
                // la riconciliazione su dati non lo sovrascrive col testo
                // generico ricalcolato dalla versione (rilievo chat 6,
                // finestra interop 2026-12-31 06:04: resa SHA_MISMATCH
                // persa). Il marcatore resta vivo solo se l'app muore
                // prima dell'esito: allora la riconciliazione serve.
                if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
                installazioneAttiva = null
                ricarica()
                return@LaunchedEffect
            }
        }
        impostaTestoInstallazione(
            richiesta.packageName,
            "Esito non ricevuto — verifica la versione installata"
        )
        if (richiesta.packageName == context.packageName) cancellaMarcatoreAuto(context)
        // L3-ESITO-RICONCILIAZIONE: il pendente NON si cancella al timeout:
        // se il ponte chiude l'esito dopo (file grandi), la riconciliazione
        // al prossimo avvio/ricarica lo rende in riga al posto del generico.
        installazioneAttiva = null
    }

    // L3 · Riconciliazione al primo avvio: marcatore di auto-aggiornamento
    // -> atterraggio su Aggiornamenti ed esito dalla versione installata;
    // richiesta Remote pendente -> chiusura derivata dalla versione.
    LaunchedEffect(dati) {
        if (dati == null) return@LaunchedEffect
        // L3-FIX-RESA: mentre il polling dell'auto-aggiornamento e in
        // corso, la riconciliazione NON tocca il marcatore: un ricarico
        // intermedio dei dati non deve chiuderlo in anticipo col testo
        // generico (lo chiude il ramo esito, o il primo avvio vero).
        val autoInCorso = installazioneAttiva?.packageName == context.packageName
        if (!autoInCorso) leggiMarcatoreAuto(context)?.let { (_, targetVc) ->
            val installataVc = versioniInstallate(context, listOf(context.packageName))[context.packageName]
            impostaTestoInstallazione(
                context.packageName,
                if (installataVc != null && installataVc >= targetVc) {
                    "Aggiornato ✓"
                } else {
                    "Aggiornamento non completato — versione ancora precedente o esito non registrato"
                }
            )
            cancellaMarcatoreAuto(context)
            schermata = Schermata.AGGIORNAMENTI
        }
        // L3-ESITO-RICONCILIAZIONE: chiude i pendenti non auto-riferiti
        // con l'esito correlato del ponte (letto una volta) o, in sua
        // assenza, con la versione installata raggiunta.
        val pendenti = leggiPendenti(context)
        if (pendenti.isNotEmpty() && installazioneAttiva == null) {
            val jsonStato = withContext(Dispatchers.IO) { ponteClient.installStatus() }
            val statoPonte = PonteLogic.statoInstall(jsonStato)
            for ((pkg, reqId, targetVc) in pendenti) {
                if (pkg == context.packageName) continue
                val richiestaFittizia = PonteLogic.RichiestaInstall(
                    url = "", sha256 = "", packageName = pkg,
                    versionCodeAtteso = targetVc, requestId = reqId,
                )
                val testoEsito = PonteLogic.testoEsito(statoPonte, richiestaFittizia)
                if (testoEsito != null) {
                    impostaTestoInstallazione(pkg, testoEsito)
                    cancellaPendente(context, pkg)
                    if (richiestaRemote?.requestId == reqId) richiestaRemote = null
                } else {
                    val vcInstallata = versioniInstallate(context, listOf(pkg))[pkg]
                    if (vcInstallata != null && vcInstallata >= targetVc) {
                        impostaTestoInstallazione(pkg, "Aggiornato ✓")
                        cancellaPendente(context, pkg)
                        if (richiestaRemote?.requestId == reqId) richiestaRemote = null
                    }
                }
            }
        }
        richiestaRemote?.let { richiesta ->
            val installataVc = versioniInstallate(
                context, listOf(it.yoghi.control.bridge.PonteRemoteClient.REMOTE_PACKAGE)
            )[it.yoghi.control.bridge.PonteRemoteClient.REMOTE_PACKAGE]
            if (installataVc != null && installataVc >= richiesta.versionCodeAtteso) {
                impostaTestoInstallazione(
                    richiesta.packageName,
                    "Aggiornato — esito derivato dalla versione installata, non registrato da Remote"
                )
                richiestaRemote = null
            }
        }
    }


    val nowMs = System.currentTimeMillis()
    val righeAggiornamenti = remember(dati) {
        // L-FIX5.2: senza manifesto le righe di ripiego di fabbrica compaiono
        // comunque, dichiarate non verificate dal canale — mai sezione vuota.
        dati?.manifesto?.let { mf ->
            AggiornamentiLogic.righeDaManifesto(
                mf,
                versioniInstallate(context, mf.apps.map { it.packageName }),
                nowMs,
            )
        } ?: AggiornamentiLogic.righeRipiego(
            versioniInstallate(context, ManifestoParser.registroRipiego().map { it.packageName })
        )
    }
    val manifestoFresco = dati?.manifesto?.let {
        CoreLogic.cachePuoDichiarareAggiornato(it.generatedAtEpochMs, nowMs)
    } ?: false
    // L-LINEE (S12): righe della schermata Linee, stato derivato in app.
    val righeLinee = remember(dati) {
        dati?.linee?.let { LineeLogic.righe(it, nowMs) } ?: emptyList()
    }
    val righePresidi = remember(dati) {
        dati?.presidi?.let { PresidiLogic.righe(it, nowMs) } ?: emptyList()
    }
    val righeSedi = remember(dati) {
        dati?.sedi?.let { SediLogic.righe(it, nowMs) } ?: emptyList()
    }
    // L-AIEXT: righe del gruppo «AI esterne» (stesso tipo RigaSede per
    // riusare elenco e componente approvati). LED dallo stato sonda:
    // attivo=VERDE, non attivo=ROSSO, non dichiarato=GRIGIO. Il dettaglio
    // dice ultimo controllo e richieste svolte 24 h, dai campi della riga.
    // L-ESTERNO: sintesi del quadrone Home calcolata qui (fuori dalle
    // lambda della chiamata, dove `it` coprirebbe il percorso).
    val sintesiEsterno = remember(dati) {
        dati?.aiEsterne?.let { l -> it.yoghi.control.core.EsternoLogic.sintesiMotori(l) }
    }
    // L-SALUTE: sintesi della dashboard di salute (mockup 83) — fuori
    // dalle lambda per la stessa ragione di sintesiEsterno.
    val sintesiSalute = remember(dati) {
        it.yoghi.control.core.SaluteLogic.sintesi(
            dati?.linee?.let { _ -> righeLinee },
            dati?.presidi,
            dati?.aiEsterne,
            dati?.approvazioniInAttesa?.size,
        )
    }
    val problemiSalute = remember(dati) {
        it.yoghi.control.core.SaluteLogic.problemi(righeLinee, dati?.presidi, dati?.aiEsterne)
    }
    val righeAi = remember(dati) {
        dati?.aiEsterne?.map { a ->
            SediLogic.RigaSede(
                sede = a.nome,
                kind = "ai",
                // Contratto «debole» (2026-12-31): lo stato del canale
                // guida il LED — libero verde, debole AMBRA, caduto
                // rosso, non pubblicato grigio.
                fascia = when (a.stato) {
                    "libero" -> Fascia.VERDE
                    "debole", "saturo" -> Fascia.AMBRA
                    "caduto" -> Fascia.ROSSO
                    else -> when (a.attivo) {
                        true -> Fascia.VERDE
                        false -> Fascia.ROSSO
                        null -> Fascia.GRIGIO
                    }
                },
                lastEvidenceAtEpochMs = a.ultimoControlloAtEpochMs,
                fonte = "sonda ponte",
                esito = buildString {
                    if (a.stato == "debole") append("debole all'ultimo controllo · ")
                    if (a.stato == "saturo") append("saturo all'ultimo controllo · ")
                    if (a.classe == "pesante") append("motore pesante · ")
                    append(
                        if (a.attivo == null) "stato non ancora pubblicato"
                        else "ultimo controllo ${oraEvidenza(a.ultimoControlloAtEpochMs)}"
                    )
                    append(" · ${a.richieste24hOk} richieste nelle 24 h")
                    if (a.richieste24hFail > 0) append(" · ${a.richieste24hFail} fallite")
                },
                canaleFermo = false,
            )
        } ?: emptyList()
    }
    // L7: sondaggio ogni 30 s SOLO con la sezione Sedi aperta in primo piano
    // (SPECIFICHE §10) — l'effetto muore quando si lascia la schermata.
    // L-PRESIDI-RETRY (collaudo YOGHI-7, chat 6, 19:06): stessa ri-prova
    // anche per Presidi — prima esisteva SOLO la lettura all'avvio e una
    // prima lettura fallita/vuota (rete in transizione) lasciava la
    // schermata vuota fino al riavvio dell'app. In più, finché i presidi
    // non sono MAI stati letti (e non serve un nuovo accesso) la riprova
    // parte da qualunque schermata: il recupero non dipende da dove si è.
    // Gli errori di rete non entrano nella cache del repository, quindi
    // la riprova può riuscire; le risposte HTTP restano riusabili ~30 s.
    LaunchedEffect(schermata, dati?.presidi, dati?.serveAccesso) {
        val presidiMaiLetti = dati != null && dati?.presidi == null && dati?.serveAccesso != true
        // L-CONTRATTO-LETTURA (R8, lettura strutturale chat 7): il
        // contratto di lettura e UNICO per tutte le sezioni — cache con
        // eta dichiarata, riprova periodica, ripiego onesto. La rilettura
        // ogni 30 s vale su OGNI sezione della barra (Home, Aggiornamenti,
        // Presidi, Sedi, Impostazioni) e sull'elenco Sedi, non piu solo
        // su Sedi/Presidi: la robustezza non e per-sezione (SPECIFICHE
        // §15). Le schermate interne (Remote, Sviluppatore, Accesso)
        // restano fuori: non sono sezioni di lettura.
        val sezioniLettura = schermata == Schermata.HOME ||
            schermata == Schermata.AGGIORNAMENTI ||
            schermata == Schermata.PRESIDI ||
            schermata == Schermata.SEDI ||
            schermata == Schermata.SEDI_ELENCO ||
            schermata == Schermata.IMPOSTAZIONI
        if (sezioniLettura || presidiMaiLetti) {
            while (true) {
                delay(30_000)
                ricarica()
            }
        }
    }
    // L-SWIPE (Nicola 16:36, semantica scheda 38 EVO): le sezioni della
    // barra, in ordine — lo swipe cambia SOLO tra queste cinque; le
    // schermate interne (Remote, elenco Sedi, Sviluppatore, Accesso)
    // non sono sezioni e il gesto lì non è attivo.
    val sezioniBarra = listOf(
        Schermata.HOME,
        Schermata.AGGIORNAMENTI,
        Schermata.PRESIDI,
        Schermata.SEDI,
        Schermata.IMPOSTAZIONI,
    )
    fun vaiSwipe(versoSinistra: Boolean) {
        val indice = sezioniBarra.indexOf(schermata)
        NavigazioneSwipeLogic.destinazione(indice, sezioniBarra.size, versoSinistra)
            ?.let { schermata = sezioniBarra[it] }
    }
    Scaffold(
        containerColor = Sfondo,
        bottomBar = {
            // Barra a 5 voci (mockup 53–57): Home · Aggiorn. · Presidi · Sedi · Impostaz.
            // Etichette corte in barra, titoli pieni nelle schermate. Sviluppatore NON
            // occupa un posto in barra: vive dentro Impostazioni (mockup 57).
            Row(
                modifier = Modifier.fillMaxWidth().background(Barra)
                    .border(width = 1.dp, color = Bordo),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VoceBarra("🐻", "Home", schermata == Schermata.HOME, Modifier.weight(1f)) { schermata = Schermata.HOME }
                VoceBarra("⬆", "Aggiorn.", schermata == Schermata.AGGIORNAMENTI, Modifier.weight(1f)) { schermata = Schermata.AGGIORNAMENTI }
                VoceBarra("🛡", "Presidi", schermata == Schermata.PRESIDI, Modifier.weight(1f)) { schermata = Schermata.PRESIDI }
                VoceBarra("💬", "Sedi", schermata == Schermata.SEDI, Modifier.weight(1f)) { schermata = Schermata.SEDI }
                // L-RIF.1 (chat 4, YOGHI-4): «Impostaz.» era troncata al bordo
                // destro — etichetta accorciata a «Impost.» (titolo pieno resta
                // nella schermata) e label su una riga sola in VoceBarra.
                VoceBarra("⚙", "Impost.", schermata == Schermata.IMPOSTAZIONI, Modifier.weight(1f)) { schermata = Schermata.IMPOSTAZIONI }
            }
        }
    ) { padding ->
        // F1 (finestra vc50, 2027-01-02): il contenitore era una Column
        // e le schermate interne con verticalScroll venivano misurate
        // ad altezza infinita: lo scorrimento non si attivava MAI e il
        // contenuto oltre il bordo veniva tagliato in silenzio (tasto
        // «Aggiorna» irraggiungibile a offerta viva). Box a tutto
        // schermo: ogni schermata riceve l'altezza vera del visibile.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp)
                // L-SWIPE: rilevatore di SOLO trascinamento orizzontale
                // (detectHorizontalDragGestures entra dopo lo slop
                // orizzontale: gli scroll verticali degli elenchi non
                // vengono rubati). Gesto attivo solo sulle 5 sezioni
                // della barra; destinazione a fine gesto, con soglia —
                // ai bordi NavigazioneSwipeLogic restituisce null e
                // non succede nulla (niente wraparound). La barra sotto
                // resta allineata perché legge la stessa `schermata`.
                .pointerInput(schermata) {
                    if (schermata !in sezioniBarra) return@pointerInput
                    val sogliaPx = NavigazioneSwipeLogic.SOGLIA_DP.dp.toPx()
                    var totalePx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { totalePx = 0f },
                        onDragCancel = { totalePx = 0f },
                        onDragEnd = {
                            if (NavigazioneSwipeLogic.superaSoglia(totalePx, sogliaPx)) {
                                vaiSwipe(versoSinistra = totalePx < 0f)
                            }
                            totalePx = 0f
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            totalePx += dragAmount
                            change.consume()
                        },
                    )
                }
        ) {
            when (schermata) {
                Schermata.HOME -> HomeCruscotto(
                    onOpen = { schermata = it },
                    fasciaAggiornamenti = when {
                        dati?.manifesto == null -> Fascia.GRIGIO
                        righeAggiornamenti.any {
                            it.stato == CoreLogic.StatoAggiornamento.DISPONIBILE
                        } -> Fascia.AMBRA
                        manifestoFresco -> Fascia.VERDE
                        else -> Fascia.GRIGIO
                    },
                    testoAggiornamenti = when {
                        caricamento && dati == null -> "Lettura in corso…"
                        dati?.manifesto == null -> dati?.testoAggiornamenti ?: "Stato non ancora letto"
                        else -> AggiornamentiLogic.testoSintesi(
                            AggiornamentiLogic.sintesi(righeAggiornamenti, manifestoFresco)
                        )
                    },
                    fasciaPresidi = PresidiLogic.fasciaHome(righePresidi),
                    testoPresidi = when {
                        dati?.presidi == null -> dati?.testoPresidi ?: "Stato non ancora letto"
                        else -> PresidiLogic.testoSintesi(
                            PresidiLogic.sintesi(
                                righePresidi,
                                dati?.presidiRegistroPresente ?: false,
                                dati?.presidiSintesiFasce,
                            )
                        )
                    },
                    fasciaSedi = SediLogic.fasciaHome(righeSedi),
                    fasciaLinee = LineeLogic.fasciaHome(righeLinee),
                    testoLinee = when {
                        dati?.linee == null -> "Stato non ancora letto"
                        else -> LineeLogic.testoSintesi(righeLinee)
                    },
                    fasciaSalute = sintesiSalute.fascia,
                    testoSalute = if (sintesiSalute.fascia == Fascia.VERDE) sintesiSalute.dettaglio
                        else "${sintesiSalute.titolo} · ${sintesiSalute.dettaglio}",
                    fasciaEsterno = sintesiEsterno?.first ?: Fascia.GRIGIO,
                    testoEsterno = when {
                        dati == null -> "Stato non ancora letto"
                        dati?.aiEsterne == null -> "Lettura non riuscita"
                        else -> sintesiEsterno?.second ?: "Lettura non riuscita"
                    },
                    fasciaApprovazioni = when {
                        dati?.approvazioniInAttesa == null -> Fascia.GRIGIO
                        dati?.approvazioniInAttesa?.isNotEmpty() == true -> Fascia.AMBRA
                        else -> Fascia.VERDE
                    },
                    testoApprovazioni = when {
                        dati == null -> "Stato non ancora letto"
                        dati?.approvazioniInAttesa == null -> "Lettura non riuscita"
                        dati?.approvazioniInAttesa?.isEmpty() == true -> "Niente in attesa: tutto deciso"
                        else -> "${dati?.approvazioniInAttesa?.size} in attesa della tua parola"
                    },
                    testoSedi = when {
                        dati?.sedi == null -> dati?.testoSedi ?: "Stato non ancora letto"
                        else -> SediLogic.testoSintesi(righeSedi)
                    },
                    serveAccesso = dati?.serveAccesso == true,
                    onAccesso = { schermata = Schermata.ACCESSO },
                    lettoAtEpochMs = dati?.lettoAtEpochMs?.takeIf { it > 0L },
                )
                Schermata.REMOTE -> TestoFonteNonCollegata(
                    "Yoghi Remote",
                    "Stato da /presidi (Guardia: ultimo contatto e fascia) finché il canale locale L-EXT4 non è consegnato; schermata completa a canale presente (SPECIFICHE §8)."
                )
                Schermata.AGGIORNAMENTI -> SchermataAggiornamenti(
                    onApriDettaglio = { riga ->
                        dettaglioAperto = it.yoghi.control.core.DettaglioLogic.perApp(riga)
                        origineDettaglio = Schermata.AGGIORNAMENTI
                        schermata = Schermata.DETTAGLIO
                    },
                    righe = righeAggiornamenti,
                    manifestoFresco = manifestoFresco,
                    testoLettura = dati?.testoAggiornamenti ?: "Lettura non ancora eseguita",
                    ultimoControlloMs = dati?.manifesto?.generatedAtEpochMs?.takeIf { it > 0L },
                    testiInstallazione = testiInstallazione,
                    pacchettoInInstallazione = installazioneAttiva?.packageName,
                    onAggiorna = { riga -> avviaInstallazione(riga) },
                )
                Schermata.PRESIDI -> SchermataPresidi(
                    onApriDettaglio = { riga ->
                        dati?.presidi?.firstOrNull { it.titolo == riga.titolo }?.let { presidio ->
                            dettaglioAperto = it.yoghi.control.core.DettaglioLogic.perPresidio(presidio)
                            origineDettaglio = Schermata.PRESIDI
                            schermata = Schermata.DETTAGLIO
                        }
                    },
                    righe = righePresidi,
                    testoLettura = dati?.testoPresidi ?: "Lettura non ancora eseguita",
                    registroPresente = dati?.presidiRegistroPresente ?: false,
                    sintesiFasce = dati?.presidiSintesiFasce,
                    lettoAtEpochMs = dati?.lettoAtEpochMs ?: 0L,
                )
                Schermata.SEDI -> SchermataSedi(
                    righe = righeSedi,
                    testoLettura = dati?.testoSedi ?: "Lettura non ancora eseguita",
                    onApriGruppo = { gruppo ->
                        gruppoSedi = gruppo
                        schermata = Schermata.SEDI_ELENCO
                    },
                    lettoAtEpochMs = dati?.lettoAtEpochMs ?: 0L,
                    sediVuoteSostituite = dati?.sediVuoteSostituite ?: false,
                    righeAi = righeAi,
                    aiPresenti = dati?.aiEsterne != null,
                )
                Schermata.DETTAGLIO -> SchermataDettaglio(
                    dettaglio = dettaglioAperto,
                    nomeOrigine = when (origineDettaglio) {
                        Schermata.AGGIORNAMENTI -> "Aggiornamenti"
                        Schermata.PRESIDI -> "Presidi"
                        Schermata.SEDI, Schermata.SEDI_ELENCO -> "Sedi"
                        Schermata.LINEE -> "Linee"
                        Schermata.ESTERNO -> "Esterno"
                        Schermata.APPROVAZIONI -> "Approvazioni"
                        Schermata.TELEFONO_NUOVO -> "Telefono nuovo"
                        else -> "Home"
                    },
                    onIndietro = { schermata = origineDettaglio },
                )
                Schermata.LINEE -> SchermataLinee(
                    righe = righeLinee,
                    presenti = dati?.linee != null,
                    lettoAtEpochMs = dati?.lettoAtEpochMs ?: 0L,
                    onApriDettaglio = { riga ->
                        dati?.linee?.firstOrNull { it.nome == riga.nome }?.let { linea ->
                            dettaglioAperto = it.yoghi.control.core.DettaglioLogic.perLinea(linea)
                            origineDettaglio = Schermata.LINEE
                            schermata = Schermata.DETTAGLIO
                        }
                    },
                )
                Schermata.SALUTE -> {
                    // Regola di Nicola: niente scorrimento, si
                    // rimpiccioliscono i caratteri. Scala locale 0,86
                    // solo per questa schermata (finestra vc50: con le
                    // righe «di cui» la riga Generatore cadeva fuori;
                    // vc51 a 0,90: tutto dentro ma dettaglio Generatore
                    // senza margine in foto — 0,86 dà la riga di respiro).
                    val densitaSalute = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(
                            densitaSalute.density, densitaSalute.fontScale * 0.86f,
                        ),
                    ) {
                        SchermataSalute(
                    contatori = dati?.contatori,
                    sintesi = sintesiSalute,
                    problemi = problemiSalute,
                    righeLineeSalute = righeLinee,
                    lineePresenti = dati?.linee != null,
                    motori = dati?.aiEsterne,
                    generatore = dati?.generatore,
                    approvazioniInAttesa = dati?.approvazioniInAttesa,
                            lettoAtEpochMs = dati?.lettoAtEpochMs ?: 0L,
                            onOpen = { schermata = it },
                        )
                    }
                }
                Schermata.ESTERNO -> SchermataEsterno(
                    motori = dati?.aiEsterne,
                    generatore = dati?.generatore,
                    lettoAtEpochMs = dati?.lettoAtEpochMs ?: 0L,
                )
                Schermata.APPROVAZIONI -> SchermataApprovazioni(
                    inAttesa = dati?.approvazioniInAttesa ?: emptyList(),
                    recenti = dati?.approvazioniRecenti ?: emptyList(),
                    presenti = dati?.approvazioniInAttesa != null,
                    onDecisione = { id, esito, fine ->
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                controller.decidiApprovazione(id, esito)
                            }
                            if (ok) ricarica()
                            fine(ok)
                        }
                    },
                )
                Schermata.TELEFONO_NUOVO -> SchermataTelefonoNuovo(dati = dati)
                Schermata.SEDI_ELENCO -> SchermataSediElenco(
                    nomeGruppo = gruppoSedi ?: "Chat",
                    righe = if (gruppoSedi == "AI esterne") righeAi else righeSedi.filter {
                        if (gruppoSedi == "Chat") it.kind == "chat" else it.kind != "chat"
                    },
                    onIndietro = { schermata = Schermata.SEDI },
                    onApriDettaglio = { riga ->
                        dettaglioAperto = if (riga.kind == "ai") {
                            dati?.aiEsterne?.firstOrNull { it.nome == riga.sede }
                                ?.let { ai -> it.yoghi.control.core.DettaglioLogic.perAi(ai) }
                        } else {
                            dati?.sedi?.firstOrNull { it.sede == riga.sede }
                                ?.let { sede -> it.yoghi.control.core.DettaglioLogic.perSede(sede) }
                        }
                        if (dettaglioAperto != null) {
                            origineDettaglio = Schermata.SEDI_ELENCO
                            schermata = Schermata.DETTAGLIO
                        }
                    },
                )
                Schermata.IMPOSTAZIONI -> SchermataImpostazioni(
                    onSviluppatore = { schermata = Schermata.SVILUPPATORE },
                )
                Schermata.SVILUPPATORE -> SchermataSviluppatore(
                    istantanea = it.yoghi.control.core.DevLogic.Istantanea(
                        // Versione dal PackageManager (come in
                        // Impostazioni): BuildConfig non e generata in
                        // questo progetto (CI run 52920922479, unresolved).
                        appVersione = runCatching {
                            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                            "${pi.versionName ?: "?"} (${pi.longVersionCode})"
                        }.getOrDefault("non leggibile"),
                        generataAtEpochMs = System.currentTimeMillis(),
                        manifesto = dati?.manifesto,
                        presidi = dati?.presidi,
                        sedi = dati?.sedi,
                        presidiRegistroPresente = dati?.presidiRegistroPresente ?: false,
                        sintesiFasce = dati?.presidiSintesiFasce,
                        testoAggiornamenti = dati?.testoAggiornamenti ?: "Lettura non ancora eseguita",
                        testoPresidi = dati?.testoPresidi ?: "Lettura non ancora eseguita",
                        testoSedi = dati?.testoSedi ?: "Lettura non ancora eseguita",
                        sblocchi = leggiRegistroSblocchi(context),
                        editoreSediAtEpochMs = dati?.sedi?.firstOrNull { it.kind == "editore" }?.lastEvidenceAtEpochMs,
                        editoreAiAtEpochMs = dati?.aiEsterne?.mapNotNull { it.ultimoControlloAtEpochMs }?.maxOrNull(),
                        lineeAggiornateAtEpochMs = dati?.linee?.mapNotNull { it.aggiornatoAtEpochMs }?.maxOrNull(),
                        ultimoEsitoPonte = testiInstallazione["it.yoghi.control"],
                        contatori = dati?.contatori,
                        generatore = dati?.generatore,
                    ),
                    onIndietro = { schermata = Schermata.IMPOSTAZIONI },
                )
                Schermata.ACCESSO -> SchermataAccesso(
                    testoEsito = testoAccesso,
                    inCorso = caricamento,
                    onAccedi = { email, password ->
                        caricamento = true
                        scope.launch {
                            val esito = withContext(Dispatchers.IO) {
                                controller.accedi(email, password, System.currentTimeMillis())
                            }
                            testoAccesso = SessioneFlow.testoEsito(esito)
                            caricamento = false
                            if (esito is EsitoPassoSessione.SessionePronta) {
                                schermata = Schermata.AGGIORNAMENTI
                                ricarica()
                            }
                        }
                    },
                )
            }
        }
    }
}

/** L-INFO (mockup approvati 66–71, Nicola 17:13 — specifica vincolante):
 *  simbolo ℹ in alto a destra in TUTTE le schede (cerchio discreto 30 dp);
 *  dietro il tap, il pannello con Fonti · Allarmi · Tempi · Cosa non
 *  vedi qui di QUELLA schermata. Sulle schermate principali restano solo
 *  titolo, stati e contenuti operativi. */
@Composable
private fun BottoneInfo(infoAperta: Boolean, onToggle: () -> Unit) {
    Box(
        modifier = Modifier.size(30.dp).clip(CircleShape)
            .border(1.dp, Bordo, CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Text(if (infoAperta) "×" else "ℹ", color = TestoMuto, fontSize = 15.sp)
    }
}

@Composable
private fun TestataInfo(titolo: String, infoAperta: Boolean, onToggle: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(titolo, style = MaterialTheme.typography.headlineSmall, fontSize = 20.sp,
            color = Color.White, modifier = Modifier.weight(1f))
        BottoneInfo(infoAperta, onToggle)
    }
}

@Composable
private fun PannelloInfo(sezioni: List<Pair<String, String>>) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(Scheda).border(1.dp, Bordo, RoundedCornerShape(13.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        sezioni.forEach { (titoloSezione, testoSezione) ->
            Text(titoloSezione, color = Verde, fontSize = 13.sp)
            Text(testoSezione, color = TestoMuto, fontSize = 13.sp)
        }
    }
}

/** Quadrone (mockup COMPATTI 60–64, approvati da Nicola 14:53 — specifica
 *  vincolante corrente): scheda #1B2331, bordo #2A3549, raggio 13, altezza
 *  58, LED 13, nome 16sp, stato 13sp. L-RIF.3: `altezza` maggiorabile dove
 *  il testo lungo va su piu' righe (Aggiornamenti/Impostazioni) — li' la
 *  misura resta quella funzionale anti-ellissi, ridotta in proporzione. */
@Composable
private fun Quadrone(
    nome: String,
    statoTesto: String,
    fascia: Fascia,
    altezza: androidx.compose.ui.unit.Dp = 58.dp,
    maxRigheStato: Int = 2,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(altezza)
            .clip(RoundedCornerShape(13.dp))
            .background(Scheda)
            .border(1.dp, Bordo, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(
                    when (fascia) {
                        Fascia.VERDE -> Verde
                        Fascia.AMBRA -> Ambra
                        Fascia.ROSSO -> Rosso
                        Fascia.GRIGIO -> GrigioLed
                    }
                )
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(nome, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White, maxLines = 1)
            Text(
                statoTesto, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                maxLines = maxRigheStato, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
        Text("›", color = TestoMuto, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun VoceBarra(icona: String, etichetta: String, attiva: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(icona, fontSize = 16.sp, color = if (attiva) Verde else TestoMuto)
        Text(
            etichetta, color = if (attiva) Verde else TestoMuto,
            style = MaterialTheme.typography.labelSmall, fontSize = 9.5.sp,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/** Impostazioni (mockup 57): account, riga discreta sviluppatore (PIN/impronta = L5), informazioni. */
/**
 * L5 · Vista sviluppatore (SPECIFICHE §9): accesso dietro conferma del
 * blocco schermo del telefono (PIN/pattern/impronta di sistema — nessun
 * PIN inventato in app); tab per sistema alimentati solo dalle fonti vere
 * gia lette (DevLogic); export `yoghi-stato v1` MD/JSON via condivisione.
 * R18: il tab Sedi porta il registro sedi con cadenze ed evidenze.
 * Sola lettura: da qui non parte nessuna azione sui sistemi.
 */
@Composable
private fun SchermataSviluppatore(
    istantanea: it.yoghi.control.core.DevLogic.Istantanea,
    onIndietro: () -> Unit,
) {
    val context = LocalContext.current
    var sbloccata by remember { mutableStateOf(false) }
    var esitoBlocco by remember { mutableStateOf<String?>(null) }
    // Mockup 78: lo sblocco si dichiara in testata (metodo + ora).
    var metodoSblocco by remember { mutableStateOf<String?>(null) }
    var oraSblocco by remember { mutableStateOf<String?>(null) }
    // Registro sblocchi VIVO (correzione vc37, finestra congiunta
    // 2027-01-01 passo 2): l'istantanea e caricata prima dello sblocco,
    // quindi la riga appena scritta non si vedeva nella sessione che
    // l'aveva prodotta; a ogni sblocco si rilegge dalle preferenze.
    var sblocchiVivi by remember { mutableStateOf(istantanea.sblocchi) }
    fun segnaSblocco(metodo: String) {
        sblocchiVivi = leggiRegistroSblocchi(context)
        metodoSblocco = metodo
        oraSblocco = java.text.SimpleDateFormat("HH:mm", java.util.Locale.ITALY)
            .format(java.util.Date(System.currentTimeMillis()))
    }
    val lanciatore = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { esito ->
        if (esito.resultCode == android.app.Activity.RESULT_OK) {
            registraSblocco(context, "sistema", "aperto")
            segnaSblocco("impronta/PIN di sistema")
            sbloccata = true
        } else {
            esitoBlocco = "Conferma non riuscita — la vista resta chiusa."
        }
    }
    // Tappa 2 · Via ponte: richiesta registrata dal ponte, concessione
    // solo dal canale operatore (contratto chat 98). Client difensivo:
    // ponte assente o Remote pre-3.47 = via dichiarata non disponibile.
    var richiestaPonte by remember { mutableStateOf<String?>(null) }
    var testoPonte by remember { mutableStateOf<String?>(null) }
    val scopePonte = rememberCoroutineScope()
    LaunchedEffect(richiestaPonte, sbloccata) {
        val id = richiestaPonte ?: return@LaunchedEffect
        if (sbloccata) return@LaunchedEffect
        val client = it.yoghi.control.bridge.PonteRemoteClient(context)
        try {
            if (!client.connetti()) {
                testoPonte = "Ponte Remote non raggiungibile: via non disponibile."
                richiestaPonte = null
                return@LaunchedEffect
            }
            val esitoRichiesta = withContext(Dispatchers.IO) { client.requestDevUnlock(id) }
            if (esitoRichiesta?.trim() != "PENDING") {
                testoPonte = "Via ponte non disponibile su questo Remote (serve Remote 3.47)."
                richiestaPonte = null
                return@LaunchedEffect
            }
            testoPonte = "Richiesta inviata: in attesa della concessione di Yoghi…"
            // Interroga SOLO in attesa attiva: la lettura GRANTED consuma.
            // (parametro nominato: dentro repeat, «it» sarebbe l'indice e
            // coprirebbe i riferimenti pienamente qualificati it.yoghi.)
            repeat(200) { _ ->
                if (sbloccata) return@LaunchedEffect
                kotlinx.coroutines.delay(3000)
                val lettura = it.yoghi.control.core.SbloccoLogic.leggiStato(
                    withContext(Dispatchers.IO) { client.devUnlockStatus(id) }
                )
                when (lettura.stato) {
                    it.yoghi.control.core.SbloccoLogic.StatoConcessione.GRANTED -> {
                        registraSblocco(context, "ponte", "aperto")
                        segnaSblocco("Yoghi via ponte verificato")
                        sbloccata = true
                        richiestaPonte = null
                        return@LaunchedEffect
                    }
                    it.yoghi.control.core.SbloccoLogic.StatoConcessione.EXPIRED -> {
                        testoPonte = "Concessione scaduta senza uso: la vista resta chiusa."
                        richiestaPonte = null
                        return@LaunchedEffect
                    }
                    it.yoghi.control.core.SbloccoLogic.StatoConcessione.UNKNOWN -> {
                        testoPonte = "Richiesta non più valida (sostituita o revocata): la vista resta chiusa."
                        richiestaPonte = null
                        return@LaunchedEffect
                    }
                    else -> { /* PENDING/ILLEGGIBILE: continua ad attendere */ }
                }
            }
            testoPonte = "Attesa troppo lunga: richiesta lasciata cadere."
            richiestaPonte = null
        } finally {
            client.chiudi()
        }
    }
    // Correzione vc36 (finestra congiunta 2027-01-01): il prompt di
    // sistema NON parte piu da solo all'ingresso — copriva il pulsante
    // ponte e rendeva la seconda via irraggiungibile (stop al passo 1
    // della finestra, lettura chat 6). Ora le due vie sono presentate
    // insieme e il prompt parte solo col tocco sulla via di sistema.
    LaunchedEffect(Unit) {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        if (km == null || !km.isDeviceSecure) {
            // Nessun blocco schermo impostato: dichiarato, non nascosto.
            esitoBlocco = "Nessun blocco schermo impostato sul telefono: accesso senza conferma, dichiarato."
            sbloccata = true
        }
    }
    fun chiediConfermaSistema() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        val intento = km?.createConfirmDeviceCredentialIntent(
            "Vista sviluppatore",
            "Conferma PIN, sequenza o impronta del telefono"
        )
        if (intento != null) {
            lanciatore.launch(intento)
        } else {
            esitoBlocco = "Conferma di sistema non disponibile su questo telefono."
        }
    }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", fontSize = 22.sp, color = TestoMuto, modifier = Modifier.clickable { onIndietro() }.padding(end = 10.dp))
            Text("Sviluppatore", style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, color = Color.White)
        }
        if (!sbloccata) {
            Text(esitoBlocco ?: "Scegli come sbloccare la vista sviluppatore.", color = TestoMuto, fontSize = 13.sp)
            // Via di sistema: il prompt parte solo con questo tocco.
            Button(onClick = { chiediConfermaSistema() }) { Text("Sblocca con PIN o impronta") }
            // Tappa 2 · Doppio sblocco: alternativa via ponte (Yoghi
            // concede dal canale operatore; l'app non si concede nulla).
            Button(onClick = {
                if (richiestaPonte == null) {
                    richiestaPonte = java.util.UUID.randomUUID().toString()
                    testoPonte = "Richiesta in preparazione…"
                }
            }) { Text("Sblocca con Yoghi (ponte Remote)") }
            testoPonte?.let { Text(it, color = TestoMuto, fontSize = 13.sp) }
            return@Column
        }
        esitoBlocco?.let { Text(it, color = TestoMuto, fontSize = 13.sp) }
        // Mockup 78 (specifica vincolante): testata con sblocco dichiarato,
        // poi i blocchi Editori · Build e CI · Endpoint · Registro; le tab
        // storiche restano sotto come dati grezzi per sistema (nessuna
        // funzione rimossa).
        if (metodoSblocco != null) {
            Text(
                "Vista dettagliata · sbloccato con $metodoSblocco alle $oraSblocco · sblocco registrato",
                color = TestoMuto, fontSize = 13.sp
            )
        }
        val nowBlocchi = System.currentTimeMillis()
        Text("Editori di stato", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        it.yoghi.control.core.DevLogic.bloccoEditori(istantanea, nowBlocchi).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                Text(r.valore, fontSize = 13.sp, color = Color.White)
            }
        }
        Text("Build e CI", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        it.yoghi.control.core.DevLogic.bloccoBuild(istantanea).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                Text(r.valore, fontSize = 13.sp, color = Color.White)
            }
        }
        Text("Endpoint", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        it.yoghi.control.core.DevLogic.bloccoEndpoint(istantanea).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                Text(r.valore, fontSize = 13.sp, color = Color.White)
            }
        }
        Text("Salute — contatori", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        it.yoghi.control.core.DevLogic.bloccoSalute(istantanea).forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                Text(r.valore, fontSize = 13.sp, color = Color.White)
            }
        }
        Text("Registro sblocchi", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        if (sblocchiVivi.isEmpty()) {
            Text("Nessuno sblocco registrato su questo telefono.", color = TestoMuto, fontSize = 13.sp)
        }
        sblocchiVivi.forEach { riga ->
            Text(riga, fontSize = 13.sp, color = Color.White)
        }
        Text(
            "Fuori da qui: chiavi di firma, credenziali, costi e start/stop dei giri non stanno in app, mai.",
            color = TestoMuto, fontSize = 13.sp
        )
        Text("Dati grezzi per sistema", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
        var tab by remember { mutableStateOf("Generale") }
        val tabs = listOf("Generale", "EVO", "Remote", "Canale", "Presidi", "Sedi")
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { nome ->
                val attiva = tab == nome
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (attiva) Verde else Scheda)
                        .border(1.dp, Bordo, RoundedCornerShape(10.dp))
                        .clickable { tab = nome }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(nome, fontSize = 13.sp, color = if (attiva) Sfondo else TestoMuto)
                }
            }
        }
        val righe = when (tab) {
            "EVO" -> it.yoghi.control.core.DevLogic.tabEvo(istantanea)
            "Remote" -> it.yoghi.control.core.DevLogic.tabRemote(istantanea)
            "Canale" -> it.yoghi.control.core.DevLogic.tabCanale(istantanea)
            "Presidi" -> it.yoghi.control.core.DevLogic.tabPresidi(istantanea)
            "Sedi" -> it.yoghi.control.core.DevLogic.tabSedi(istantanea)
            else -> it.yoghi.control.core.DevLogic.tabGenerale(istantanea)
        }
        righe.forEach { r ->
            // L-DEV-SEDI-LAYOUT (nota aspetto chat 4, finestra 0.12): nella
            // tab Sedi le etichette lunghe in colonna stretta si spezzavano
            // intrecciandosi coi valori — etichetta SOPRA, valore SOTTO.
            if (tab == "Sedi") {
                Column(Modifier.fillMaxWidth()) {
                    Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                    Text(r.valore, fontSize = 13.sp, color = Color.White)
                }
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Text(r.etichetta, fontSize = 13.sp, color = TestoMuto, modifier = Modifier.weight(0.9f))
                    Text(r.valore, fontSize = 13.sp, color = Color.White, modifier = Modifier.weight(1.6f))
                }
            }
        }
        Spacer(Modifier.size(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                val testo = it.yoghi.control.core.DevLogic.exportMd(istantanea)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/markdown"
                    putExtra(Intent.EXTRA_TEXT, testo)
                    putExtra(Intent.EXTRA_SUBJECT, "yoghi-stato v1")
                }
                context.startActivity(Intent.createChooser(share, "Esporta yoghi-stato (MD)"))
            }) { Text("Export MD") }
            Button(onClick = {
                val testo = it.yoghi.control.core.DevLogic.exportJson(istantanea)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_TEXT, testo)
                    putExtra(Intent.EXTRA_SUBJECT, "yoghi-stato v1")
                }
                context.startActivity(Intent.createChooser(share, "Esporta yoghi-stato (JSON)"))
            }) { Text("Export JSON") }
        }
        Text(
            "Sola lettura: da questa vista non parte nessuna azione sui sistemi. I tab mostrano solo cio che le fonti di quel sistema espongono davvero.",
            color = TestoMuto, fontSize = 13.sp
        )
    }
}

@Composable
private fun SchermataImpostazioni(onSviluppatore: () -> Unit) {
    // L-RIF.4: versione VERA dell'app installata (PackageManager), mai un
    // numero scritto a mano — il 57 dichiara la versione in Informazioni.
    val context = LocalContext.current
    val infoApp = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
    }
    val testoVersione = infoApp?.let { info ->
        "Versione ${info.versionName ?: "?"} (${info.longVersionCode}) · costruita da Yoghi"
    } ?: "YOGHI · costruita da Yoghi"
    // L-FIX6.5 (chiusura per classe): anche Impostazioni scorre.
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Impostazioni", infoAperta) { infoAperta = !infoAperta }
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Versione letta dal PackageManager del telefono (riga Informazioni), mai un numero scritto a mano.",
                "Cosa non vedi qui" to "La vista sviluppatore (diagnostica e dati grezzi) sta dietro la sua riga, con PIN o impronta (lotto L5)."
            ))
        }
        // L-RIF.3: schede alte 96 dp — le descrizioni su due righe ci stanno
        // intere (a 74 dp la seconda riga era tagliata a metà).
        Quadrone("Account", "Stesso account di EVO · esci dalla schermata di accesso", Fascia.GRIGIO, altezza = 84.dp) {}
        // L-FIX6.2: a 96 dp/2 righe «(lotto L5)» restava ellissato (collaudo
        // YOGHI-5) — riga a 118 dp con stato su 3 righe, testo invariato.
        Quadrone("🔧 Vista sviluppatore", "Diagnostica e dati grezzi, per Yoghi — PIN/impronta oppure Yoghi via ponte", Fascia.GRIGIO, altezza = 100.dp, maxRigheStato = 3) { onSviluppatore() }
        Quadrone("Informazioni", testoVersione, Fascia.GRIGIO, altezza = 84.dp) {}
    }
}

@Composable
private fun HomeCruscotto(
    onOpen: (Schermata) -> Unit,
    fasciaAggiornamenti: Fascia,
    testoAggiornamenti: String,
    fasciaPresidi: Fascia,
    testoPresidi: String,
    fasciaSedi: Fascia,
    testoSedi: String,
    fasciaLinee: Fascia = Fascia.GRIGIO,
    testoLinee: String = "Stato non ancora letto",
    fasciaApprovazioni: Fascia = Fascia.GRIGIO,
    testoApprovazioni: String = "Stato non ancora letto",
    fasciaEsterno: Fascia = Fascia.GRIGIO,
    testoEsterno: String = "Stato non ancora letto",
    fasciaSalute: Fascia = Fascia.GRIGIO,
    testoSalute: String = "Stato non ancora letto",
    testoTelefonoNuovo: String = "Riaccensione guidata del telefono nuovo",
    serveAccesso: Boolean,
    onAccesso: () -> Unit,
    lettoAtEpochMs: Long? = null,
) {
    // L-FIX6.5 (chiusura per classe): anche la home scorre.
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // L-RIF.2 (chat 4, YOGHI-4): testata home del mockup 53 — orso +
        // «YOGHI» + sottotitolo; in app c'era solo l'orso nella barra.
        var infoAperta by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🐻", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("YOGHI", style = MaterialTheme.typography.headlineSmall, fontSize = 20.sp, color = Color.White)
                Text("Pannello del sistema", style = MaterialTheme.typography.bodyMedium, color = TestoMuto)
            }
            BottoneInfo(infoAperta) { infoAperta = !infoAperta }
        }
        // R16 (roadmap principale): freschezza visibile senza aprire
        // nulla — riga sotto la testata con l'istante dell'ultima lettura
        // vera (data se non e di oggi, via oraEvidenza); mai letti =
        // dichiarato, mai un orario inventato.
        Text(
            lettoAtEpochMs?.let { "Dati aggiornati alle ${oraEvidenza(it)}" } ?: "Dati non ancora letti",
            style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
        )
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "LED e stati letti da GET /aggiornamenti e GET /presidi alla fonte, mai dipinti a memoria.",
                "Tempi" to "Lettura all'apertura dell'app; a schermata aperta l'app rilegge ogni 30 s in tutte le sezioni, e se una lettura fallisce riprova da sola senza riavviare l'app.",
                "Cosa non vedi qui" to "Il dettaglio di fonte, allarmi e tempi di ogni componente sta dietro il suo ℹ, nella sua schermata."
            ))
        }
        // Componenti v1 (SPECIFICHE §8): elenco estendibile come il registro app.
        // Remote resta GRIGIO dichiarato: la sua fascia vera (Guardia) è nelle
        // righe Presidi finché L-EXT4 non è consegnato — mai un LED dipinto.
        // L-SALUTE (mockup 83 approvato): la vetrina di salute in testa
        // alla Home — LED della sintesi e suo dettaglio in parole.
        Quadrone("Salute del sistema", testoSalute, fasciaSalute) { onOpen(Schermata.SALUTE) }
        Quadrone("Yoghi Remote", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.REMOTE) }
        Quadrone("Aggiornamenti", testoAggiornamenti, fasciaAggiornamenti) { onOpen(Schermata.AGGIORNAMENTI) }
        Quadrone("Presidi", testoPresidi, fasciaPresidi) { onOpen(Schermata.PRESIDI) }
        // Sedi (mockup 53/56, lotto L7): LED = peggiore stato delle sedi con
        // cadenza, dalla sezione `sedi` di /presidi — mai un colore dipinto.
        Quadrone("Sedi di lavoro", testoSedi, fasciaSedi) { onOpen(Schermata.SEDI) }
        // L-LINEE (S12): sezione propria dal disegno chat 7 — «a che punto
        // e il lavoro», non «ultima evidenza». Per ora solo quadrone Home:
        // la barra resta a 5 voci dei mockup approvati (delta dichiarato).
        Quadrone("Linee", testoLinee, fasciaLinee) { onOpen(Schermata.LINEE) }
        // L-ESTERNO (mockup 79 approvato): sesto quadrone — punto unico
        // per cio che vive fuori dal sistema (risparmio token): LED del
        // peggiore tra i motori e conteggio in parole, dalla stessa
        // fonte della vista AI esterne in Sedi.
        Quadrone("Esterno", testoEsterno, fasciaEsterno) { onOpen(Schermata.ESTERNO) }
        // Tappa 2 (mockup 75 approvato): coda approvazioni — LED ambra se
        // qualcosa aspetta la parola di Nicola, conteggio nel testo.
        Quadrone("Approvazioni", testoApprovazioni, fasciaApprovazioni) { onOpen(Schermata.APPROVAZIONI) }
        // Tappa 3 (mockup 76 approvato): riaccensione guidata — si entra
        // quando serve (telefono nuovo); i passi si leggono dai segnali.
        Quadrone("Telefono nuovo", testoTelefonoNuovo, Fascia.GRIGIO) { onOpen(Schermata.TELEFONO_NUOVO) }
        if (serveAccesso) {
            Button(onClick = onAccesso, modifier = Modifier.fillMaxWidth()) {
                Text("Accedi per leggere i dati")
            }
        }
    }
}

/**
 * L1 · Schermata di accesso YOGHI — sessione PROPRIA dell'app (sandbox
 * per-app: non legge quella di EVO), stesso account e stesso pattern EVO.
 * La password vive solo nel campo e nella richiesta: mai salvata, mai in log.
 */
@Composable
private fun SchermataAccesso(
    testoEsito: String?,
    inCorso: Boolean,
    onAccedi: (String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text("Accesso", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Account di Nicola (stesso di EVO). La sessione resta solo in questa app.",
            color = TestoMuto,
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { onAccedi(email, password) },
            enabled = !inCorso && email.contains("@") && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (inCorso) "Accesso in corso…" else "Accedi") }
        if (testoEsito != null) Text(testoEsito)
    }
}

/**
 * L2 · Aggiornamenti — presentazione collegata ad AggiornamentiLogic, con
 * righe dal client L1 (manifesto + versioni installate da PackageManager).
 * Senza manifesto letto la sintesi resta «Stato non verificabile» (mai
 * «Tutto aggiornato» a vuoto); il testo di lettura dichiara l'esito vero.
 * L3: il pulsante «Aggiorna» compare SOLO su offerta valida e passa dal
 * ponte locale Remote 3.36 (PonteLogic/PonteRemoteClient): l'app non
 * scarica e non installa; l'esito si legge solo da installStatus
 * correlato dal requestId, mai dichiarato prima (SPECIFICHE §2/§4).
 */
@Composable
private fun SchermataAggiornamenti(
    onApriDettaglio: (AggiornamentiLogic.RigaAggiornamento) -> Unit = {},
    righe: List<AggiornamentiLogic.RigaAggiornamento>,
    manifestoFresco: Boolean,
    testoLettura: String,
    ultimoControlloMs: Long? = null,
    testiInstallazione: Map<String, String> = emptyMap(),
    pacchettoInInstallazione: String? = null,
    onAggiorna: (AggiornamentiLogic.RigaAggiornamento) -> Unit = {},
) {
    val sintesi = AggiornamentiLogic.sintesi(righe, manifestoFresco)
    // L-FIX6.4 (Nicola 14:35, SPECIFICHE §12): i testi tecnici (fonte,
    // meccanismo, cadenza notifiche) NON stanno scritti liberi sulla
    // schermata — vivono solo dietro il tap su «Dettagli»; la schermata
    // resta: titolo, stato, schede app, «Ultimo controllo».
    // L-INFO: l'ex «Dettagli» confluisce nel simbolo ℹ (pattern unico,
    // mockup 67) — fonte, cadenza notifiche e ultimo controllo stanno
    // SOLO nel pannello, non più scritti liberi sulla schermata.
    var infoAperta by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        TestataInfo("Aggiornamenti", infoAperta) { infoAperta = !infoAperta }
        Text(AggiornamentiLogic.testoSintesi(sintesi))
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Manifesto GET /aggiornamenti (L-EXT1 attivo lato canale). $testoLettura.",
                // L-NOTIF passo (f): cadenza onesta (§11), mai «in tempo reale».
                "Tempi" to ("Ultimo controllo: ${ultimoControlloMs?.let { oraEvidenza(it) } ?: "mai"}. " +
                    "Notifiche: controllo periodico, circa ogni 15 minuti a telefono attivo; " +
                    "può slittare con telefono inattivo (risparmio energetico)."),
                "Cosa non vedi qui" to "L'installazione la esegue Yoghi Remote dal ponte locale (lotto L3): l'app passa solo URL e valori attesi del manifesto; se il ponte non risponde, la riga lo dichiara e nessun pulsante morto resta attivo."
            ))
        }
        righe.forEach { riga ->
            // L-FIX6.1: «Installata … · ultima 0.1.0+1118» veniva ellissata a
            // bordo card a 74 dp/2 righe (collaudo YOGHI-5) — card a 96 dp e
            // testo versioni su fino a 3 righe, stringa invariata.
            Quadrone(riga.displayName, riga.testoVersioni ?: "Versione non leggibile", riga.fascia, altezza = 84.dp, maxRigheStato = 3) { onApriDettaglio(riga) }
            // L3: stato di installazione della riga (presa in carico, esito
            // correlato, ponte assente, BUSY) — testo onesto sotto la card.
            testiInstallazione[riga.packageName]?.let { testo ->
                Text(testo, color = TestoMuto, fontSize = 13.sp)
            }
            // L3: pulsante SOLO su offerta valida; durante un'installazione
            // attiva (Remote e seriale) nessun altro tap parte.
            if (riga.mostraAggiorna) {
                val inCorsoQui = pacchettoInInstallazione == riga.packageName
                Button(
                    onClick = { onAggiorna(riga) },
                    enabled = pacchettoInInstallazione == null,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (inCorsoQui) "Installo…" else "Aggiorna") }
            }
        }
        // L-INFO (mockup 67): il footer «Ultimo controllo» è uscito dalla
        // schermata principale — vive nel pannello ℹ, sezione Tempi.
    }
}

/**
 * L4 · Presidi — presentazione collegata a PresidiLogic, con righe dal
 * client L1 (PresidiParser + PresidiLogic.righe). Senza lettura la sintesi
 * resta «Stato non verificabile», mai «Tutto in regola» a vuoto.
 */
@Composable
private fun SchermataPresidi(
    onApriDettaglio: (PresidiLogic.RigaPresidio) -> Unit = {},
    righe: List<PresidiLogic.RigaPresidio>,
    testoLettura: String,
    registroPresente: Boolean = true,
    sintesiFasce: SintesiFasce? = null,
    lettoAtEpochMs: Long = 0L,
) {
    // L-FIX5.3: senza array registro dal canale la sintesi e NonVerificabile.
    // L-FASCE: con `sintesi_fasce` del canale la sintesi usa i conteggi
    // ufficiali, mai un ricalcolo dalle date.
    val sintesi = PresidiLogic.sintesi(righe, registroPresente, sintesiFasce)
    // L-FIX6.5 (Nicola 14:35, SPECIFICHE §12): Presidi NON scrollava — le
    // voci sotto la piega erano irraggiungibili. Contenitore scorrevole
    // per l'intero registro; chiusura PER CLASSE: lo stesso scroll è su
    // Aggiornamenti, Sedi (già presente), Home e Impostazioni.
    var infoAperta by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        TestataInfo("Presidi", infoAperta) { infoAperta = !infoAperta }
        Text(PresidiLogic.testoSintesi(sintesi))
        // L-S3-RESA / S9: nessuna sezione senza l'eta del suo dato —
        // la freschezza della lettura si dichiara anche qui (R16 in Home).
        if (lettoAtEpochMs > 0L) {
            Text(
                "Dati aggiornati alle ${oraEvidenza(lettoAtEpochMs)}",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        if (infoAperta) {
            // Pannello tipo del mockup 71: Fonti / Allarmi / Tempi / Cosa non vedi qui.
            PannelloInfo(listOf(
                // L-FASCE: la fonte del conteggio fasce si DICHIARA, mai un
                // ripiego silenzioso (richiesta principale 21:44): ufficiale
                // dal canale se `sintesi_fasce` è arrivato, altrimenti
                // conteggio in app sulle righe, detto qui.
                "Fonti" to "GET /presidi (L-EXT2 attivo lato canale). $testoLettura. " +
                    if (sintesiFasce != null) {
                        "Conteggio fasce: ufficiale dal canale (sintesi_fasce)."
                    } else {
                        "Conteggio fasce: calcolato in app sulle righe — in questa lettura il canale non espone sintesi_fasce."
                    },
                // L-NOTIF passo (f): dichiarazione composta (§11).
                "Allarmi" to ("Allarme Remote: rilevato dalla guardia sul suo ciclo e segnalato " +
                    "dall'app al controllo successivo (circa ogni 15 minuti)."),
                "Tempi" to "La latenza è dominata dalla rilevazione della guardia a monte; il giro dell'app aggiunge al massimo un intervallo (~15 minuti). A schermata aperta l'app rilegge ogni 30 s; se la prima lettura fallisce, riprova da sola ogni 30 s senza riavviare l'app.",
                "Cosa non vedi qui" to "I presidi non si toccano da qui: le azioni sui presidi le fa Yoghi, non l'app."
            ))
        }
        righe.forEach { riga ->
            // L-INFO-FIX (2) (giudizio aspetto chat 4 su YOGHI-7, 19:33 —
            // disegni 62/68): riga Presidi DEDICATA, non il Quadrone generico:
            // colonna destra con la scadenza BREVE («domani», «tra 27
            // giorni»), descrizione INTERA senza ellissi (niente altezza
            // fissa né maxLines sul dettaglio) e NIENTE chevron «›» (le righe
            // Presidi non sono toccabili, R1: il chevron prometteva un tap
            // che non esiste).
            RigaPresidio(riga, onDettaglio = { onApriDettaglio(riga) })
        }
    }
}

/**
 * Riga Presidi (disegni 62/68): LED + titolo + descrizione intera a
 * sinistra, scadenza breve in colonna destra. Altezza a contenuto
 * (minimo 58 dp della scala compatta), padding verticale 9 dp.
 */
@Composable
private fun RigaPresidio(riga: PresidiLogic.RigaPresidio, onDettaglio: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Scheda)
            .border(1.dp, Bordo, RoundedCornerShape(13.dp))
            .clickable(onClick = onDettaglio)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(
                    when (riga.fascia) {
                        Fascia.VERDE -> Verde
                        Fascia.AMBRA -> Ambra
                        Fascia.ROSSO -> Rosso
                        Fascia.GRIGIO -> GrigioLed
                    }
                )
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(riga.titolo, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White, maxLines = 1)
            // Descrizione INTERA: nessun maxLines/ellissi (scostamento (2)
            // del giudizio chat 4: la descrizione si troncava a una riga).
            Text(
                riga.dettaglio, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
            // L-ATTESO-REALE: la riga porta l'atteso contro il reale —
            // prossimo fatto atteso con la sua scadenza in parole; sui
            // ROSSI anche proprietario e prossima verifica (lotto chat 7:
            // «ogni riga porta l'atteso, ogni rosso porta chi risponde»).
            // Solo campi presenti a payload: assenti = nessuna riga.
            // L-S3-RESA (a): ultimo controllo riuscito della riga, dai
            // suoi campi (eta della fonte alla lettura); assente = la
            // riga non lo dichiara e non si inventa.
            riga.ultimoControlloEpochMs?.let { controllo ->
                Text(
                    "Ultimo controllo riuscito: ${oraEvidenza(controllo)}",
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            riga.prossimoFattoAtteso?.let { fatto ->
                Text(
                    "Atteso: $fatto" + (riga.testoScadenzaFatto?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            if (riga.fascia == Fascia.ROSSO) {
                val parti = listOfNotNull(
                    riga.proprietario?.let { "Proprietario: $it" },
                    riga.prossimaVerifica?.let { "Prossima verifica: $it" },
                )
                if (parti.isNotEmpty()) {
                    Text(
                        parti.joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                    )
                }
            }
        }
        if (riga.testoScadenzaBreve != null) {
            Spacer(Modifier.size(10.dp))
            Text(
                riga.testoScadenzaBreve,
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp,
                color = when (riga.fascia) {
                    Fascia.ROSSO -> Rosso
                    Fascia.AMBRA -> Ambra
                    else -> TestoMuto
                },
                maxLines = 1,
            )
        }
    }
}

/**
 * Ora di un'evidenza (fuso del telefono); assente = «mai».
 * L-MICRO (3) (riscontro dati chat 5 su YOGHI-6, 17:07): se l'evidenza
 * NON è di oggi, la data è visibile («29/12 19:01») — la sola «HH:mm»
 * faceva leggere un'evidenza di ieri come un orario futuro di oggi.
 */
private fun oraEvidenza(epochMs: Long?): String =
    epochMs?.let {
        val data = java.util.Date(it)
        val oggi = java.util.Calendar.getInstance()
        val allora = java.util.Calendar.getInstance().apply { time = data }
        val stessoGiorno = oggi.get(java.util.Calendar.YEAR) == allora.get(java.util.Calendar.YEAR) &&
            oggi.get(java.util.Calendar.DAY_OF_YEAR) == allora.get(java.util.Calendar.DAY_OF_YEAR)
        val formato = if (stessoGiorno) "HH:mm" else "dd/MM HH:mm"
        java.text.SimpleDateFormat(formato, java.util.Locale.ITALY).format(data)
    } ?: "mai"

/**
 * L7 · Sedi (mockup 56) — righe dalla sezione `sedi` di GET /presidi:
 * LED + nome + «ultima evidenza: {ora} · fonte: {fonte}» (SPECIFICHE §10:
 * LED senza evidenza vietato). Dichiarazione di latenza onesta in testa:
 * aggiornamento tipico 1–2 minuti, mai «tempo reale». Le chat restano
 * GRIGIO per disegno (attività non leggibile da script, §10 famiglia b).
 */
@Composable
private fun SchermataSedi(
    righe: List<SediLogic.RigaSede>,
    testoLettura: String,
    onApriGruppo: (String) -> Unit = {},
    lettoAtEpochMs: Long = 0L,
    sediVuoteSostituite: Boolean = false,
    righeAi: List<SediLogic.RigaSede> = emptyList(),
    aiPresenti: Boolean = false,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Sedi di lavoro", infoAperta) { infoAperta = !infoAperta }
        Text(SediLogic.testoSintesi(righe))
        // L-S3-RESA / S9: eta del dato dichiarata anche in questa sezione.
        if (lettoAtEpochMs > 0L) {
            Text(
                "Dati aggiornati alle ${oraEvidenza(lettoAtEpochMs)}",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        // L-SEDI-VUOTO: la sostituzione conservativa si DICHIARA (S9).
        if (sediVuoteSostituite) {
            Text(
                "L'ultima lettura sedi era vuota: vedi gli ultimi dati buoni.",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = Ambra,
            )
        }
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to ("Sezione sedi di GET /presidi: editore stato-sedi ogni 60 s, canale ~30 s. $testoLettura."),
                "Tempi" to "Aggiornamento tipico 1–2 minuti, non tempo reale; a sezione aperta l'app rilegge ogni 30 s.",
                "Cosa non vedi qui" to "Per le chat vale solo l'ultimo ritorno registrato (fonte: dossier, lotto L-EVID); nessun LED di attività."
            ))
        }
        // L-INFO-FIX (confermato sul campo da Nicola, foto 18:51 YOGHI-7):
        // il paragrafo Fonte/latenza NON sta più libero in schermata — le
        // stesse informazioni sono nel pannello ℹ qui sopra (Fonti/Tempi).
        // Resta libero solo l'allarme operativo «canale stato fermo».
        if (righe.any { it.canaleFermo }) {
            Text(
                "Canale stato fermo: le evidenze non si aggiornano — tutti i LED in grigio.",
                color = Ambra
            )
        }
        // Mockup 58-59 (approvati 14:53, vincolanti): NIENTE elenco unico
        // libero - due bottoni-gruppo grandi (66 dp, scala compatta 63):
        // «Guardie e automatismi» (guardie, job, editore, linee) e «Chat»
        // (kind=chat), ciascuno con LED = peggiore fascia del gruppo e
        // riga di sintesi (conteggio + peggior caso). Il tap apre l'elenco
        // del gruppo nella SUA schermata dedicata (mockup 59), non inline.
        // L-AIEXT: terzo gruppo «AI esterne» — stesso componente dei
        // mockup approvati (58-59), scostamento dichiarato alla
        // principale prima della costruzione (2026-12-31). Il gruppo
        // nasce solo se la sezione ai_esterne è arrivata dal canale.
        val gruppi = listOf(
            "Guardie e automatismi" to righe.filter { it.kind != "chat" },
            "Chat" to righe.filter { it.kind == "chat" },
        ) + if (aiPresenti) listOf("AI esterne" to righeAi) else emptyList()
        gruppi.forEach { (nomeGruppo, righeGruppo) ->
            val fasciaGruppo = when {
                righeGruppo.any { it.fascia == Fascia.ROSSO } -> Fascia.ROSSO
                righeGruppo.any { it.fascia == Fascia.AMBRA } -> Fascia.AMBRA
                righeGruppo.any { it.fascia == Fascia.VERDE } -> Fascia.VERDE
                else -> Fascia.GRIGIO
            }
            // L-MICRO (2): sintesi breve senza il nome della sede peggiore
            // (SediLogic.testoSintesiGruppo) — la forma lunga veniva
            // ellissata a una riga tagliando il nome a metà.
            Quadrone(
                nomeGruppo,
                SediLogic.testoSintesiGruppo(righeGruppo),
                fasciaGruppo,
                altezza = 66.dp
            ) { onApriGruppo(nomeGruppo) }
        }
    }
}

/**
 * Elenco di un gruppo Sedi (mockup 59): schermata dedicata del gruppo,
 * righe con LED + «ultima evidenza: {ora} - fonte» (mai LED solo).
 * «‹ Sedi» torna alla schermata gruppi; la barra resta sotto come sempre.
 */
@Composable
private fun SchermataSediElenco(
    nomeGruppo: String,
    righe: List<SediLogic.RigaSede>,
    onIndietro: () -> Unit,
    onApriDettaglio: (SediLogic.RigaSede) -> Unit = {},
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            "‹ Sedi", color = Verde,
            modifier = Modifier.clickable { onIndietro() }
        )
        var infoElencoAperta by remember { mutableStateOf(false) }
        TestataInfo(nomeGruppo, infoElencoAperta) { infoElencoAperta = !infoElencoAperta }
        if (infoElencoAperta) {
            if (nomeGruppo == "AI esterne") {
                // L-AIEXT: pannello del gruppo AI (analisi 2026-12-31).
                PannelloInfo(listOf(
                    "Fonti" to "Sonde automatiche dell'editore AI (ogni ora gli ordinari, ogni 6 ore il pesante) e registro run del ponte. Le sonde non contano come richieste sviluppate.",
                    "Tempi" to "Il LED dice l'esito dell'ultimo controllo, con la sua ora: tra un controllo e l'altro lo stato può cambiare senza che il pannello lo sappia.",
                    "Cosa non vedi qui" to "Costi e token per motore: qui solo disponibilità e conteggi; la qualifica del pesante resta alla sua sede."
                ))
            } else {
                PannelloInfo(listOf(
                    "Fonti" to "Sezione sedi di GET /presidi (editore ogni 60 s, canale ~30 s).",
                    "Tempi" to "Aggiornamento tipico 1–2 minuti, non tempo reale.",
                    "Cosa non vedi qui" to "Solo ultima evidenza e fonte per riga: niente storico, niente grafici."
                ))
            }
        }
        if (righe.isEmpty()) {
            Text(
                if (nomeGruppo == "AI esterne") "Nessun motore pubblicato dal canale."
                else "Nessuna sede in questo gruppo.",
                color = TestoMuto
            )
        }
        righe.forEach { riga ->
            Quadrone(
                riga.sede,
                // L-S3-RESA / S9: evidenza rifiutata dal canale (orario
                // futuro) — si rende il segnale dichiarato, non un «mai»
                // che farebbe leggere un rifiuto come un'assenza.
                if (riga.kind == "ai") {
                    // L-AIEXT: la riga porta già tutto nel suo esito
                    // (controllo + conteggi): niente prefisso evidenza.
                    riga.esito
                } else if (riga.segnale == "timestamp_futuro_rifiutato") {
                    "evidenza rifiutata dal canale: orario futuro · ${riga.esito}"
                } else {
                    "ultima evidenza: ${oraEvidenza(riga.lastEvidenceAtEpochMs)} · ${riga.esito}" +
                        if (riga.fonte.isNotBlank()) " · fonte: ${riga.fonte}" else ""
                },
                riga.fascia
            ) { onApriDettaglio(riga) }
        }
    }
}

@Composable
private fun TestoFonteNonCollegata(titolo: String, dettaglio: String) {
    Column {
        Text(titolo, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(8.dp))
        Text(dettaglio)
    }
}

/**
 * L-LINEE (S12) · Schermata Linee: «a che punto è il lavoro» per le 7
 * linee censite dal disegno chat 7. Righe da GET /stato-linee (evidenze
 * grezze dell'editore); lo stato lo deriva LineeLogic in app. Campi
 * assenti = righe assenti, mai testi inventati.
 */

/**
 * L-ESTERNO (mockup 80-82 approvati) · Schermata «Esterno»: in testa la
 * scheda del Generatore di pacchetti (supervisione del motore nuovo,
 * forma chiave/valore distinta dalle righe motore), poi le righe dei
 * motori del Ponte: la riga intera e il collegamento alla sede del
 * motore nel browser. Stessa fonte della vista AI esterne in Sedi;
 * qui si aprono le sedi, i dettagli tecnici restano in Sedi.
 */
@Composable
private fun SchermataEsterno(
    motori: List<it.yoghi.control.core.AiEsterna>?,
    generatore: it.yoghi.control.core.GeneratoreStato?,
    lettoAtEpochMs: Long = 0L,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Esterno", infoAperta) { infoAperta = !infoAperta }
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Stati dei motori dalla stessa fonte della vista AI esterne (canali del Ponte, sonde della sede ponte); stato del generatore dalla tabella pubblicata dal canale (sede 95).",
                "Collegamenti" to "Ogni riga motore apre nel browser la console del servizio, dove sta l'account di Nicola.",
                "Cosa non vedi qui" to "Conteggi delle richieste e dettagli delle sonde stanno nella vista AI esterne in Sedi e nella vista sviluppatore."
            ))
        }
        // Scheda Generatore (mockup 81/82): in testa, forma distinta.
        val vista = it.yoghi.control.core.EsternoLogic.vistaGeneratore(generatore)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Scheda)
                .border(1.dp, Bordo, RoundedCornerShape(13.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.padding(top = 3.dp).size(13.dp)
                        .clip(CircleShape)
                        .background(
                            when (vista.fascia) {
                                Fascia.VERDE -> Verde
                                Fascia.AMBRA -> Ambra
                                Fascia.ROSSO -> Rosso
                                Fascia.GRIGIO -> TestoMuto
                            }
                        )
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    "Generatore di pacchetti",
                    style = MaterialTheme.typography.titleMedium, fontSize = 17.sp,
                    color = Color.White, modifier = Modifier.weight(1f)
                )
                Text(
                    vista.titoloStato, fontSize = 12.sp,
                    color = when (vista.fascia) {
                        Fascia.VERDE -> Verde
                        Fascia.AMBRA -> Ambra
                        Fascia.ROSSO -> Rosso
                        Fascia.GRIGIO -> TestoMuto
                    },
                )
            }
            vista.righe.forEach { (chiave, valore) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(chiave, style = MaterialTheme.typography.bodyMedium, color = TestoMuto, modifier = Modifier.weight(1f))
                    Text(valore, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
            }
            vista.nota?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto)
            }
        }
        // Sintesi motori + freschezza (mockup 80).
        if (motori == null) {
            Text(
                "Lettura motori non riuscita: nessuna riga mostrata.",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        } else {
            Text(it.yoghi.control.core.EsternoLogic.sintesiMotori(motori).second)
            it.yoghi.control.core.EsternoLogic.totaleTokenMotori(motori)?.let { tot ->
                Text(
                    "Token gestiti nelle 24 h: ${it.yoghi.control.core.SaluteLogic.esatto(tot)}",
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            if (lettoAtEpochMs > 0L) {
                Text(
                    "Dati aggiornati alle ${oraEvidenza(lettoAtEpochMs)}",
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            motori.forEach { m ->
                val fasciaM = when (m.stato) {
                    "libero" -> Fascia.VERDE
                    "debole", "saturo" -> Fascia.AMBRA
                    "caduto" -> Fascia.ROSSO
                    else -> when (m.attivo) {
                        true -> Fascia.VERDE
                        false -> Fascia.ROSSO
                        null -> Fascia.GRIGIO
                    }
                }
                val parola = when (m.stato) {
                    "libero" -> "Libero"
                    "debole" -> "Debole"
                    "saturo" -> "Saturo"
                    "caduto" -> "Caduto"
                    else -> when (m.attivo) {
                        true -> "Libero"
                        false -> "Caduto"
                        null -> "Sconosciuto"
                    }
                }
                val url = it.yoghi.control.core.EsternoLogic.urlMotore(m.motore)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 58.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Scheda)
                        .border(1.dp, Bordo, RoundedCornerShape(13.dp))
                        .clickable(enabled = url != null) {
                            url?.let {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse(it)
                                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        Modifier.padding(top = 3.dp).size(13.dp)
                            .clip(CircleShape)
                            .background(
                                when (fasciaM) {
                                    Fascia.VERDE -> Verde
                                    Fascia.AMBRA -> Ambra
                                    Fascia.ROSSO -> Rosso
                                    Fascia.GRIGIO -> TestoMuto
                                }
                            )
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.nome, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
                        Text(it.yoghi.control.core.EsternoLogic.notaMotore(m), style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto)
                    }
                    Text(
                        parola, fontSize = 13.sp,
                        color = when (fasciaM) {
                            Fascia.VERDE -> Verde
                            Fascia.AMBRA -> Ambra
                            Fascia.ROSSO -> Rosso
                            Fascia.GRIGIO -> TestoMuto
                        },
                    )
                    Text(" ›", fontSize = 15.sp, color = TestoMuto)
                }
            }
        }
    }
}

@Composable
private fun SchermataLinee(
    righe: List<LineeLogic.RigaLinea>,
    presenti: Boolean,
    lettoAtEpochMs: Long = 0L,
    onApriDettaglio: (LineeLogic.RigaLinea) -> Unit = {},
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Linee", infoAperta) { infoAperta = !infoAperta }
        Text(LineeLogic.testoSintesi(righe))
        if (lettoAtEpochMs > 0L) {
            Text(
                "Dati aggiornati alle ${oraEvidenza(lettoAtEpochMs)}",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Evidenze grezze della seconda passata dell'editore sedi (file di stato delle linee), pubblicate da GET /stato-linee. L'editore non interpreta: lo stato lo deriva l'app.",
                "Tempi" to "In corso = un fatto entro 24 ore. Scaduta = il prossimo atteso è passato senza un fatto più recente. Una linea ferma per sua dichiarazione non è mai «scaduta».",
                "Cosa non vedi qui" to "Il lavoro dentro ogni linea: stati, fronti e ritorni stanno nelle sedi e nel registro, non in questa vetrina."
            ))
        }
        if (!presenti) {
            Text(
                "Lettura linee non riuscita: nessuna riga mostrata.",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        righe.forEach { riga -> RigaLinea(riga, onDettaglio = { onApriDettaglio(riga) }) }
    }
}

@Composable
private fun RigaLinea(riga: LineeLogic.RigaLinea, onDettaglio: () -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 58.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Scheda)
            .border(1.dp, Bordo, RoundedCornerShape(13.dp))
            .clickable(onClick = onDettaglio)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        // Nota aspetto chat 4 su 0.21: LED allineato alla riga del nome
        // (come nelle liste Guardie), non centrato in verticale.
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(
                    when (riga.fascia) {
                        Fascia.VERDE -> Verde
                        Fascia.AMBRA -> Ambra
                        Fascia.ROSSO -> Rosso
                        Fascia.GRIGIO -> GrigioLed
                    }
                )
        )
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(riga.nome, style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White, maxLines = 1)
            val testa = listOfNotNull(
                riga.statoTesto,
                riga.proprietario?.let { "proprietario: $it" },
            ).joinToString(" · ")
            Text(testa, style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto)
            if (riga.ultimoFatto != null) {
                Text(
                    "Ultimo fatto: ${riga.ultimoFatto} · ${oraEvidenza(riga.ultimoFattoAtEpochMs)}" +
                        (riga.ultimoFattoFonte?.let { " · fonte: $it" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            } else {
                Text(
                    "Ultimo fatto: mai registrato",
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            riga.prossimoAtteso?.let { atteso ->
                Text(
                    "Prossimo atteso: $atteso" + (riga.prossimoAttesoAtEpochMs?.let { " · ${oraEvidenza(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
            riga.ultimoVerdetto?.let { verdetto ->
                Text(
                    "Ultimo verdetto: $verdetto" + (riga.ultimoVerdettoAtEpochMs?.let { " · ${oraEvidenza(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
                )
            }
        }
    }
}

/**
 * L-TAP-DETTAGLIO · Scheda di una singola voce: tutti i campi che la
 * fonte espone (DettaglioLogic), etichetta sopra e valore sotto come la
 * tab Sedi della vista sviluppatore. Indietro torna alla schermata di
 * origine, dichiarata nel titolo del ritorno.
 */
@Composable
private fun SchermataDettaglio(
    dettaglio: it.yoghi.control.core.DettaglioLogic.Dettaglio?,
    nomeOrigine: String,
    onIndietro: () -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Text(
            "‹ $nomeOrigine", color = Verde,
            modifier = Modifier.clickable { onIndietro() }
        )
        if (dettaglio == null) {
            Text("Dettaglio non disponibile", color = TestoMuto)
            return@Column
        }
        Text(
            dettaglio.titolo,
            style = MaterialTheme.typography.titleLarge, fontSize = 20.sp, color = Color.White,
        )
        dettaglio.righe.forEach { r ->
            Column(Modifier.fillMaxWidth()) {
                Text(r.etichetta, fontSize = 12.sp, color = TestoMuto)
                Text(r.valore, fontSize = 14.sp, color = Color.White)
            }
        }
    }
}


/** Registro sblocchi sviluppatore (Tappa 2): righe «epoch|metodo|esito»
 *  nelle preferenze dell'app (classe procedura, ricostruibile). */
private fun registraSblocco(context: Context, metodo: String, esito: String) {
    runCatching {
        val prefs = context.getSharedPreferences("sblocchi_sviluppatore", Context.MODE_PRIVATE)
        val righe = (prefs.getString("righe", "") ?: "").split("\n").filter { it.isNotBlank() }
        val nuova = it.yoghi.control.core.SbloccoLogic.rigaRegistro(System.currentTimeMillis(), metodo, esito)
        prefs.edit().putString("righe", (righe + nuova).takeLast(50).joinToString("\n")).apply()
    }
}

private fun leggiRegistroSblocchi(context: Context): List<String> =
    runCatching {
        val prefs = context.getSharedPreferences("sblocchi_sviluppatore", Context.MODE_PRIVATE)
        (prefs.getString("righe", "") ?: "").split("\n").filter { it.isNotBlank() }.map { riga ->
            val parti = riga.split("|")
            val quando = parti.getOrNull(0)?.toLongOrNull()?.let {
                java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.ITALY).format(java.util.Date(it))
            } ?: "?"
            "$quando · via ${parti.getOrNull(1) ?: "?"} · ${parti.getOrNull(2) ?: ""}"
        }.reversed()
    }.getOrDefault(emptyList())

/**
 * Tappa 2 · Schermata Approvazioni (mockup 75, specifica vincolante):
 * schede tipo ricevuta — COSA / PERCHÉ / CHI LO CHIEDE in parole semplici,
 * due scelte grandi SÌ/NO. L'app registra la decisione; non esegue.
 * Senza risposta la richiesta resta in attesa: niente parte da solo.
 */
/** Colore di una fascia per LED, bordi e parole di stato (L-SALUTE). */
private fun coloreFascia(f: Fascia): Color = when (f) {
    Fascia.VERDE -> Verde
    Fascia.AMBRA -> Ambra
    Fascia.ROSSO -> Rosso
    Fascia.GRIGIO -> GrigioLed
}

/**
 * L-SALUTE · Schermata «Salute del sistema» (mockup 83 approvato da
 * Nicola il 2027-01-02). Schermata SINGOLA per specifica vincolante:
 * NIENTE scorrimento — se il contenuto cresce, i caratteri sono gia
 * piccoli per disegno. Le righe portano alle schermate esistenti.
 */
/**
 * L-SALUTE · Salute del sistema — layout ESSENZIALE (mockup 84 base e
 * 85 notturno, approvati da Nicola il 2027-01-02, SPECIFICA VINCOLANTE;
 * sostituiscono il mockup 83 bocciato): solo dati e controlli, righe
 * piatte etichetta/valore, segnale unico in testa, niente scorrimento.
 * Swipe orizzontale sui riquadri TOKEN e LAVORO: finestra 24 ore <->
 * notturno 00:00-06:00 (puntini e titolo dicono la finestra attiva).
 * Problemi aperti = snapshot attuale in entrambe le finestre.
 */
@Composable
private fun SchermataSalute(
    contatori: it.yoghi.control.core.ContatoriSalute?,
    sintesi: it.yoghi.control.core.SaluteLogic.Sintesi,
    problemi: List<String>,
    righeLineeSalute: List<LineeLogic.RigaLinea>,
    lineePresenti: Boolean,
    motori: List<it.yoghi.control.core.AiEsterna>?,
    generatore: it.yoghi.control.core.GeneratoreStato?,
    approvazioniInAttesa: List<it.yoghi.control.core.Approvazione>?,
    lettoAtEpochMs: Long,
    onOpen: (Schermata) -> Unit,
) {
    val attese = approvazioniInAttesa ?: emptyList()
    // Tre finestre (mockup 86): 0 ORARIO - 1 GIORNO (base) - 2 NOTTE.
    // Swipe LINEARE: dito a sinistra = finestra dopo, a destra =
    // finestra prima, alle estremita il gesto si ferma; il puntino
    // pieno si sposta nella direzione del dito.
    var finestra by remember { mutableStateOf(1) }
    var trascina by remember { mutableStateOf(0f) }
    val gestoFinestra = Modifier.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { trascina = 0f },
            onDragEnd = {
                if (trascina < -60f && finestra < 2) finestra++
                if (trascina > 60f && finestra > 0) finestra--
            },
        ) { _, quantita -> trascina += quantita }
    }
    val finSalute = SaluteLogic.Finestra.values()[finestra]
    val puntini = when (finestra) { 0 -> "\u25CF \u25CB \u25CB"; 2 -> "\u25CB \u25CB \u25CF"; else -> "\u25CB \u25CF \u25CB" }
    val oreOra = SaluteLogic.oreFinestraOra(contatori)
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Salute del sistema", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.weight(1f))
            Text(
                if (lettoAtEpochMs > 0L) "aggiornato ${oraEvidenza(lettoAtEpochMs)}" else "non ancora letto",
                fontSize = 10.5.sp, color = TestoMuto,
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(12.dp).clip(CircleShape).background(coloreFascia(sintesi.fascia)))
            Spacer(Modifier.size(9.dp))
            Text(sintesi.titolo, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(" · ${sintesi.dettaglio}", fontSize = 11.sp, color = TestoMuto)
        }
        EtichettaSezioneSalute(when (finSalute) {
            SaluteLogic.Finestra.ORA -> "TOKEN · ORA IN CORSO" + (oreOra?.let { " $it" } ?: "")
            SaluteLogic.Finestra.NOTTE -> "TOKEN · NOTTURNO 00:00–06:00"
            SaluteLogic.Finestra.GIORNO -> "TOKEN · ULTIME 24 ORE"
        }, puntini)
        Column(gestoFinestra) {
            SaluteLogic.righeToken(contatori, motori, finSalute, attese.isNotEmpty()).forEach { r -> RigaKVSalute(r) }
        }
        EtichettaSezioneSalute(when (finSalute) {
            SaluteLogic.Finestra.ORA -> "LAVORO · ORA IN CORSO" + (oreOra?.let { " $it" } ?: "")
            SaluteLogic.Finestra.NOTTE -> "LAVORO · NOTTURNO 00:00–06:00"
            SaluteLogic.Finestra.GIORNO -> "LAVORO · ULTIME 24 ORE"
        }, puntini)
        Column(gestoFinestra) {
            SaluteLogic.righeLavoro(contatori, problemi, finSalute).forEach { r -> RigaKVSalute(r) }
        }
        if (attese.isNotEmpty()) {
            EtichettaSezioneSalute("ASPETTA TE", null)
            Box(
                Modifier.fillMaxWidth()
                    .drawBehind { drawRect(Ambra, size = Size(3.dp.toPx(), size.height)) }
                    .clickable { onOpen(Schermata.APPROVAZIONI) }
                    .padding(start = 10.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Column {
                    Row {
                        Text(
                            if (attese.size == 1) "1 richiesta in attesa" else "${attese.size} richieste in attesa",
                            fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                        )
                        Text(" · VAI ›", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Ambra)
                    }
                    Text(
                        "${attese.first().titoloCosa} · in Approvazioni",
                        fontSize = 10.5.sp, color = TestoMuto,
                    )
                }
            }
        }
        EtichettaSezioneSalute("LINEE", null)
        if (problemi.isNotEmpty()) {
            RigaLineaSalute(
                fascia = Fascia.AMBRA,
                titolo = "Problemi aperti",
                dettaglio = problemi.joinToString(" · "),
                parola = problemi.size.toString(),
            ) { onOpen(Schermata.PRESIDI) }
        }
        // Tre riquadri piccoli verticali (ordine di Nicola
        // 2027-01-02 14:00): Linee - Motori - Generatore compattati
        // in una riga di riquadri; il dettaglio resta a un tocco,
        // nelle schermate di arrivo. La riga Problemi resta intera
        // sopra i riquadri (regola chat 4: nomi visibili).
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            if (lineePresenti) {
                val attive = righeLineeSalute.count { it.stato == LineeLogic.StatoLinea.IN_CORSO }
                RiquadroSalute(
                    Modifier.weight(1f),
                    LineeLogic.fasciaHome(righeLineeSalute),
                    "Linee", "$attive/${righeLineeSalute.size}", null,
                ) { onOpen(Schermata.LINEE) }
            }
            if (motori != null) {
                val sintesiMotori = it.yoghi.control.core.EsternoLogic.sintesiMotori(motori)
                val parola = it.yoghi.control.core.EsternoLogic.parolaMotori(motori)
                val parti = parola.split(" ")
                RiquadroSalute(
                    Modifier.weight(1f),
                    sintesiMotori.first,
                    "Motori", parti.first(),
                    if (parti.size > 1) parti.drop(1).joinToString(" ") else null,
                ) { onOpen(Schermata.ESTERNO) }
            }
            val vistaG = it.yoghi.control.core.EsternoLogic.vistaGeneratore(generatore)
            RiquadroSalute(
                Modifier.weight(1f),
                vistaG.fascia,
                "Generatore",
                when {
                    generatore == null -> "—"
                    generatore.attivo -> "ATTIVO"
                    else -> "FERMO"
                },
                generatore?.pacchettiEmessi?.let { "$it pacchetti" },
            ) { onOpen(Schermata.ESTERNO) }
        }
        if (!lineePresenti) {
            Text("Lettura non riuscita", fontSize = 12.sp, color = TestoMuto)
        }
    }
}

@Composable
private fun EtichettaSezioneSalute(testo: String, puntini: String?) {
    Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 1.dp)) {
        Text(testo, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = TestoMuto,
            modifier = Modifier.weight(1f))
        if (puntini != null) {
            Text(puntini, fontSize = 10.sp, color = TestoMuto)
        }
    }
}

@Composable
private fun RigaKVSalute(r: SaluteLogic.RigaKV) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (r.piccola) 1.5.dp else 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            r.etichetta, fontSize = if (r.piccola) 10.5.sp else 11.5.sp,
            color = if (r.piccola) TestoMuto else TestoChiaro,
            modifier = Modifier.weight(1f), maxLines = 1,
        )
        Text(
            r.valore, fontSize = if (r.piccola) 11.sp else 11.5.sp, fontWeight = FontWeight.Bold,
            maxLines = 1,
            color = when {
                r.verde && r.valore != "—" -> Verde
                r.ambra -> Ambra
                else -> Color.White
            },
        )
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(BordoTenue))
}

@Composable
private fun RiquadroSalute(
    modifier: Modifier,
    fascia: Fascia,
    titolo: String,
    valore: String,
    sotto: String?,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(Scheda)
            .border(1.dp, Bordo, RoundedCornerShape(11.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(coloreFascia(fascia)))
        Text(titolo, fontSize = 10.sp, color = TestoMuto)
        Text(valore, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
        if (sotto != null) {
            Text(sotto, fontSize = 9.5.sp, color = TestoMuto, maxLines = 1)
        }
    }
}

@Composable
private fun RigaLineaSalute(fascia: Fascia, titolo: String, dettaglio: String, parola: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(11.dp).clip(CircleShape).background(coloreFascia(fascia)))
        Spacer(Modifier.size(9.dp))
        Column(Modifier.weight(1f)) {
            Text(titolo, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(dettaglio, fontSize = 10.sp, color = TestoMuto, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(parola, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = coloreFascia(fascia))
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(BordoTenue))
}

@Composable
private fun SchermataApprovazioni(
    inAttesa: List<it.yoghi.control.core.Approvazione>,
    recenti: List<it.yoghi.control.core.Approvazione>,
    presenti: Boolean,
    onDecisione: (String, String, (Boolean) -> Unit) -> Unit,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Approvazioni", infoAperta) { infoAperta = !infoAperta }
        Text(
            if (presenti) "Le cose che aspettano una tua parola · ${inAttesa.size} in attesa"
            else "Le cose che aspettano una tua parola · lettura non riuscita"
        )
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Coda letta da GET /approvazioni: le richieste le scrivono gli agenti col loro canale, la decisione la registri solo tu da qui.",
                "Cosa succede dopo" to "La tua decisione resta scritta nella coda: la sede che l'ha chiesta la legge e la esegue lei. Da qui non parte niente da solo.",
                "Cosa non vedi qui" to "I dettagli tecnici delle richieste: stanno nelle sedi che le hanno chieste."
            ))
        }
        if (!presenti) {
            Text(
                "Lettura della coda non riuscita: nessuna richiesta mostrata.",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        inAttesa.forEach { appr ->
            var inCorso by remember(appr.id) { mutableStateOf(false) }
            var esitoLocale by remember(appr.id) { mutableStateOf<String?>(null) }
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Scheda, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("COSA SI CHIEDE", fontSize = 11.sp, color = TestoMuto)
                Text(appr.titoloCosa, fontSize = 16.sp, color = Color.White)
                appr.perche?.let {
                    Text("PERCHÉ", fontSize = 11.sp, color = TestoMuto)
                    Text(it, fontSize = 13.sp, color = Color.White)
                }
                Text(
                    "CHI LO CHIEDE · ${appr.richiedente ?: "sede non dichiarata"}" +
                        (appr.creataAtEpochMs?.let { " · ${oraEvidenza(it)}" } ?: ""),
                    fontSize = 12.sp, color = TestoMuto
                )
                appr.notaCosto?.let {
                    Text("Costo dichiarato: $it", fontSize = 12.sp, color = TestoMuto)
                }
                if (esitoLocale == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(
                            onClick = {
                                inCorso = true
                                onDecisione(appr.id, "accolta") { ok ->
                                    if (!ok) { inCorso = false; esitoLocale = "Registrazione non riuscita: riprova." }
                                }
                            },
                            enabled = !inCorso,
                            modifier = Modifier.weight(1f)
                        ) { Text("SÌ") }
                        Button(
                            onClick = {
                                inCorso = true
                                onDecisione(appr.id, "respinta") { ok ->
                                    if (!ok) { inCorso = false; esitoLocale = "Registrazione non riuscita: riprova." }
                                }
                            },
                            enabled = !inCorso,
                            modifier = Modifier.weight(1f)
                        ) { Text("NO") }
                    }
                    if (inCorso) {
                        Text("Decisione in registrazione…", fontSize = 12.sp, color = TestoMuto)
                    }
                } else {
                    Text(esitoLocale!!, fontSize = 13.sp, color = Color.White)
                }
            }
        }
        if (inAttesa.isEmpty() && presenti) {
            Text(
                "Niente in attesa. Se non rispondi a una richiesta, resta qui: niente parte da solo.",
                style = MaterialTheme.typography.bodyMedium, fontSize = 13.sp, color = TestoMuto,
            )
        }
        if (recenti.isNotEmpty()) {
            Text("Decise negli ultimi 7 giorni", style = MaterialTheme.typography.titleMedium, fontSize = 16.sp, color = Color.White)
            recenti.forEach { appr ->
                val parola = when (appr.stato) {
                    "accolta" -> "SÌ"
                    "respinta" -> "NO"
                    "scaduta" -> "Scaduta senza risposta"
                    else -> appr.stato
                }
                Text(
                    "$parola · ${appr.titoloCosa}" +
                        (appr.decisaAtEpochMs?.let { " · ${oraEvidenza(it)}" } ?: ""),
                    fontSize = 13.sp, color = TestoMuto
                )
            }
        }
    }
}

/**
 * Tappa 3 · Riaccensione guidata (mockup 76, specifica vincolante):
 * 7 passi numerati con stato in parole. I segnali sono quelli leggibili
 * dall'app (sessione, pacchetti installati, ponte che risponde); i passi
 * senza segnale (5 consenso, 6 Fitbit) non vengono mai dipinti FATTO.
 * La schermata «Mondo riacceso» (77) arriva col lotto del Registro come
 * dato: qui la logica mondoRiacceso() esiste gia in BootstrapLogic.
 */
@Composable
private fun SchermataTelefonoNuovo(dati: DatiLetti?) {
    val context = LocalContext.current
    var ponteRisponde by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val client = it.yoghi.control.bridge.PonteRemoteClient(context)
        try {
            ponteRisponde = client.connetti() &&
                withContext(Dispatchers.IO) { client.remoteState() } != null
        } catch (e: Exception) {
            ponteRisponde = false
        } finally {
            client.chiudi()
        }
    }
    val segnali = remember(dati, ponteRisponde) {
        val apps = dati?.manifesto?.apps?.filter { it.packageName != "it.yoghi.control" }
            ?: emptyList()
        val installate = apps.count { entry ->
            runCatching {
                context.packageManager.getPackageInfo(entry.packageName, 0)
            }.isSuccess
        }
        it.yoghi.control.core.SegnaliBootstrap(
            accessoFatto = dati != null && dati.serveAccesso != true,
            remoteInstallato = runCatching {
                context.packageManager.getPackageInfo("it.yoghi.remote", 0)
            }.isSuccess,
            ponteRisponde = ponteRisponde,
            altreAppInstallate = installate,
            altreAppTotali = apps.size,
            consensoAccessibilitaNoto = false,
            controlloFinaleFatto = false,
        )
    }
    val passi = remember(segnali) { it.yoghi.control.core.BootstrapLogic.passi(segnali) }
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        var infoAperta by remember { mutableStateOf(false) }
        TestataInfo("Telefono nuovo", infoAperta) { infoAperta = !infoAperta }
        Text("Riaccensione guidata · ${it.yoghi.control.core.BootstrapLogic.sintesi(passi)}")
        if (infoAperta) {
            PannelloInfo(listOf(
                "Fonti" to "Ogni passo si legge da un segnale vero del telefono: accesso dalla sessione, app dai pacchetti installati, Remote dal ponte che risponde.",
                "Cosa non vedi qui" to "Il consenso accessibilità e il collegamento Fitbit non hanno un segnale leggibile dall'app: restano dichiarati come passi da fare, mai dati per fatti."
            ))
        }
        passi.forEach { passo ->
            // Colori da mockup 76 approvato: FATTO verde, IN CORSO BLU
            // (colore dedicato di questa schermata, distinto dall'ambra),
            // SERVE IL TUO TOCCO ambra, DA FARE grigio.
            val (parola, colorePasso) = when (passo.stato) {
                it.yoghi.control.core.StatoPasso.FATTO -> "FATTO" to Verde
                it.yoghi.control.core.StatoPasso.IN_CORSO -> "IN CORSO" to Color(0xFF4D7CE8)
                it.yoghi.control.core.StatoPasso.SERVE_TUO_TOCCO -> "SERVE IL TUO TOCCO" to Ambra
                it.yoghi.control.core.StatoPasso.DA_FARE -> "DA FARE" to GrigioLed
            }
            // Forma da giudizio chat 4 sulla finestra 0.30: LED allineato
            // alla PRIMA riga (alto), titolo sulle sue righe e stato
            // ancorato in alto a destra fuori dal flusso, scheda del passo
            // «serve il tuo tocco» con bordo ambra e «Fallo ora» grande
            // a tutta larghezza e ambra, come nel mockup 76.
            val serveTocco = passo.stato == it.yoghi.control.core.StatoPasso.SERVE_TUO_TOCCO
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Scheda, RoundedCornerShape(16.dp))
                    .then(
                        if (serveTocco) Modifier.border(1.dp, Ambra, RoundedCornerShape(16.dp))
                        else Modifier
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier.padding(top = 3.dp).size(13.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(colorePasso)
                    )
                    Spacer(Modifier.size(10.dp))
                    // Layout prescritto dalla chat 4: titolo sulle sue
                    // righe a larghezza propria, stato ANCORATO in alto
                    // a destra, fuori dal flusso del titolo.
                    Text(
                        "${passo.numero} · ${passo.titolo}",
                        fontSize = 15.sp, color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    Text(parola, fontSize = 12.sp, color = colorePasso, maxLines = 1)
                }
                Text(passo.dettaglio, fontSize = 13.sp, color = TestoMuto)
                if (serveTocco) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Ambra, contentColor = Color(0xFF1A1206)
                        )
                    ) { Text("Fallo ora", fontSize = 16.sp) }
                }
            }
        }
    }
}
