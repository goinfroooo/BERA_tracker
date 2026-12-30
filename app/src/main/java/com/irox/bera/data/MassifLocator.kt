package com.irox.bera.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class MassifLocator(context: Context) {
    private val massifs: List<Massif> = loadMassifs(context)

    fun all(): List<Massif> = massifs

    fun find(point: GeoPoint): MassifMatch {
        val containing = massifs.filter { contains(it, point.longitude, point.latitude) }
        if (containing.isNotEmpty()) {
            val best = containing.minBy { distanceKm(point.latitude, point.longitude, it.latCenter, it.lonCenter) }
            return MassifMatch(best, inside = true, distanceKm = 0.0)
        }
        val nearest = massifs.minBy {
            distanceKm(point.latitude, point.longitude, it.latCenter, it.lonCenter)
        }
        val distance = distanceKm(point.latitude, point.longitude, nearest.latCenter, nearest.lonCenter)
        return MassifMatch(nearest, inside = false, distanceKm = distance)
    }

    fun byCode(code: Int): Massif? = massifs.firstOrNull { it.code == code }

    private fun loadMassifs(context: Context): List<Massif> {
        val raw = context.assets.open("massifs.geojson").bufferedReader().use { it.readText() }
        val root = JSONObject(raw)
        val features = root.getJSONArray("features")
        return buildList {
            for (i in 0 until features.length()) {
                val feature = features.getJSONObject(i)
                val props = feature.getJSONObject("properties")
                val geometry = feature.getJSONObject("geometry")
                add(
                    Massif(
                        code = props.getInt("code"),
                        title = props.getString("title"),
                        mountain = props.optString("mountain"),
                        latCenter = props.getDouble("lat_center"),
                        lonCenter = props.getDouble("lon_center"),
                        polygons = parseGeometry(geometry),
                    )
                )
            }
        }
    }

    private fun parseGeometry(geometry: JSONObject): List<List<List<Pair<Double, Double>>>> {
        val type = geometry.getString("type")
        val coordinates = geometry.getJSONArray("coordinates")
        return when (type) {
            "Polygon" -> listOf(parsePolygon(coordinates))
            "MultiPolygon" -> buildList {
                for (i in 0 until coordinates.length()) {
                    add(parsePolygon(coordinates.getJSONArray(i)))
                }
            }
            else -> emptyList()
        }
    }

    private fun parsePolygon(polygon: JSONArray): List<List<Pair<Double, Double>>> {
        return buildList {
            for (r in 0 until polygon.length()) {
                val ring = polygon.getJSONArray(r)
                add(
                    buildList {
                        for (p in 0 until ring.length()) {
                            val coord = ring.getJSONArray(p)
                            add(coord.getDouble(0) to coord.getDouble(1))
                        }
                    }
                )
            }
        }
    }

    private fun contains(massif: Massif, lon: Double, lat: Double): Boolean {
        return massif.polygons.any { polygon ->
            if (polygon.isEmpty()) return@any false
            val inOuter = pointInRing(lon, lat, polygon.first())
            val inHole = polygon.drop(1).any { pointInRing(lon, lat, it) }
            inOuter && !inHole
        }
    }

    private fun pointInRing(lon: Double, lat: Double, ring: List<Pair<Double, Double>>): Boolean {
        var inside = false
        var j = ring.lastIndex
        for (i in ring.indices) {
            val xi = ring[i].first
            val yi = ring[i].second
            val xj = ring[j].first
            val yj = ring[j].second
            val intersect = ((yi > lat) != (yj > lat)) &&
                (lon < (xj - xi) * (lat - yi) / ((yj - yi).takeIf { it != 0.0 } ?: 1e-12) + xi)
            if (intersect) inside = !inside
            j = i
        }
        return inside
    }

    companion object {
        fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val earth = 6371.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            return 2 * earth * atan2(sqrt(a), sqrt(1 - a))
        }
    }
}
