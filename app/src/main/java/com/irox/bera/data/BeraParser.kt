package com.irox.bera.data

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

object BeraParser {
    private val bulletinRegex = Regex(
        "<BULLETINS_NEIGE_AVALANCHE[\\s\\S]*?</BULLETINS_NEIGE_AVALANCHE>",
        RegexOption.IGNORE_CASE,
    )

    fun splitBulletins(raw: String): List<String> {
        return bulletinRegex.findAll(raw).map { it.value }.toList()
    }

    fun parseForMassif(raw: String, massifId: Int): BeraBulletin? {
        return parseAll(raw).firstOrNull { it.massifId == massifId }
    }

    fun parseAll(raw: String): List<BeraBulletin> {
        return splitBulletins(raw).mapNotNull { runCatching { parseBulletin(it) }.getOrNull() }
    }

    fun parseBulletin(xml: String): BeraBulletin {
        val factory = XmlPullParserFactory.newInstance()
        factory.isNamespaceAware = false
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var massifId = -1
        var massifName = ""
        var bulletinDate = ""
        var validityDate = ""
        var diffusionDate = ""
        var amendment = false

        var risk1: Int? = null
        var risk2: Int? = null
        var riskMax: Int? = null
        var altitude = ""
        var loc1 = ""
        var loc2 = ""
        var riskComment = ""
        var riskMaxJ2: Int? = null
        var dateRiskJ2 = ""
        var riskJ2Label = ""
        var commentJ2 = ""

        var n = false
        var ne = false
        var e = false
        var se = false
        var s = false
        var sw = false
        var w = false
        var nw = false
        var slopeComment = ""

        var summary = ""
        var accidental = ""
        var natural = ""
        var stabilityTitle = ""
        var stabilityText = ""
        var snowQuality = ""

        var snowDate = ""
        var limitNorth = ""
        var limitSouth = ""
        val snowLevels = mutableListOf<SnowLevel>()

        var freshSnowAltitude = ""
        val freshSnow = mutableListOf<FreshSnowDay>()

        var weatherComment = ""
        var windAltLow = ""
        var windAltHigh = ""
        val weatherSlots = mutableListOf<WeatherSlot>()

        var section = ""
        var currentTag = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    when (parser.name) {
                        "BULLETINS_NEIGE_AVALANCHE" -> {
                            massifId = parser.getAttributeValue(null, "ID")?.toIntOrNull() ?: -1
                            massifName = parser.getAttributeValue(null, "MASSIF").orEmpty()
                            bulletinDate = parser.getAttributeValue(null, "DATEBULLETIN").orEmpty()
                            validityDate = parser.getAttributeValue(null, "DATEVALIDITE").orEmpty()
                            diffusionDate = parser.getAttributeValue(null, "DATEDIFFUSION").orEmpty()
                            amendment = parser.getAttributeValue(null, "AMENDEMENT").equals("true", true)
                        }
                        "BSH" -> section = "BSH"
                        "CARTOUCHERISQUE", "STABILITE", "QUALITE", "ENNEIGEMENT",
                        "NEIGEFRAICHE", "METEO" -> if (section != "BSH") section = parser.name
                        "RISQUE" -> if (section == "CARTOUCHERISQUE") {
                            risk1 = parser.getAttributeValue(null, "RISQUE1")?.toIntOrNull()
                            risk2 = parser.getAttributeValue(null, "RISQUE2")?.toIntOrNull()
                            riskMax = parser.getAttributeValue(null, "RISQUEMAXI")?.toIntOrNull()
                            altitude = parser.getAttributeValue(null, "ALTITUDE").orEmpty()
                            loc1 = decode(parser.getAttributeValue(null, "LOC1").orEmpty())
                            loc2 = decode(parser.getAttributeValue(null, "LOC2").orEmpty())
                            riskComment = parser.getAttributeValue(null, "COMMENTAIRE").orEmpty()
                            riskMaxJ2 = parser.getAttributeValue(null, "RISQUEMAXIJ2")?.toIntOrNull()
                                ?: parser.getAttributeValue(null, "RISQUEMAXI2")?.toIntOrNull()
                            dateRiskJ2 = parser.getAttributeValue(null, "DATE_RISQUE_J2").orEmpty()
                        }
                        "PENTE" -> {
                            ne = parser.getAttributeValue(null, "NE").equals("true", true)
                            e = parser.getAttributeValue(null, "E").equals("true", true)
                            se = parser.getAttributeValue(null, "SE").equals("true", true)
                            s = parser.getAttributeValue(null, "S").equals("true", true)
                            sw = parser.getAttributeValue(null, "SW").equals("true", true)
                            w = parser.getAttributeValue(null, "W").equals("true", true)
                            nw = parser.getAttributeValue(null, "NW").equals("true", true)
                            n = parser.getAttributeValue(null, "N").equals("true", true)
                            slopeComment = parser.getAttributeValue(null, "COMMENTAIRE").orEmpty()
                        }
                        "ENNEIGEMENT" -> if (section == "ENNEIGEMENT") {
                            snowDate = parser.getAttributeValue(null, "DATE").orEmpty()
                            limitNorth = parser.getAttributeValue(null, "LimiteNord").orEmpty()
                            limitSouth = parser.getAttributeValue(null, "LimiteSud").orEmpty()
                        }
                        "NIVEAU" -> if (section == "ENNEIGEMENT") {
                            snowLevels += SnowLevel(
                                altitude = parser.getAttributeValue(null, "ALTI")?.toIntOrNull() ?: 0,
                                northCm = parser.getAttributeValue(null, "N")?.toIntOrNull() ?: 0,
                                southCm = parser.getAttributeValue(null, "S")?.toIntOrNull() ?: 0,
                            )
                        }
                        "NEIGEFRAICHE" -> if (section == "NEIGEFRAICHE") {
                            freshSnowAltitude = parser.getAttributeValue(null, "ALTITUDESS").orEmpty()
                        }
                        "NEIGE24H" -> if (section == "NEIGEFRAICHE") {
                            freshSnow += FreshSnowDay(
                                date = parser.getAttributeValue(null, "DATE").orEmpty(),
                                minCm = parser.getAttributeValue(null, "SS24Min").orEmpty(),
                                maxCm = parser.getAttributeValue(null, "SS24Max").orEmpty(),
                            )
                        }
                        "METEO" -> if (section == "METEO") {
                            windAltLow = parser.getAttributeValue(null, "ALTITUDEVENT1")
                                ?: parser.getAttributeValue(null, "ALTITUDEEVENT1").orEmpty()
                            windAltHigh = parser.getAttributeValue(null, "ALTITUDEVENT2")
                                ?: parser.getAttributeValue(null, "ALTITUDEEVENT2").orEmpty()
                        }
                        "ECHEANCE" -> if (section == "METEO") {
                            val code = parser.getAttributeValue(null, "TEMPSSENSIBLE")?.toIntOrNull()
                            weatherSlots += WeatherSlot(
                                dateTime = parser.getAttributeValue(null, "DATE").orEmpty(),
                                weatherCode = code,
                                weatherLabel = weatherLabel(code),
                                iso0 = parser.getAttributeValue(null, "ISO0").orEmpty(),
                                rainSnowLimit = parser.getAttributeValue(null, "PLUIENEIGE").orEmpty(),
                                windLowDir = parser.getAttributeValue(null, "DD1").orEmpty(),
                                windLowKmh = parser.getAttributeValue(null, "FF1").orEmpty(),
                                windHighDir = parser.getAttributeValue(null, "DD2").orEmpty(),
                                windHighKmh = parser.getAttributeValue(null, "FF2").orEmpty(),
                                seaOfClouds = parser.getAttributeValue(null, "MERNUAGES").orEmpty(),
                            )
                        }
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "RESUME" -> if (section == "CARTOUCHERISQUE") summary = text
                            "ACCIDENTEL" -> if (section == "CARTOUCHERISQUE") accidental = text
                            "NATUREL" -> if (section == "CARTOUCHERISQUE") natural = text
                            "RisqueJ2" -> if (section == "CARTOUCHERISQUE") riskJ2Label = text
                            "CommentaireRisqueJ2" -> if (section == "CARTOUCHERISQUE") commentJ2 = text
                            "TITRE" -> if (section == "STABILITE") stabilityTitle = text
                            "TEXTE", "TEXTESANSTITRE" -> when (section) {
                                "STABILITE" -> if (stabilityText.isEmpty() || currentTag == "TEXTE") {
                                    stabilityText = text
                                }
                                "QUALITE" -> snowQuality = text
                            }
                            "COMMENTAIRE" -> if (section == "METEO") weatherComment = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == section) section = ""
                    currentTag = ""
                }
            }
            event = parser.next()
        }

        if (stabilityText.isEmpty()) {
            stabilityText = listOf(stabilityTitle, summary).filter { it.isNotBlank() }.joinToString("\n\n")
        }

        return BeraBulletin(
            massifId = massifId,
            massifName = massifName,
            bulletinDate = bulletinDate,
            validityDate = validityDate.ifBlank { dateRiskJ2 },
            diffusionDate = diffusionDate,
            amendment = amendment,
            risk = RiskInfo(
                risk1 = risk1,
                risk2 = risk2,
                riskMax = riskMax,
                altitude = altitude,
                loc1 = loc1,
                loc2 = loc2,
                comment = riskComment,
                riskMaxJ2 = riskMaxJ2,
                riskJ2Label = riskJ2Label,
                commentJ2 = commentJ2,
            ),
            slopes = SlopeRose(n, ne, e, se, s, sw, w, nw, slopeComment),
            summary = summary,
            accidental = accidental,
            natural = natural,
            stabilityTitle = stabilityTitle,
            stabilityText = stabilityText,
            snowQuality = snowQuality,
            snowCover = if (snowLevels.isEmpty() && snowDate.isBlank()) {
                null
            } else {
                SnowCover(snowDate, limitNorth, limitSouth, snowLevels)
            },
            freshSnowAltitude = freshSnowAltitude,
            freshSnow = freshSnow,
            weatherComment = weatherComment,
            windAltitudeLow = windAltLow,
            windAltitudeHigh = windAltHigh,
            weatherSlots = weatherSlots,
            rawXml = xml,
        )
    }

    fun riskLabel(level: Int?): String = when (level) {
        1 -> "Faible"
        2 -> "Limité"
        3 -> "Marqué"
        4 -> "Fort"
        5 -> "Très fort"
        else -> "Non estimé"
    }

    fun weatherLabel(code: Int?): String = when (code) {
        0 -> "Clair"
        1 -> "Peu nuageux"
        2 -> "Nuageux"
        3 -> "Très nuageux"
        4 -> "Couvert"
        6 -> "Voilé"
        7 -> "Mer de nuages"
        32 -> "Brouillard"
        38 -> "Brouillard givrant"
        51 -> "Pluie faible"
        53 -> "Pluie forte"
        58 -> "Pluie et neige mêlées"
        59 -> "Pluie verglaçante"
        61 -> "Neige faible"
        63 -> "Neige forte"
        70 -> "Averses"
        71 -> "Rares averses"
        77 -> "Averses de pluie et neige"
        80 -> "Averses de neige"
        85 -> "Averses de grêle"
        90 -> "Orages"
        99 -> "Orages violents"
        else -> "Conditions variables"
    }

    private fun decode(value: String): String {
        return value
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")
    }
}
