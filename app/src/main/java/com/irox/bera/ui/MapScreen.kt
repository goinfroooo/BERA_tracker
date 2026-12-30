package com.irox.bera.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.irox.bera.UiState
import com.irox.bera.data.BeraParser
import com.irox.bera.data.Massif
import kotlin.math.max
import kotlin.math.min

@Composable
fun MapScreen(
    state: UiState,
    onSelectDate: (String) -> Unit,
    onSelectRegion: (String) -> Unit,
    onOpenMassif: (Int) -> Unit,
) {
    val massifs = state.massifs.filter { massif ->
        when (state.mapRegion) {
            "Pyrénées" -> massif.mountain.contains("Pyr", ignoreCase = true)
            "Corse" -> massif.mountain.contains("Corse", ignoreCase = true)
            else -> massif.mountain.contains("Alpes", ignoreCase = true)
        }
    }
    var hint by remember { mutableStateOf("Touchez un massif pour ouvrir son BERA stocké.") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Carte des BERA stockés", fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(
            state.syncLabel ?: "Les bulletins de France sont conservés 7 jours.",
            color = MaterialTheme.colorScheme.secondary,
            fontSize = 13.sp,
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("Alpes", "Pyrénées", "Corse").forEach { region ->
                FilterChip(
                    selected = state.mapRegion == region,
                    onClick = { onSelectRegion(region) },
                    label = { Text(region) },
                )
            }
        }

        if (state.storedDates.isEmpty()) {
            Text("Aucun BERA stocké pour le moment. La synchro de 18h les téléchargera, ou actualisez depuis l'accueil.")
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.storedDates.forEach { date ->
                    FilterChip(
                        selected = state.mapDate == date,
                        onClick = { onSelectDate(date) },
                        label = { Text(date) },
                    )
                }
            }
        }

        MassifMap(
            massifs = massifs,
            risks = state.mapRisks,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color(0xFFD7E6F2), RoundedCornerShape(16.dp)),
            onTapMassif = { massif ->
                val risk = state.mapRisks[massif.code]
                hint = if (risk == null) {
                    "${massif.title} : aucun BERA stocké pour ${state.mapDate ?: "cette date"}."
                } else {
                    "${massif.title} · risque ${risk} ${BeraParser.riskLabel(risk)}"
                }
                if (risk != null) onOpenMassif(massif.code)
            },
        )

        Text(hint, fontSize = 14.sp)
        LegendRow()
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun MassifMap(
    massifs: List<Massif>,
    risks: Map<Int, Int?>,
    modifier: Modifier,
    onTapMassif: (Massif) -> Unit,
) {
    val bounds = remember(massifs) { computeBounds(massifs) }
    Canvas(
        modifier = modifier.pointerInput(massifs, bounds) {
            detectTapGestures { offset ->
                val hit = massifs.lastOrNull { massif ->
                    massif.polygons.any { polygon ->
                        polygon.isNotEmpty() && pointInPolygon(
                            offset,
                            polygon.first().map { (lon, lat) ->
                                project(lon, lat, bounds, size.width.toFloat(), size.height.toFloat())
                            },
                        )
                    }
                }
                if (hit != null) onTapMassif(hit)
            }
        }
    ) {
        massifs.forEach { massif ->
            val fill = riskColor(risks[massif.code]).copy(alpha = 0.88f)
            massif.polygons.forEach { polygon ->
                if (polygon.isEmpty()) return@forEach
                val path = Path()
                polygon.first().forEachIndexed { index, (lon, lat) ->
                    val point = project(lon, lat, bounds, size.width, size.height)
                    if (index == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                }
                path.close()
                drawPath(path, fill)
                drawPath(path, Color(0xFF1B2A36), style = Stroke(width = 2f))
            }
        }
    }
}

@Composable
private fun LegendRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (1..5).forEach { level ->
            Row {
                Canvas(modifier = Modifier.height(14.dp).padding(end = 4.dp)) {
                    drawCircle(riskColor(level), radius = 8f)
                }
                Text("$level", fontSize = 12.sp)
            }
        }
        Text("gris = non stocké", fontSize = 12.sp, color = Color(0xFF5B6B76))
    }
}

private data class Bounds(
    val minLon: Double,
    val maxLon: Double,
    val minLat: Double,
    val maxLat: Double,
)

private fun computeBounds(massifs: List<Massif>): Bounds {
    var minLon = 180.0
    var maxLon = -180.0
    var minLat = 90.0
    var maxLat = -90.0
    massifs.forEach { massif ->
        massif.polygons.forEach { polygon ->
            polygon.forEach { ring ->
                ring.forEach { (lon, lat) ->
                    minLon = min(minLon, lon)
                    maxLon = max(maxLon, lon)
                    minLat = min(minLat, lat)
                    maxLat = max(maxLat, lat)
                }
            }
        }
        minLon = min(minLon, massif.lonCenter)
        maxLon = max(maxLon, massif.lonCenter)
        minLat = min(minLat, massif.latCenter)
        maxLat = max(maxLat, massif.latCenter)
    }
    if (massifs.isEmpty()) {
        return Bounds(-2.0, 8.0, 42.0, 46.5)
    }
    val padLon = (maxLon - minLon).coerceAtLeast(0.2) * 0.08
    val padLat = (maxLat - minLat).coerceAtLeast(0.2) * 0.08
    return Bounds(minLon - padLon, maxLon + padLon, minLat - padLat, maxLat + padLat)
}

private fun project(lon: Double, lat: Double, bounds: Bounds, width: Float, height: Float): Offset {
    val x = ((lon - bounds.minLon) / (bounds.maxLon - bounds.minLon)).toFloat() * width
    val y = (1f - ((lat - bounds.minLat) / (bounds.maxLat - bounds.minLat)).toFloat()) * height
    return Offset(x, y)
}

private fun pointInPolygon(point: Offset, ring: List<Offset>): Boolean {
    var inside = false
    var j = ring.lastIndex
    for (i in ring.indices) {
        val yi = ring[i].y
        val yj = ring[j].y
        val xi = ring[i].x
        val xj = ring[j].x
        val intersect = ((yi > point.y) != (yj > point.y)) &&
            (point.x < (xj - xi) * (point.y - yi) / ((yj - yi).takeIf { it != 0f } ?: 1e-6f) + xi)
        if (intersect) inside = !inside
        j = i
    }
    return inside
}
