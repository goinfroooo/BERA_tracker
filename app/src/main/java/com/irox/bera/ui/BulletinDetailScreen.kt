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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irox.bera.data.BeraBulletin
import com.irox.bera.data.BeraParser
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulletinDetailScreen(
    bulletin: BeraBulletin,
    storedDate: String?,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(bulletin.massifName) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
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
            Text(
                "BERA stocké${storedDate?.let { " · $it" } ?: ""}",
                color = MaterialTheme.colorScheme.secondary,
            )
            DetailCard("Risque d'avalanche") {
                val level = bulletin.risk.riskMax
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
                        if (bulletin.risk.altitude.isNotBlank() && bulletin.risk.risk2 != null) {
                            Text("Sous ${bulletin.risk.altitude} m : ${bulletin.risk.risk1} · Au-dessus : ${bulletin.risk.risk2}")
                        }
                    }
                }
                if (bulletin.risk.comment.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(bulletin.risk.comment)
                }
                val aspects = bulletin.slopes.dangerousAspects()
                if (aspects.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Pentes les plus dangereuses : ${aspects.joinToString(", ")}")
                }
                if (bulletin.summary.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(bulletin.summary)
                }
            }
            DetailCard("Météo du massif") {
                if (bulletin.weatherComment.isNotBlank()) {
                    Text(bulletin.weatherComment)
                    Spacer(Modifier.height(8.dp))
                }
                bulletin.weatherSlots.forEach { slot ->
                    Text(
                        "${formatHour(slot.dateTime)} · ${slot.weatherLabel} · iso 0°C ${slot.iso0} m · " +
                            "vent ${slot.windLowKmh} km/h ${slot.windLowDir} à ${bulletin.windAltitudeLow} m, " +
                            "${slot.windHighKmh} km/h ${slot.windHighDir} à ${bulletin.windAltitudeHigh} m",
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            DetailCard("Nivologie") {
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
                if (bulletin.snowQuality.isNotBlank()) {
                    Text("Qualité de la neige", fontWeight = FontWeight.SemiBold)
                    Text(bulletin.snowQuality)
                }
            }
            Text(
                "Source : Météo-France. Bulletin conservé localement.",
                fontSize = 12.sp,
                color = Color(0xFF5B6B76),
            )
        }
    }
}

@Composable
private fun DetailCard(title: String, content: @Composable () -> Unit) {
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
        LocalDateTime.parse(dateTime).format(DateTimeFormatter.ofPattern("HH'h'"))
    }.getOrDefault(dateTime)
}
