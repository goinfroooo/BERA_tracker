package com.irox.bera.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irox.bera.UiState
import com.irox.bera.data.BeraParser
import com.irox.bera.data.DaySelector
import com.irox.bera.data.TargetDay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: UiState,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onSelectMassif: (Int) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("BERA Local") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualiser")
                    }
                },
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.permissionNeeded) {
                CardBlock("Localisation") {
                    Text("L'application a besoin de votre position pour trouver le massif BERA correspondant.")
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onRequestPermission) {
                        Icon(Icons.Default.MyLocation, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Autoriser la localisation")
                    }
                }
            }

            if (state.loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(state.status)
                }
            } else {
                Text(state.status, color = MaterialTheme.colorScheme.secondary)
            }

            state.error?.let {
                CardBlock("Erreur") { Text(it, color = Color(0xFF9B1C1C)) }
            }

            LocationCard(state)
            MassifPicker(state, onSelectMassif)

            val bulletin = state.bulletin
            if (bulletin != null) {
                DayBanner(state)
                if (state.usingTomorrowPreview) {
                    TomorrowPreview(state)
                } else {
                    RiskCard(state)
                    WeatherCard(state)
                    NivologyCard(state)
                }
                Text(
                    "Source : Météo-France, bulletin d'estimation du risque d'avalanche. " +
                        (state.cacheLabel ?: ""),
                    fontSize = 12.sp,
                    color = Color(0xFF5B6B76),
                )
            }
        }
    }
}

@Composable
private fun LocationCard(state: UiState) {
    val location = state.location ?: return
    val match = state.match
    CardBlock("Votre position") {
        Text("Latitude ${"%.5f".format(location.latitude)}  ·  Longitude ${"%.5f".format(location.longitude)}")
        if (match != null) {
            Spacer(Modifier.height(6.dp))
            if (match.inside) {
                Text("Massif identifié : ${match.massif.title} (${match.massif.mountain})")
            } else {
                Text(
                    "Hors massif BERA. Massif le plus proche : ${match.massif.title} " +
                        "(${"%.0f".format(match.distanceKm)} km)."
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MassifPicker(state: UiState, onSelectMassif: (Int) -> Unit) {
    if (state.massifs.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }
    val selected = state.selectedMassif?.title ?: "Choisir un massif"
    CardBlock("Massif BERA") {
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
            OutlinedTextField(
                value = selected,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth(),
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            )
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                state.massifs.forEach { massif ->
                    DropdownMenuItem(
                        text = { Text("${massif.title} · ${massif.mountain}") },
                        onClick = {
                            expanded = false
                            onSelectMassif(massif.code)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DayBanner(state: UiState) {
    val label = if (state.targetDay == TargetDay.TOMORROW) "Demain" else "Aujourd'hui"
    CardBlock("$label · ${DaySelector.frenchLabel(state.targetDate)}") {
        Text(
            if (state.targetDay == TargetDay.TOMORROW) {
                "Il est 17h ou plus : l'application affiche la météo et la nivologie de demain."
            } else {
                "Avant 17h : l'application affiche la météo et la nivologie de la journée en cours."
            }
        )
        if (state.fromCache) {
            Spacer(Modifier.height(4.dp))
            Text("Affichage hors ligne à partir du bulletin conservé en mémoire.")
        }
    }
}

@Composable
private fun RiskCard(state: UiState) {
    val bulletin = state.bulletin ?: return
    val risk = bulletin.risk
    val level = risk.riskMax
    CardBlock("Risque d'avalanche") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(riskColor(level), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = level?.toString() ?: "–",
                    color = riskOnColor(level),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(BeraParser.riskLabel(level), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(bulletin.massifName)
                if (risk.altitude.isNotBlank() && risk.risk2 != null) {
                    Text("Sous ${risk.altitude} m : ${risk.risk1} · Au-dessus : ${risk.risk2}")
                }
            }
        }
        if (risk.comment.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(risk.comment)
        }
        val aspects = bulletin.slopes.dangerousAspects()
        if (aspects.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Pentes les plus dangereuses : ${aspects.joinToString(", ")}")
        }
        if (bulletin.slopes.comment.isNotBlank()) Text(bulletin.slopes.comment)
        if (bulletin.summary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(bulletin.summary)
        }
    }
}

@Composable
private fun WeatherCard(state: UiState) {
    val bulletin = state.bulletin ?: return
    CardBlock("Météo du massif") {
        if (bulletin.weatherComment.isNotBlank()) {
            Text(bulletin.weatherComment)
            Spacer(Modifier.height(8.dp))
        }
        bulletin.weatherSlots.forEach { slot ->
            val hour = formatHour(slot.dateTime)
            Text(
                "$hour · ${slot.weatherLabel} · iso 0°C ${slot.iso0} m · " +
                    "vent ${slot.windLowKmh} km/h ${slot.windLowDir} à ${bulletin.windAltitudeLow} m, " +
                    "${slot.windHighKmh} km/h ${slot.windHighDir} à ${bulletin.windAltitudeHigh} m",
                fontSize = 14.sp,
            )
            if (slot.rainSnowLimit.isNotBlank() && slot.rainSnowLimit != "-1") {
                Text("Limite pluie-neige : ${slot.rainSnowLimit} m", fontSize = 13.sp, color = Color(0xFF5B6B76))
            }
            Spacer(Modifier.height(6.dp))
        }
        state.localWeather?.let { local ->
            Spacer(Modifier.height(4.dp))
            Text("Météo locale à votre position", fontWeight = FontWeight.SemiBold)
            Text(local.weatherLabel)
            Text(
                "Min ${local.tempMin ?: "–"} °C · Max ${local.tempMax ?: "–"} °C · " +
                    "précip. ${local.precipitationMm ?: "–"} mm · neige ${local.snowfallCm ?: "–"} cm · " +
                    "vent max ${local.windMaxKmh ?: "–"} km/h"
            )
        }
    }
}

@Composable
private fun NivologyCard(state: UiState) {
    val bulletin = state.bulletin ?: return
    CardBlock("Nivologie") {
        if (bulletin.stabilityTitle.isNotBlank()) {
            Text(bulletin.stabilityTitle, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
        }
        if (bulletin.stabilityText.isNotBlank()) {
            Text(bulletin.stabilityText)
            Spacer(Modifier.height(8.dp))
        }
        bulletin.snowCover?.let { cover ->
            Text("Enneigement hors-piste", fontWeight = FontWeight.SemiBold)
            Text("Limite nord ${cover.limitNorth} m · limite sud ${cover.limitSouth} m")
            cover.levels.forEach { level ->
                Text("${level.altitude} m : nord ${level.northCm} cm · sud ${level.southCm} cm")
            }
            Spacer(Modifier.height(8.dp))
        }
        if (bulletin.freshSnow.isNotEmpty()) {
            Text("Neige fraîche à ${bulletin.freshSnowAltitude} m", fontWeight = FontWeight.SemiBold)
            bulletin.freshSnow.forEach { day ->
                Text("${day.date.take(10)} : ${day.minCm} à ${day.maxCm} cm")
            }
            Spacer(Modifier.height(8.dp))
        }
        if (bulletin.snowQuality.isNotBlank()) {
            Text("Qualité de la neige", fontWeight = FontWeight.SemiBold)
            Text(bulletin.snowQuality)
        }
    }
}

@Composable
private fun TomorrowPreview(state: UiState) {
    val bulletin = state.bulletin ?: return
    val risk = bulletin.risk
    CardBlock("Tendance pour demain") {
        Text(
            "Le bulletin de demain n'est pas encore en ligne. Voici la tendance J+2 du bulletin actuel.",
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(riskColor(risk.riskMaxJ2), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = risk.riskMaxJ2?.toString() ?: "–",
                    color = riskOnColor(risk.riskMaxJ2),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(risk.riskJ2Label.ifBlank { BeraParser.riskLabel(risk.riskMaxJ2) }, fontWeight = FontWeight.Bold)
                Text(bulletin.massifName)
            }
        }
        if (risk.commentJ2.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(risk.commentJ2)
        }
        state.localWeather?.let { local ->
            Spacer(Modifier.height(8.dp))
            Text("Météo locale prévue demain", fontWeight = FontWeight.SemiBold)
            Text(local.weatherLabel)
            Text("Min ${local.tempMin ?: "–"} °C · Max ${local.tempMax ?: "–"} °C")
        }
    }
}

@Composable
private fun CardBlock(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

private fun formatHour(dateTime: String): String {
    return runCatching {
        val parsed = LocalDateTime.parse(dateTime)
        parsed.format(DateTimeFormatter.ofPattern("HH'h'"))
    }.getOrDefault(dateTime)
}
