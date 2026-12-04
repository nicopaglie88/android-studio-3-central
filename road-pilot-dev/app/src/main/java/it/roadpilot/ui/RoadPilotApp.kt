package it.roadpilot.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.roadpilot.vehicle.Mg3HybridPlusProfile
import it.roadpilot.location.GpsFix
import it.roadpilot.location.GpsLocationState
import it.roadpilot.location.accuracyLabel
import it.roadpilot.location.coordinateLabel
import it.roadpilot.location.headingLabel
import it.roadpilot.location.rememberGpsLocationState
import it.roadpilot.location.speedLabel
import it.roadpilot.location.updateTimeLabel

@Composable
fun RoadPilotApp() {
    var selected by remember { mutableStateOf("Cockpit") }
    val (gps, requestLocationPermission) = rememberGpsLocationState()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D151D)) {
                listOf("Cockpit", "Navigazione", "Avvisi", "Impostazioni").forEach { item ->
                    val icon = when (item) {
                        "Cockpit" -> Icons.Rounded.Dashboard
                        "Navigazione" -> Icons.Rounded.Navigation
                        "Avvisi" -> Icons.Rounded.NotificationsActive
                        else -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = selected == item,
                        onClick = { selected = item },
                        icon = { Icon(icon, contentDescription = item) },
                        label = { Text(item, fontSize = 10.sp) }
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("ROADPILOT", color = MaterialTheme.colorScheme.primary,
                            fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text(selected, fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(shape = RoundedCornerShape(50), color = if (gps.fix != null) Color(0xFF17242E) else Color(0xFF352C20)) {
                        Row(Modifier
                            .clickable(enabled = !gps.hasPermission) { requestLocationPermission() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.GpsFixed, null,
                                tint = if (gps.fix != null) Color(0xFF65D6A5) else Color(0xFFFFC16C),
                                modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(when {
                                gps.fix != null -> "Posizione attiva"
                                gps.hasPermission -> "Ricerca GPS"
                                else -> "Attiva posizione"
                            }, fontSize = 12.sp)
                        }
                    }
                }
            }
            if (selected == "Impostazioni") item { OfflineMapImportCard() }
            if (selected == "Cockpit") item { WeatherOutlookCard() }
            item { CockpitCard(gps, requestLocationPermission) }
            item { VehicleCompatibilityCard() }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard("METEO", "—°", "In attesa dati", Modifier.weight(1f), Icons.Rounded.Cloud)
                    MetricCard("VELOCITÀ", gps.fix?.speedLabel() ?: "—", gps.fix?.accuracyLabel() ?: "In attesa del fix GPS", Modifier.weight(1f), Icons.Rounded.Speed)
                }
            }
            item {
                SectionTitle("SICUREZZA STRADALE", "Avvisi da fonti verificate")
                Surface(color = Color(0xFF17212A), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlertLine(Icons.Rounded.CameraAlt, "Postazioni di controllo", "Database da collegare", Color(0xFFFFC16C))
                        HorizontalDivider(color = Color(0xFF2A3945))
                        AlertLine(Icons.Rounded.Traffic, "Semafori e ZTL", "Copertura da verificare", Color(0xFF7BC8F2))
                        HorizontalDivider(color = Color(0xFF2A3945))
                        AlertLine(Icons.Rounded.WarningAmber, "Pericoli e lavori", "Avvisi in tempo reale da integrare", Color(0xFFFF8C76))
                    }
                }
            }
            item {
                SectionTitle("MULTIMEDIA", "Controlli del telefono")
                Surface(color = Color(0xFF17212A), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Album, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Nessun brano rilevato", fontWeight = FontWeight.SemiBold)
                            Text("I controlli media appariranno con un player attivo", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                        }
                        IconButton(onClick = {}) { Icon(Icons.Rounded.SkipPrevious, "Precedente") }
                        IconButton(onClick = {}) { Icon(Icons.Rounded.SkipNext, "Successivo") }
                    }
                }
            }
            item {
                Text("RoadPilot 0.1.0-alpha05 • Anteprima tecnica", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun CockpitCard(gps: GpsLocationState, onRequestPermission: () -> Unit) {
    val fix = gps.fix
    Surface(shape = RoundedCornerShape(26.dp), color = Color(0xFF111D27)) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("VELOCITÀ GPS", color = Color(0xFF9FB1BE), fontSize = 10.sp, letterSpacing = 1.5.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                    Text(fix?.speedLabel() ?: "—", fontSize = 64.sp, fontWeight = FontWeight.Light, lineHeight = 68.sp)
                        Text(" km/h", color = Color(0xFF9FB1BE), modifier = Modifier.padding(bottom = 10.dp))
                    }
                    Text(when {
                        fix?.speedKmh != null -> "Velocità da posizione filtrata"
                        fix != null -> "Fix ricevuto · velocità non affidabile"
                        gps.hasPermission -> "In attesa del fix GPS"
                        else -> "Posizione non autorizzata"
                    }, color = Color(0xFF9FB1BE), fontSize = 11.sp)
                }
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { 0.0f }, strokeWidth = 5.dp,
                        color = Color(0xFF314654), trackColor = Color(0xFF253743), modifier = Modifier.fillMaxSize())
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Rounded.Explore, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        Text(fix?.headingLabel() ?: "—", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(126.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF172B39), Color(0xFF0C151D))),
                    RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Map, null, tint = Color(0xFF55C7F3), modifier = Modifier.size(30.dp))
                    Text("MAPPA DI NAVIGAZIONE", fontSize = 11.sp, letterSpacing = 1.4.sp,
                        color = Color(0xFFB7C8D3), modifier = Modifier.padding(top = 8.dp))
                    Text("Motore cartografico da integrare", fontSize = 10.sp, color = Color(0xFF8195A3))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("POSIZIONE", color = Color(0xFF8FA2AF), fontSize = 10.sp)
                Text(
                    when {
                        fix != null -> "${fix.coordinateLabel()} · ${fix.accuracyLabel()} · ${fix.updateTimeLabel()}"
                        gps.hasPermission -> "Ricerca posizione"
                        else -> "Tocca per richiedere il permesso"
                    },
                    color = Color(0xFF8FA2AF), fontSize = 10.sp,
                    modifier = Modifier.clickable(enabled = !gps.hasPermission) { onRequestPermission() }
                )
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, detail: String, modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(modifier, color = Color(0xFF17232D), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, color = Color(0xFF91A4B1), fontSize = 10.sp, letterSpacing = 1.sp)
            Text(value, fontSize = 28.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = Color(0xFF91A4B1), fontSize = 10.sp)
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
    }
}

@Composable
private fun AlertLine(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
    }
}


@Composable
private fun VehicleCompatibilityCard() {
    val car = Mg3HybridPlusProfile.OWNER_VEHICLE
    Surface(color = Color(0xFF17212A), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DirectionsCar, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("VEICOLO ASSOCIATO", fontSize = 10.sp, letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${car.model} ${car.trim} • ${car.modelYear}", fontWeight = FontWeight.SemiBold)
                }
                Surface(color = Color(0xFF243B35), shape = RoundedCornerShape(50)) {
                    Text("PROFILO", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = Color(0xFF75D9AE), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = Color(0xFF2A3945))
            VehicleCapabilityLine("Android Auto - display da 10,25 pollici", "Dotazione dichiarata MG", true)
            VehicleCapabilityLine("Sedili anteriori riscaldati", "Luxury", car.hasHeatedFrontSeats)
            VehicleCapabilityLine("Volante riscaldato", "Luxury", car.hasHeatedSteeringWheel)
            VehicleCapabilityLine("Comandi clima da RoadPilot", "API MG non documentata/verificata", car.oemClimateControlApiVerified)
            VehicleCapabilityLine("Telemetria ibrida live", "PID/API specifici non verificati", car.hybridTelemetryApiVerified)
            Text("Firmware infotainment: ${car.infotainmentMainframe}", fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Modulo comunicazione: ${car.communicationModule}", fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Il profilo identifica la vettura: non invia comandi a climatizzazione, sedili, volante o powertrain.",
                fontSize = 10.sp, color = Color(0xFFFFC16C))
        }
    }
}

@Composable
private fun VehicleCapabilityLine(title: String, detail: String, verified: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (verified) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
            null, tint = if (verified) Color(0xFF65D6A5) else Color(0xFFFFC16C), modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Column {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(detail, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
