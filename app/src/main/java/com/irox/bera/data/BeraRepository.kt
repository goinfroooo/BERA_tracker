package com.irox.bera.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId

class BeraRepository(context: Context) {
    private val cacheDir = File(context.filesDir, "bera_cache").apply { mkdirs() }
    private val memory = mutableMapOf<String, CachedBundle>()
    private val paris = ZoneId.of("Europe/Paris")

    fun cached(validityDate: String): CachedBundle? {
        memory[validityDate]?.let { return it }
        val file = File(cacheDir, "$validityDate-FR.raw.xml")
        val meta = File(cacheDir, "$validityDate-FR.meta.json")
        if (!file.exists()) return null
        val xml = file.readText()
        val downloadedAt = if (meta.exists()) {
            JSONObject(meta.readText()).optLong("downloadedAtEpochMs", file.lastModified())
        } else {
            file.lastModified()
        }
        val source = if (meta.exists()) {
            JSONObject(meta.readText()).optString("source", "cache")
        } else {
            "cache"
        }
        return CachedBundle(validityDate, downloadedAt, source, xml).also { memory[validityDate] = it }
    }

    fun cachedDates(): List<String> {
        return cacheDir.listFiles()
            ?.mapNotNull { file ->
                DATE_FILE.matchEntire(file.name)?.groupValues?.get(1)
            }
            ?.distinct()
            ?.sortedDescending()
            .orEmpty()
    }

    fun download(validityDate: LocalDate): CachedBundle {
        val date = DaySelector.format(validityDate)
        val url = "https://static.avalanche.report/eaws_bulletins/$date/$date-FR.raw.xml"
        val xml = httpGet(url)
        if (!xml.contains("BULLETINS_NEIGE_AVALANCHE")) {
            error("Le bulletin du $date est indisponible.")
        }
        val bundle = CachedBundle(
            validityDate = date,
            downloadedAtEpochMs = System.currentTimeMillis(),
            source = url,
            xml = xml,
        )
        persist(bundle)
        memory[date] = bundle
        return bundle
    }

    fun loadPreferringNetwork(validityDate: LocalDate): Pair<CachedBundle, Boolean> {
        val date = DaySelector.format(validityDate)
        return try {
            download(validityDate) to true
        } catch (error: Exception) {
            val cached = cached(date) ?: throw error
            cached to false
        }
    }

    fun downloadFrancePack(today: LocalDate = LocalDate.now(paris)): SyncResult {
        val dates = listOf(today, today.plusDays(1), today.minusDays(1)).distinct()
        val downloaded = mutableListOf<String>()
        val failures = mutableListOf<String>()
        dates.forEach { date ->
            try {
                download(date)
                downloaded += DaySelector.format(date)
            } catch (_: Exception) {
                failures += DaySelector.format(date)
            }
        }
        purgeOlderThan(7)
        val tomorrow = DaySelector.format(today.plusDays(1))
        val todayKey = DaySelector.format(today)
        val hasUsefulPack = downloaded.contains(todayKey) || downloaded.contains(tomorrow) ||
            cached(todayKey) != null || cached(tomorrow) != null
        if (!hasUsefulPack) {
            error("Aucun bulletin France n'a pu être téléchargé.")
        }
        return SyncResult(
            downloadedDates = downloaded,
            failedDates = failures,
            storedDates = cachedDates(),
            tomorrowAvailable = cached(tomorrow) != null,
        )
    }

    fun purgeOlderThan(days: Long) {
        val cutoff = LocalDate.now(paris).minusDays(days)
        cachedDates().forEach { date ->
            val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: return@forEach
            if (parsed.isBefore(cutoff)) {
                File(cacheDir, "$date-FR.raw.xml").delete()
                File(cacheDir, "$date-FR.meta.json").delete()
                memory.remove(date)
            }
        }
    }

    private fun persist(bundle: CachedBundle) {
        File(cacheDir, "${bundle.validityDate}-FR.raw.xml").writeText(bundle.xml)
        File(cacheDir, "${bundle.validityDate}-FR.meta.json").writeText(
            JSONObject()
                .put("validityDate", bundle.validityDate)
                .put("downloadedAtEpochMs", bundle.downloadedAtEpochMs)
                .put("source", bundle.source)
                .toString()
        )
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/xml,text/xml,*/*")
            setRequestProperty("User-Agent", "BeraLocal/1.0 (Android)")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                error("Téléchargement impossible ($code) pour $url")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val DATE_FILE = Regex("""(\d{4}-\d{2}-\d{2})-FR\.raw\.xml""")
    }
}

data class SyncResult(
    val downloadedDates: List<String>,
    val failedDates: List<String>,
    val storedDates: List<String>,
    val tomorrowAvailable: Boolean,
)
