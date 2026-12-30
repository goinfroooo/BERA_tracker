package com.irox.bera.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

class WeatherRepository {
    fun forecast(point: GeoPoint, day: LocalDate): LocalWeather {
        val date = DaySelector.format(day)
        val url = buildString {
            append("https://api.open-meteo.com/v1/forecast")
            append("?latitude=${point.latitude}")
            append("&longitude=${point.longitude}")
            append("&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_sum,snowfall_sum,wind_speed_10m_max")
            append("&timezone=Europe%2FParis")
            append("&start_date=$date&end_date=$date")
        }
        val json = JSONObject(httpGet(url))
        val daily = json.getJSONObject("daily")
        val code = daily.getJSONArray("weather_code").optInt(0)
        return LocalWeather(
            day = date,
            tempMin = daily.getJSONArray("temperature_2m_min").optDoubleOrNull(0),
            tempMax = daily.getJSONArray("temperature_2m_max").optDoubleOrNull(0),
            precipitationMm = daily.getJSONArray("precipitation_sum").optDoubleOrNull(0),
            snowfallCm = daily.getJSONArray("snowfall_sum").optDoubleOrNull(0),
            windMaxKmh = daily.getJSONArray("wind_speed_10m_max").optDoubleOrNull(0),
            weatherLabel = openMeteoLabel(code),
        )
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12000
            readTimeout = 15000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "BeraLocal/1.0 (Android)")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("Météo locale indisponible ($code)")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun openMeteoLabel(code: Int): String = when (code) {
        0 -> "Ciel clair"
        1 -> "Peu nuageux"
        2 -> "Partiellement nuageux"
        3 -> "Couvert"
        45, 48 -> "Brouillard"
        51, 53, 55 -> "Bruine"
        61, 63, 65 -> "Pluie"
        66, 67 -> "Pluie verglaçante"
        71, 73, 75, 77 -> "Neige"
        80, 81, 82 -> "Averses"
        85, 86 -> "Averses de neige"
        95 -> "Orage"
        96, 99 -> "Orage avec grêle"
        else -> "Conditions variables"
    }

    private fun org.json.JSONArray.optDoubleOrNull(index: Int): Double? {
        if (isNull(index)) return null
        val value = optDouble(index, Double.NaN)
        return value.takeUnless { it.isNaN() }
    }
}
