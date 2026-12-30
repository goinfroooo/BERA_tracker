package com.irox.bera.data

data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float? = null,
)

data class Massif(
    val code: Int,
    val title: String,
    val mountain: String,
    val latCenter: Double,
    val lonCenter: Double,
    val polygons: List<List<List<Pair<Double, Double>>>>,
)

data class MassifMatch(
    val massif: Massif,
    val inside: Boolean,
    val distanceKm: Double,
)

data class RiskInfo(
    val risk1: Int?,
    val risk2: Int?,
    val riskMax: Int?,
    val altitude: String,
    val loc1: String,
    val loc2: String,
    val comment: String,
    val riskMaxJ2: Int?,
    val riskJ2Label: String,
    val commentJ2: String,
)

data class SlopeRose(
    val n: Boolean,
    val ne: Boolean,
    val e: Boolean,
    val se: Boolean,
    val s: Boolean,
    val sw: Boolean,
    val w: Boolean,
    val nw: Boolean,
    val comment: String,
) {
    fun dangerousAspects(): List<String> = buildList {
        if (n) add("N")
        if (ne) add("NE")
        if (e) add("E")
        if (se) add("SE")
        if (s) add("S")
        if (sw) add("SO")
        if (w) add("O")
        if (nw) add("NO")
    }
}

data class SnowLevel(
    val altitude: Int,
    val northCm: Int,
    val southCm: Int,
)

data class SnowCover(
    val date: String,
    val limitNorth: String,
    val limitSouth: String,
    val levels: List<SnowLevel>,
)

data class FreshSnowDay(
    val date: String,
    val minCm: String,
    val maxCm: String,
)

data class WeatherSlot(
    val dateTime: String,
    val weatherCode: Int?,
    val weatherLabel: String,
    val iso0: String,
    val rainSnowLimit: String,
    val windLowDir: String,
    val windLowKmh: String,
    val windHighDir: String,
    val windHighKmh: String,
    val seaOfClouds: String,
)

data class BeraBulletin(
    val massifId: Int,
    val massifName: String,
    val bulletinDate: String,
    val validityDate: String,
    val diffusionDate: String,
    val amendment: Boolean,
    val risk: RiskInfo,
    val slopes: SlopeRose,
    val summary: String,
    val accidental: String,
    val natural: String,
    val stabilityTitle: String,
    val stabilityText: String,
    val snowQuality: String,
    val snowCover: SnowCover?,
    val freshSnowAltitude: String,
    val freshSnow: List<FreshSnowDay>,
    val weatherComment: String,
    val windAltitudeLow: String,
    val windAltitudeHigh: String,
    val weatherSlots: List<WeatherSlot>,
    val rawXml: String,
)

data class LocalWeather(
    val day: String,
    val tempMin: Double?,
    val tempMax: Double?,
    val precipitationMm: Double?,
    val snowfallCm: Double?,
    val windMaxKmh: Double?,
    val weatherLabel: String,
)

data class CachedBundle(
    val validityDate: String,
    val downloadedAtEpochMs: Long,
    val source: String,
    val xml: String,
)

enum class TargetDay {
    TODAY,
    TOMORROW,
}
