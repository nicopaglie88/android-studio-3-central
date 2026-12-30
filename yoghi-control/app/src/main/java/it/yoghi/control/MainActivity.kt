package it.yoghi.control

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import it.yoghi.control.core.AggiornamentiLogic
import it.yoghi.control.core.CaricamentoController
import it.yoghi.control.core.CoreLogic
import it.yoghi.control.core.DatiLetti
import it.yoghi.control.core.EsitoPassoSessione
import it.yoghi.control.core.Fascia
import it.yoghi.control.core.PresidiLogic
import it.yoghi.control.core.SessioneFlow
import it.yoghi.control.core.SessioneStore
import kotlinx.coroutines.Dispatchers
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

private enum class Schermata { HOME, REMOTE, AGGIORNAMENTI, PRESIDI, SEDI, IMPOSTAZIONI, SVILUPPATORE, ACCESSO }


/** Versioni installate lette da PackageManager: packageName → versionCode (assente = non installata). */
private fun versioniInstallate(context: Context, packages: List<String>): Map<String, Long> =
    packages.mapNotNull { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0).longVersionCode }
            .getOrNull()?.let { pkg to it }
    }.toMap()

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = SchemaScuro) {
                Surface(modifier = Modifier.fillMaxSize(), color = Sfondo) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) { YoghiApp() }
                }
            }
        }
    }
}

@Composable
private fun YoghiApp() {
    var schermata by remember { mutableStateOf(Schermata.HOME) }
    // L1 collegato (giro 11:11): sessione propria YOGHI → trasporto → parser → UI.
    val context = LocalContext.current
    val controller = remember { CaricamentoController(SessioneStore(context)) }
    val scope = rememberCoroutineScope()
    var dati by remember { mutableStateOf<DatiLetti?>(null) }
    var caricamento by remember { mutableStateOf(false) }
    var testoAccesso by remember { mutableStateOf<String?>(null) }

    fun ricarica() {
        if (caricamento) return
        caricamento = true
        scope.launch {
            dati = withContext(Dispatchers.IO) { controller.carica(System.currentTimeMillis()) }
            caricamento = false
        }
    }
    LaunchedEffect(Unit) { ricarica() }

    val nowMs = System.currentTimeMillis()
    val righeAggiornamenti = remember(dati) {
        dati?.manifesto?.let { mf ->
            AggiornamentiLogic.righeDaManifesto(
                mf,
                versioniInstallate(context, mf.apps.map { it.packageName }),
                nowMs,
            )
        } ?: emptyList()
    }
    val manifestoFresco = dati?.manifesto?.let {
        CoreLogic.cachePuoDichiarareAggiornato(it.generatedAtEpochMs, nowMs)
    } ?: false
    val righePresidi = remember(dati) {
        dati?.presidi?.let { PresidiLogic.righe(it, nowMs) } ?: emptyList()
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
                VoceBarra("⚙", "Impostaz.", schermata == Schermata.IMPOSTAZIONI, Modifier.weight(1f)) { schermata = Schermata.IMPOSTAZIONI }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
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
                        else -> PresidiLogic.testoSintesi(PresidiLogic.sintesi(righePresidi))
                    },
                    serveAccesso = dati?.serveAccesso == true,
                    onAccesso = { schermata = Schermata.ACCESSO },
                )
                Schermata.REMOTE -> TestoFonteNonCollegata(
                    "Yoghi Remote",
                    "Stato da /presidi (Guardia: ultimo contatto e fascia) finché il canale locale L-EXT4 non è consegnato; schermata completa a canale presente (SPECIFICHE §8)."
                )
                Schermata.AGGIORNAMENTI -> SchermataAggiornamenti(
                    righe = righeAggiornamenti,
                    manifestoFresco = manifestoFresco,
                    testoLettura = dati?.testoAggiornamenti ?: "Lettura non ancora eseguita",
                )
                Schermata.PRESIDI -> SchermataPresidi(
                    righe = righePresidi,
                    testoLettura = dati?.testoPresidi ?: "Lettura non ancora eseguita",
                )
                Schermata.SEDI -> TestoFonteNonCollegata(
                    "Sedi di lavoro",
                    "Schermata presente come da mockup 56; i dati veri arrivano col lotto L7, dopo L-EXT5 della chat 2 (tabella stato_sedi + canale). Finché la fonte non c'è: nessun LED dipinto, stato non leggibile dichiarato."
                )
                Schermata.IMPOSTAZIONI -> SchermataImpostazioni(
                    onSviluppatore = { schermata = Schermata.SVILUPPATORE },
                )
                Schermata.SVILUPPATORE -> TestoFonteNonCollegata(
                    "Sviluppatore",
                    "Accesso PIN/biometria e tab per sistema: lotto L5. Nessuna funzione attiva in questa build di costruzione."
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

/** Quadrone home (mockup 53): scheda #1B2331, bordo #2A3549, raggio 16, altezza 74, LED 16. */
@Composable
private fun Quadrone(nome: String, statoTesto: String, fascia: Fascia, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Scheda)
            .border(1.dp, Bordo, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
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
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(nome, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Text(statoTesto, style = MaterialTheme.typography.bodyMedium, color = TestoMuto)
        }
        Text("›", color = TestoMuto, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun VoceBarra(icona: String, etichetta: String, attiva: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier.clickable(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(icona, color = if (attiva) Verde else TestoMuto)
        Text(etichetta, color = if (attiva) Verde else TestoMuto, style = MaterialTheme.typography.labelSmall)
    }
}

/** Impostazioni (mockup 57): account, riga discreta sviluppatore (PIN/impronta = L5), informazioni. */
@Composable
private fun SchermataImpostazioni(onSviluppatore: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Impostazioni", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Quadrone("Account", "Stesso account di EVO · esci dalla schermata di accesso", Fascia.GRIGIO) {}
        Quadrone("🔧 Vista sviluppatore", "Diagnostica e dati grezzi, per Yoghi — chiede PIN o impronta (lotto L5)", Fascia.GRIGIO) { onSviluppatore() }
        Quadrone("Informazioni", "YOGHI · costruita da Yoghi", Fascia.GRIGIO) {}
    }
}

@Composable
private fun HomeCruscotto(
    onOpen: (Schermata) -> Unit,
    fasciaAggiornamenti: Fascia,
    testoAggiornamenti: String,
    fasciaPresidi: Fascia,
    testoPresidi: String,
    serveAccesso: Boolean,
    onAccesso: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Componenti v1 (SPECIFICHE §8): elenco estendibile come il registro app.
        // Remote resta GRIGIO dichiarato: la sua fascia vera (Guardia) è nelle
        // righe Presidi finché L-EXT4 non è consegnato — mai un LED dipinto.
        Quadrone("Yoghi Remote", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.REMOTE) }
        Quadrone("Aggiornamenti", testoAggiornamenti, fasciaAggiornamenti) { onOpen(Schermata.AGGIORNAMENTI) }
        Quadrone("Presidi", testoPresidi, fasciaPresidi) { onOpen(Schermata.PRESIDI) }
        // Sedi (mockup 53/56): presente in home; LED GRIGIO onesto finché L7/L-EXT5
        // non consegnano la fonte vera — mai un colore dipinto.
        Quadrone("Sedi di lavoro", "Stato non ancora letto", Fascia.GRIGIO) { onOpen(Schermata.SEDI) }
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
 * Il pulsante «Aggiorna» NON è ancora disegnato: la sua azione resta
 * inattiva finché L-EXT4 (canale locale Remote) non è consegnato (D3).
 */
@Composable
private fun SchermataAggiornamenti(
    righe: List<AggiornamentiLogic.RigaAggiornamento>,
    manifestoFresco: Boolean,
    testoLettura: String,
) {
    val sintesi = AggiornamentiLogic.sintesi(righe, manifestoFresco)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Aggiornamenti", style = MaterialTheme.typography.headlineSmall)
        Text(AggiornamentiLogic.testoSintesi(sintesi))
        Text(
            "Fonte: manifesto GET /aggiornamenti (L-EXT1 attivo lato canale). $testoLettura.",
            color = TestoMuto
        )
        righe.forEach { riga ->
            Quadrone(riga.displayName, riga.testoVersioni ?: "Versione non leggibile", riga.fascia) {}
        }
    }
}

/**
 * L4 · Presidi — presentazione collegata a PresidiLogic, con righe dal
 * client L1 (PresidiParser + PresidiLogic.righe). Senza lettura la sintesi
 * resta «Stato non verificabile», mai «Tutto in regola» a vuoto.
 */
@Composable
private fun SchermataPresidi(
    righe: List<PresidiLogic.RigaPresidio>,
    testoLettura: String,
) {
    val sintesi = PresidiLogic.sintesi(righe)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Presidi", style = MaterialTheme.typography.headlineSmall)
        Text(PresidiLogic.testoSintesi(sintesi))
        Text(
            "Fonte: GET /presidi (L-EXT2 attivo lato canale). $testoLettura.",
            color = TestoMuto
        )
        righe.forEach { riga ->
            Quadrone(
                riga.titolo,
                listOfNotNull(riga.dettaglio, riga.testoScadenza).joinToString(" · "),
                riga.fascia
            ) {}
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
