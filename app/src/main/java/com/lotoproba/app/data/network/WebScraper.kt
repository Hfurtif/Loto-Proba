package com.lotoproba.app.data.network

import com.lotoproba.app.data.model.LotoDraw
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class WebScraper(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val retryDelayMs: Long = 500L
) {

    companion object {
        const val MAX_RETRIES = 2
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; LotoProba) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }

    private val frenchMonths = mapOf(
        "janvier" to "01",
        "janv" to "01",
        "février" to "02",
        "fevrier" to "02",
        "févr" to "02",
        "fevr" to "02",
        "mars" to "03",
        "avril" to "04",
        "avr" to "04",
        "mai" to "05",
        "juin" to "06",
        "juillet" to "07",
        "juil" to "07",
        "août" to "08",
        "aout" to "08",
        "septembre" to "09",
        "sept" to "09",
        "octobre" to "10",
        "oct" to "10",
        "novembre" to "11",
        "nov" to "11",
        "décembre" to "12",
        "decembre" to "12",
        "déc" to "12",
        "dec" to "12"
    )

    private val frenchDateRegex = Pattern.compile(
        "(?:Lundi|Mardi|Mercredi|Jeudi|Vendredi|Samedi|Dimanche)?\\s*(\\d{1,2})\\s+([a-zA-Zéûàôïêç]+)\\.?\\s+(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )

    private val numericDateRegex = Pattern.compile(
        "(\\b\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b)"
    )

    /**
     * Télécharge le contenu HTML/texte/CSV avec User-Agent, délai maximal de 15 s et jusqu'à 2 réessais (backoff progressif).
     */
    suspend fun fetchUrl(url: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty() || trimmedUrl.startsWith("asset://")) {
            return@withContext Result.failure(
                IllegalArgumentException("Cette source utilise des données locales et ne nécessite pas de requête réseau.")
            )
        }

        val formattedUrl = if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            "https://$trimmedUrl"
        } else {
            trimmedUrl
        }

        var lastError: IOException? = null

        for (attempt in 0..MAX_RETRIES) {
            if (attempt > 0 && retryDelayMs > 0L) {
                delay(retryDelayMs * attempt)
            }

            try {
                val request = Request.Builder()
                    .url(formattedUrl)
                    .header("User-Agent", USER_AGENT)
                    .header(
                        "Accept",
                        "text/html,application/xhtml+xml,application/xml;q=0.9,text/csv,text/plain;q=0.8,*/*;q=0.5"
                    )
                    .header("Accept-Language", "fr-FR,fr;q=0.9,en-US;q=0.8,en;q=0.7")
                    .build()

                client.newCall(request).execute().use { response ->
                    val code = response.code
                    if (!response.isSuccessful) {
                        val ioEx = IOException("Page web inaccessible (HTTP $code). Les données locales sont conservées.")
                        lastError = ioEx
                        if (code in 500..599 || code == 429) {
                            // Erreur serveur transitoire : éligible au réessai
                            return@use
                        }
                        return@withContext Result.failure(ioEx)
                    }

                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@withContext Result.failure(
                            IOException("La page web a répondu sans contenu exploitable. Utilisez l'import manuel / CSV si la page nécessite JavaScript.")
                        )
                    }
                    return@withContext Result.success(body)
                }
            } catch (e: SocketTimeoutException) {
                lastError = IOException(
                    "Délai d'attente dépassé (15 s) lors du chargement de la page. Les données locales restent disponibles.",
                    e
                )
            } catch (e: InterruptedIOException) {
                lastError = IOException(
                    "Délai d'attente dépassé (15 s) lors de la lecture de la page. Les données locales restent disponibles.",
                    e
                )
            } catch (e: UnknownHostException) {
                lastError = IOException(
                    "Connexion réseau impossible (hôte introuvable ou mode hors ligne). Les données locales restent disponibles.",
                    e
                )
            } catch (e: ConnectException) {
                lastError = IOException(
                    "Impossible d'établir la connexion avec la page distante. Les données locales restent disponibles.",
                    e
                )
            } catch (e: Exception) {
                lastError = IOException(
                    "Échec de lecture de la page distante (${e.localizedMessage ?: "erreur réseau"}). Les données locales restent disponibles.",
                    e
                )
            }
        }

        Result.failure(
            lastError ?: IOException("Échec de connexion à la page distante après ${MAX_RETRIES + 1} tentatives.")
        )
    }

    /**
     * Teste une URL ou source avant enregistrement et prévisualise les 5 premiers tirages détectés.
     */
    suspend fun testSource(
        url: String,
        parserPreset: String = "AUTO",
        previewSourceId: String = "preview_source"
    ): SourceTestResult {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) {
            return SourceTestResult(
                isSuccess = false,
                message = "Veuillez saisir une URL valide (https://...) ou une source CSV."
            )
        }

        val fetchResult = fetchUrl(trimmed)
        if (fetchResult.isFailure) {
            return SourceTestResult(
                isSuccess = false,
                message = fetchResult.exceptionOrNull()?.message
                    ?: "Impossible de joindre la source."
            )
        }

        val rawContent = fetchResult.getOrNull().orEmpty()
        val report = parseDraws(rawContent, previewSourceId, parserPreset)
        if (report.parsedDraws.isEmpty()) {
            val jsWarning = if (isLikelyJsOrProtectedPage(rawContent)) {
                "Cette page semble générée par JavaScript ou protégée. Copiez les résultats puis utilisez « Importer CSV » (import manuel) ou une URL CSV directe."
            } else {
                "Aucun tirage valide (date + 5 numéros entre 0 et 90) détecté (${report.invalidCount} ligne(s) rejetée(s)). Essayez un autre mode de lecture ou l'import manuel."
            }
            return SourceTestResult(
                isSuccess = false,
                validCount = 0,
                duplicateCount = report.duplicateCount,
                invalidCount = report.invalidCount,
                message = jsWarning
            )
        }

        return SourceTestResult(
            isSuccess = true,
            previewDraws = report.parsedDraws.take(5),
            validCount = report.validCount,
            duplicateCount = report.duplicateCount,
            invalidCount = report.invalidCount,
            message = "${report.validCount} tirage(s) valide(s) détecté(s) (${report.invalidCount} rejeté(s))."
        )
    }

    fun isLikelyJsOrProtectedPage(rawContent: String): Boolean {
        val lower = rawContent.lowercase(Locale.ROOT)
        return lower.contains("<noscript") ||
            lower.contains("enable javascript") ||
            lower.contains("activer javascript") ||
            lower.contains("id=\"root\"") ||
            lower.contains("id=\"app\"") ||
            lower.contains("cf-browser-verification") ||
            lower.contains("just a moment")
    }

    /**
     * Analyse et extrait les tirages selon le preset :
     * CSV, HTML_TABLE, TEXTE (TEXT_REGEX), ou AUTO (essaie dans l'ordre).
     * Dédoublonne strictement par date (une seule entrée conservée par dateString).
     */
    fun parseDraws(
        rawContent: String,
        sourceId: String,
        parserPreset: String = "AUTO"
    ): ImportReport {
        if (rawContent.isBlank()) {
            return ImportReport(0, 0, 0, 0, emptyList(), emptyList())
        }

        return when (parserPreset.uppercase(Locale.ROOT)) {
            "CSV" -> parseCsvLines(rawContent, sourceId)
            "HTML_TABLE" -> parseHtmlTable(rawContent, sourceId)
            "TEXTE", "TEXT_REGEX", "TEXT" -> parseFormattedText(rawContent, sourceId)
            else -> parseAuto(rawContent, sourceId)
        }
    }

    private fun parseAuto(rawContent: String, sourceId: String): ImportReport {
        val candidates = mutableListOf<ImportReport>()

        if (rawContent.contains("<table", ignoreCase = true) || rawContent.contains("<tr", ignoreCase = true)) {
            candidates.add(parseHtmlTable(rawContent, sourceId))
        }
        candidates.add(parseFormattedText(rawContent, sourceId))
        candidates.add(parseCsvLines(rawContent, sourceId))

        // Retourne le premier parseur donnant des tirages valides en privilégiant celui qui en extrait le plus
        val bestValid = candidates.filter { it.parsedDraws.isNotEmpty() }.maxByOrNull { it.validCount }
        if (bestValid != null) return bestValid

        // Sinon retourne celui ayant au moins traité du contenu/lignes invalides pour afficher un diagnostic utile
        return candidates.maxByOrNull { it.invalidCount } ?: ImportReport(0, 0, 0, 0, emptyList(), emptyList())
    }

    /**
     * Parseur dédié aux fichiers/collages CSV ou lignes texte structurées (date + 5 numéros).
     */
    fun parseCsvLines(rawContent: String, sourceId: String): ImportReport {
        return parseLineCollection(rawContent.lines(), sourceId)
    }

    /**
     * Parseur dédié aux tableaux HTML (<table> / <tr> / <td> / <th>).
     */
    fun parseHtmlTable(html: String, sourceId: String): ImportReport {
        val rows = extractLinesFromHtmlTable(html)
        if (rows.isEmpty()) {
            return ImportReport(0, 0, 0, 0, emptyList(), emptyList())
        }
        return parseLineCollection(rows, sourceId)
    }

    /**
     * Parseur dédié au texte libre ou pages Google Sites (dates en français ou numériques + séquences de 5 numéros).
     */
    fun parseFormattedText(rawContent: String, sourceId: String): ImportReport {
        val cleanText = stripHtmlToText(rawContent)

        val validDraws = mutableListOf<LotoDraw>()
        val invalidLines = mutableListOf<InvalidLineReport>()
        val seenDates = mutableSetOf<String>()
        var inInputDuplicates = 0

        // 1. Extraction par blocs de dates françaises ("Samedi 07 novembre 2026 ...")
        val frenchBlocks = extractFrenchDateBlocks(cleanText, sourceId)
        if (frenchBlocks.isNotEmpty()) {
            frenchBlocks.forEachIndexed { idx, candidate ->
                if (candidate.invalidReason == null && candidate.draw.isValid()) {
                    if (candidate.draw.dateString !in seenDates) {
                        seenDates.add(candidate.draw.dateString)
                        validDraws.add(candidate.draw)
                    } else {
                        inInputDuplicates++
                    }
                } else {
                    invalidLines.add(
                        InvalidLineReport(
                            lineNumber = idx + 1,
                            rawText = candidate.rawText,
                            reason = candidate.invalidReason ?: "Format non conforme aux règles [0..90]"
                        )
                    )
                }
            }
            if (validDraws.isNotEmpty() || invalidLines.isNotEmpty()) {
                return ImportReport(
                    totalProcessed = frenchBlocks.size,
                    validCount = validDraws.size,
                    duplicateCount = inInputDuplicates,
                    invalidCount = invalidLines.size,
                    invalidLines = invalidLines,
                    parsedDraws = validDraws
                )
            }
        }

        // 2. Fallback sur lignes textuelles (ex: "2026-11-07 : 12, 45, 68, 89, 05" ou "07/11/2026 ; 12 ; ...")
        return parseLineCollection(cleanText.lines(), sourceId)
    }

    private fun parseLineCollection(lines: List<String>, sourceId: String): ImportReport {
        val validDraws = mutableListOf<LotoDraw>()
        val invalidLines = mutableListOf<InvalidLineReport>()
        val seenDates = mutableSetOf<String>()
        var inInputDuplicates = 0
        var lineIndex = 0

        for (line in lines) {
            lineIndex++
            val trimmed = line.trim()
            if (trimmed.isBlank() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                continue
            }
            if (trimmed.contains("date", ignoreCase = true) &&
                (trimmed.contains("n1", ignoreCase = true) || trimmed.contains("num", ignoreCase = true))
            ) {
                continue
            }

            when (val parseResult = parseSingleLine(trimmed, sourceId, lineIndex)) {
                is LineParseResult.Success -> {
                    if (parseResult.draw.dateString !in seenDates) {
                        seenDates.add(parseResult.draw.dateString)
                        validDraws.add(parseResult.draw)
                    } else {
                        inInputDuplicates++
                    }
                }
                is LineParseResult.Invalid -> invalidLines.add(parseResult.report)
                is LineParseResult.Ignored -> Unit
            }
        }

        return ImportReport(
            totalProcessed = lineIndex,
            validCount = validDraws.size,
            duplicateCount = inInputDuplicates,
            invalidCount = invalidLines.size,
            invalidLines = invalidLines,
            parsedDraws = validDraws
        )
    }

    private data class CandidateDraw(
        val draw: LotoDraw,
        val rawText: String,
        val invalidReason: String? = null
    )

    private fun stripHtmlToText(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
    }

    private fun extractFrenchDateBlocks(cleanText: String, sourceId: String): List<CandidateDraw> {
        val numberSequenceRegex = Pattern.compile(
            "(\\d{1,3})\\s*[-;,\\s/]+\\s*(\\d{1,3})\\s*[-;,\\s/]+\\s*(\\d{1,3})\\s*[-;,\\s/]+\\s*(\\d{1,3})\\s*[-;,\\s/]+\\s*(\\d{1,3})"
        )

        val dateMatches = mutableListOf<Triple<Int, Int, String>>()
        val matcher = frenchDateRegex.matcher(cleanText)
        while (matcher.find()) {
            val day = matcher.group(1) ?: continue
            val monthName = (matcher.group(2) ?: "").lowercase(Locale.ROOT)
            val year = matcher.group(3) ?: continue

            val monthNumber = frenchMonths[monthName]
            if (monthNumber != null) {
                val formattedDate = "$year-$monthNumber-${day.padStart(2, '0')}"
                dateMatches.add(Triple(matcher.start(), matcher.end(), formattedDate))
            }
        }

        if (dateMatches.isEmpty()) return emptyList()

        val results = mutableListOf<CandidateDraw>()
        for (i in 0 until dateMatches.size) {
            val current = dateMatches[i]
            val dateStr = current.third
            // Retire strictement la date détectée : la recherche démarre à current.second (après la date).
            val startPos = current.second
            val endPos = if (i + 1 < dateMatches.size) {
                dateMatches[i + 1].first
            } else {
                (startPos + 400).coerceAtMost(cleanText.length)
            }

            if (startPos >= cleanText.length) continue
            val subText = cleanText.substring(startPos, endPos.coerceAtMost(cleanText.length))

            val numMatcher = numberSequenceRegex.matcher(subText)
            if (numMatcher.find()) {
                val n1 = numMatcher.group(1)?.toIntOrNull() ?: -1
                val n2 = numMatcher.group(2)?.toIntOrNull() ?: -1
                val n3 = numMatcher.group(3)?.toIntOrNull() ?: -1
                val n4 = numMatcher.group(4)?.toIntOrNull() ?: -1
                val n5 = numMatcher.group(5)?.toIntOrNull() ?: -1

                val nums = listOf(n1, n2, n3, n4, n5)
                val rawSnippet = "$dateStr : ${nums.joinToString("-")}"

                val invalidReason = when {
                    nums.any { it !in 0..90 } ->
                        "Numéro(s) hors bornes [0..90] : ${nums.filter { it !in 0..90 }.joinToString()}"
                    nums.toSet().size != 5 ->
                        "Doublon détecté parmi les numéros : ${nums.joinToString()}"
                    else -> null
                }

                results.add(
                    CandidateDraw(
                        draw = LotoDraw(
                            sourceId = sourceId,
                            dateString = dateStr,
                            drawName = "Tirage Officiel",
                            n1 = n1,
                            n2 = n2,
                            n3 = n3,
                            n4 = n4,
                            n5 = n5
                        ),
                        rawText = rawSnippet,
                        invalidReason = invalidReason
                    )
                )
            }
        }

        return results
    }

    private fun extractLinesFromHtmlTable(html: String): List<String> {
        val lines = mutableListOf<String>()
        val trPattern = Pattern.compile("(?is)<tr[^>]*>(.*?)</tr>")
        val tdPattern = Pattern.compile("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
        val tagRemover = Pattern.compile("<[^>]+>")

        val trMatcher = trPattern.matcher(html)
        while (trMatcher.find()) {
            val trContent = trMatcher.group(1) ?: continue
            val tdMatcher = tdPattern.matcher(trContent)
            val cells = mutableListOf<String>()
            while (tdMatcher.find()) {
                val tdContent = tdMatcher.group(1) ?: ""
                val cleanText = tagRemover.matcher(tdContent).replaceAll(" ")
                    .replace("&nbsp;", " ")
                    .trim()
                if (cleanText.isNotBlank()) {
                    cells.add(cleanText)
                }
            }
            if (cells.isNotEmpty()) {
                lines.add(cells.joinToString(" ; "))
            }
        }
        return lines
    }

    private sealed class LineParseResult {
        data class Success(val draw: LotoDraw) : LineParseResult()
        data class Invalid(val report: InvalidLineReport) : LineParseResult()
        object Ignored : LineParseResult()
    }

    private fun parseSingleLine(
        rawLine: String,
        sourceId: String,
        lineNumber: Int
    ): LineParseResult {
        var dateString: String? = null
        var remainingText = rawLine

        // 1. Retirer d'abord une éventuelle date en français avant d'extraire les 5 numéros
        val frMatcher = frenchDateRegex.matcher(remainingText)
        if (frMatcher.find()) {
            val day = frMatcher.group(1)
            val monthName = (frMatcher.group(2) ?: "").lowercase(Locale.ROOT)
            val year = frMatcher.group(3)
            val monthNumber = frenchMonths[monthName]
            if (day != null && year != null && monthNumber != null) {
                dateString = "$year-$monthNumber-${day.padStart(2, '0')}"
                remainingText = remainingText.substring(0, frMatcher.start()) + " " + remainingText.substring(frMatcher.end())
            }
        }

        // 2. Sinon retirer une date numérique (YYYY-MM-DD ou DD/MM/YYYY) avant d'extraire les 5 numéros
        if (dateString == null) {
            val dateMatcher = numericDateRegex.matcher(remainingText)
            if (dateMatcher.find()) {
                val rawDate = dateMatcher.group(1)
                dateString = normalizeDate(rawDate)
                remainingText = remainingText.substring(0, dateMatcher.start()) + " " + remainingText.substring(dateMatcher.end())
            }
        }

        val numberRegex = Pattern.compile("\\b(\\d{1,3})\\b")
        val numMatcher = numberRegex.matcher(remainingText)
        val extractedNumbers = mutableListOf<Int>()
        while (numMatcher.find()) {
            val num = numMatcher.group(1)?.toIntOrNull()
            if (num != null) {
                extractedNumbers.add(num)
            }
        }

        if (extractedNumbers.size < 4 && dateString == null) {
            return LineParseResult.Ignored
        }

        if (extractedNumbers.size < 5) {
            return LineParseResult.Invalid(
                InvalidLineReport(
                    lineNumber = lineNumber,
                    rawText = rawLine,
                    reason = "Nombre insuffisant de numéros (${extractedNumbers.size}/5 trouvés)"
                )
            )
        }

        val fiveNumbers = extractedNumbers.take(5)

        val outOfBounds = fiveNumbers.filter { it !in 0..90 }
        if (outOfBounds.isNotEmpty()) {
            return LineParseResult.Invalid(
                InvalidLineReport(
                    lineNumber = lineNumber,
                    rawText = rawLine,
                    reason = "Numéro(s) hors bornes [0..90] : ${outOfBounds.joinToString(", ")}"
                )
            )
        }

        if (fiveNumbers.toSet().size != 5) {
            return LineParseResult.Invalid(
                InvalidLineReport(
                    lineNumber = lineNumber,
                    rawText = rawLine,
                    reason = "Doublon détecté parmi les numéros : ${fiveNumbers.joinToString(", ")}"
                )
            )
        }

        val finalDate = dateString ?: "2026-01-01"

        return LineParseResult.Success(
            LotoDraw(
                sourceId = sourceId,
                dateString = finalDate,
                n1 = fiveNumbers[0],
                n2 = fiveNumbers[1],
                n3 = fiveNumbers[2],
                n4 = fiveNumbers[3],
                n5 = fiveNumbers[4]
            )
        )
    }

    private fun normalizeDate(raw: String?): String {
        if (raw.isNullOrBlank()) return "2026-01-01"
        val clean = raw.trim().replace('.', '-').replace('/', '-')
        val parts = clean.split('-')
        if (parts.size != 3) return clean

        return try {
            if (parts[0].length == 4) {
                val y = parts[0].toInt()
                val m = parts[1].padStart(2, '0')
                val d = parts[2].padStart(2, '0')
                "$y-$m-$d"
            } else {
                val d = parts[0].padStart(2, '0')
                val m = parts[1].padStart(2, '0')
                val y = if (parts[2].length == 2) "20" + parts[2] else parts[2]
                "$y-$m-$d"
            }
        } catch (_: Exception) {
            clean
        }
    }
}
