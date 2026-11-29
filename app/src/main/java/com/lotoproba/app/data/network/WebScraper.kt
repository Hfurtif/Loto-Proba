package com.lotoproba.app.data.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.lotoproba.app.data.model.LotoDraw
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONTokener
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern
import kotlin.coroutines.resume

class WebScraper(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
    private val retryDelayMs: Long = 500L,
    private val webViewTextFetcher: (suspend (Context, String) -> Result<String>)? = null
) {

    companion object {
        const val MAX_RETRIES = 2
        const val WEBVIEW_TIMEOUT_MS = 15_000L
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
        "(?:Lundi|Mardi|Mercredi|Jeudi|Vendredi|Samedi|Dimanche)?\\s*(\\d{1,2})(?:er)?\\s+([a-zA-Zéûàôïêç]+)\\.?\\s+(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )

    private val anyFrenchDateHeaderRegex = Pattern.compile(
        "(?:(Lundi|Mardi|Mercredi|Jeudi|Vendredi|Samedi|Dimanche)\\s+)?(?:(\\d{1,2})(?:er)?\\s+)?([a-zA-Zéûàôïêç]+)\\.?\\s+(\\d{4})",
        Pattern.CASE_INSENSITIVE
    )

    private val numericDateRegex = Pattern.compile(
        "(\\b\\d{4}[-/.]\\d{1,2}[-/.]\\d{1,2}\\b|\\b\\d{1,2}[-/.]\\d{1,2}[-/.]\\d{2,4}\\b)"
    )

    private val timeTokenRegex = Regex("^\\d{1,2}h\\d{2}$", RegexOption.IGNORE_CASE)
    private val segmentSplitRegex = Regex("[-;,\\s/:|\\[\\]()]+")

    private fun normalizeHttpUrl(url: String): String {
        val trimmedUrl = url.trim()
        return if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
            "https://$trimmedUrl"
        } else {
            trimmedUrl
        }
    }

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

        val formattedUrl = normalizeHttpUrl(trimmedUrl)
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
     * Solution de secours : charge l'URL dans un WebView caché (jusqu'à 15 s),
     * récupère document.body.innerText via evaluateJavascript et le renvoie pour analyse.
     */
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun fetchBodyTextViaWebView(
        context: Context,
        url: String,
        timeoutMs: Long = WEBVIEW_TIMEOUT_MS
    ): Result<String> {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty() || trimmedUrl.startsWith("asset://")) {
            return Result.failure(IllegalArgumentException("URL web requise pour le chargement WebView."))
        }
        val formattedUrl = normalizeHttpUrl(trimmedUrl)

        webViewTextFetcher?.let { customFetcher ->
            return customFetcher(context, formattedUrl)
        }

        return withContext(Dispatchers.Main) {
            var webView: WebView? = null
            var bestTextSoFar = ""
            val mainHandler = Handler(Looper.getMainLooper())
            var pollRunnable: Runnable? = null

            fun cleanupWebView() {
                pollRunnable?.let { mainHandler.removeCallbacks(it) }
                pollRunnable = null
                webView?.apply {
                    stopLoading()
                    destroy()
                }
                webView = null
            }

            try {
                val timedResult = withTimeoutOrNull(timeoutMs) {
                    suspendCancellableCoroutine<Result<String>> { continuation ->
                        val finished = AtomicBoolean(false)
                        var pollsCount = 0

                        fun completeOnce(result: Result<String>) {
                            if (finished.compareAndSet(false, true)) {
                                cleanupWebView()
                                if (continuation.isActive) {
                                    continuation.resume(result)
                                }
                            }
                        }

                        continuation.invokeOnCancellation {
                            mainHandler.post { cleanupWebView() }
                        }

                        val view = WebView(context.applicationContext).apply {
                            visibility = View.INVISIBLE
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.loadsImagesAutomatically = false
                            settings.blockNetworkImage = true
                            settings.userAgentString = USER_AGENT
                        }
                        webView = view

                        fun scheduleEvaluate(targetView: WebView, delayMs: Long) {
                            pollRunnable?.let { mainHandler.removeCallbacks(it) }
                            val runnable = Runnable {
                                if (finished.get()) return@Runnable
                                targetView.evaluateJavascript(
                                    "(function(){ return (document.body && document.body.innerText) ? document.body.innerText : ''; })();"
                                ) { rawJson ->
                                    if (finished.get()) return@evaluateJavascript
                                    val decoded = decodeEvaluateJsString(rawJson)
                                    if (decoded.length > bestTextSoFar.length) {
                                        bestTextSoFar = decoded
                                    }
                                    pollsCount++
                                    val hasDraws = decoded.isNotBlank() &&
                                        parseFormattedText(decoded, "wv_probe").parsedDraws.isNotEmpty()
                                    if (hasDraws) {
                                        completeOnce(Result.success(decoded))
                                    } else if ((decoded.length > 300 && pollsCount >= 2) || pollsCount >= 6) {
                                        if (bestTextSoFar.isNotBlank()) {
                                            completeOnce(Result.success(bestTextSoFar))
                                        } else {
                                            completeOnce(
                                                Result.failure(
                                                    IOException("La page rendue par WebView ne contient aucun texte exploitable.")
                                                )
                                            )
                                        }
                                    } else {
                                        scheduleEvaluate(targetView, 1200L)
                                    }
                                }
                            }
                            pollRunnable = runnable
                            mainHandler.postDelayed(runnable, delayMs)
                        }

                        view.webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                super.onPageFinished(view, loadedUrl)
                                if (view != null && !finished.get()) {
                                    scheduleEvaluate(view, 1000L)
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true && !finished.get()) {
                                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                        ?: "erreur de chargement WebView"
                                    completeOnce(
                                        Result.failure(
                                            IOException("Échec du chargement JavaScript ($desc). Les données locales restent disponibles.")
                                        )
                                    )
                                }
                            }
                        }

                        view.layout(0, 0, 1080, 1920)
                        view.loadUrl(formattedUrl)
                    }
                }

                timedResult ?: if (bestTextSoFar.isNotBlank()) {
                    Result.success(bestTextSoFar)
                } else {
                    Result.failure(
                        IOException("Délai d'attente dépassé (15 s) lors du rendu JavaScript de la page. Les données locales restent disponibles.")
                    )
                }
            } finally {
                cleanupWebView()
            }
        }
    }

    private fun decodeEvaluateJsString(rawJson: String?): String {
        if (rawJson.isNullOrBlank() || rawJson == "null" || rawJson == "undefined") return ""
        return try {
            val parsed = JSONTokener(rawJson).nextValue()
            if (parsed is String) parsed else rawJson
        } catch (_: Exception) {
            rawJson.trim()
                .removeSurrounding("\"")
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        }
    }

    /**
     * Tente d'abord OkHttp, puis bascule sur un WebView caché (jusqu'à 15 s) si la page semble
     * chargée par JavaScript ou si 0 tirage n'est détecté alors que la page répond.
     */
    suspend fun fetchAndParseUrl(
        url: String,
        sourceId: String,
        parserPreset: String = "AUTO",
        context: Context? = null
    ): Result<ImportReport> {
        val fetchResult = fetchUrl(url)
        if (fetchResult.isFailure) {
            return Result.failure(
                fetchResult.exceptionOrNull() ?: IOException("Impossible de joindre la source.")
            )
        }

        val rawContent = fetchResult.getOrNull().orEmpty()
        var report = parseDraws(rawContent, sourceId, parserPreset)

        if (context != null && (isLikelyJsOrProtectedPage(rawContent) || report.parsedDraws.isEmpty())) {
            val webViewResult = fetchBodyTextViaWebView(context, url, WEBVIEW_TIMEOUT_MS)
            if (webViewResult.isSuccess) {
                val bodyText = webViewResult.getOrNull().orEmpty()
                val webViewReport = parseFormattedText(bodyText, sourceId)
                if (webViewReport.parsedDraws.isNotEmpty() || report.parsedDraws.isEmpty()) {
                    report = webViewReport
                }
            } else if (report.parsedDraws.isEmpty() && isLikelyJsOrProtectedPage(rawContent)) {
                val wvEx = webViewResult.exceptionOrNull()
                if (wvEx != null) {
                    return Result.failure(wvEx)
                }
            }
        }

        return Result.success(report)
    }

    /**
     * Teste une URL ou source avant enregistrement et prévisualise les 5 premiers tirages détectés.
     */
    suspend fun testSource(
        url: String,
        parserPreset: String = "AUTO",
        previewSourceId: String = "preview_source",
        context: Context? = null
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
        var report = parseDraws(rawContent, previewSourceId, parserPreset)

        if (context != null && (isLikelyJsOrProtectedPage(rawContent) || report.parsedDraws.isEmpty())) {
            val webViewResult = fetchBodyTextViaWebView(context, trimmed, WEBVIEW_TIMEOUT_MS)
            if (webViewResult.isSuccess) {
                val bodyText = webViewResult.getOrNull().orEmpty()
                val wvReport = parseFormattedText(bodyText, previewSourceId)
                if (wvReport.parsedDraws.isNotEmpty() || report.parsedDraws.isEmpty()) {
                    report = wvReport
                }
            }
        }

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
            lower.contains("just a moment") ||
            lower.contains("af_initdatacallback")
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

        val bestValid = candidates.filter { it.parsedDraws.isNotEmpty() }.maxByOrNull { it.validCount }
        if (bestValid != null) return bestValid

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

        val frenchBlocks = extractFrenchDateBlocks(cleanText, sourceId)
        if (frenchBlocks.isNotEmpty()) {
            frenchBlocks.forEachIndexed { idx, candidate ->
                if (candidate.invalidReason == null && candidate.draw != null && candidate.draw.isValid()) {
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
        val draw: LotoDraw?,
        val rawText: String,
        val invalidReason: String? = null
    )

    private data class DateHeaderMatch(
        val start: Int,
        val end: Int,
        val dateString: String?,
        val rawHeader: String,
        val reportInvalidIfMissingDay: Boolean
    )

    private fun stripHtmlToText(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
            .replace(Regex("(?i)<br\\s*/?>"), "\n")
            .replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
            .replace("&eacute;", "é")
            .replace("&egrave;", "è")
            .replace("&ecirc;", "ê")
            .replace("&agrave;", "à")
            .replace("&ucirc;", "û")
            .replace("&ocirc;", "ô")
            .replace("&icirc;", "î")
            .replace("&ccedil;", "ç")
    }

    private fun isValidCalendarDate(year: Int, month: Int, day: Int): Boolean {
        return try {
            LocalDate.of(year, month, day)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun extractFrenchDateBlocks(cleanText: String, sourceId: String): List<CandidateDraw> {
        val headers = mutableListOf<DateHeaderMatch>()
        val headerMatcher = anyFrenchDateHeaderRegex.matcher(cleanText)

        while (headerMatcher.find()) {
            val weekday = headerMatcher.group(1)
            val dayStr = headerMatcher.group(2)
            val monthName = (headerMatcher.group(3) ?: "").lowercase(Locale.ROOT)
            val yearStr = headerMatcher.group(4) ?: continue

            val monthNumber = frenchMonths[monthName] ?: continue
            val rawHeader = headerMatcher.group(0)?.trim().orEmpty()

            if (dayStr == null) {
                headers.add(
                    DateHeaderMatch(
                        start = headerMatcher.start(),
                        end = headerMatcher.end(),
                        dateString = null,
                        rawHeader = rawHeader,
                        reportInvalidIfMissingDay = weekday != null
                    )
                )
            } else {
                val dayInt = dayStr.toIntOrNull()
                val monthInt = monthNumber.toIntOrNull()
                val yearInt = yearStr.toIntOrNull()
                if (dayInt != null && monthInt != null && yearInt != null &&
                    isValidCalendarDate(yearInt, monthInt, dayInt)
                ) {
                    val formattedDate = "$yearStr-$monthNumber-${dayStr.padStart(2, '0')}"
                    headers.add(
                        DateHeaderMatch(
                            start = headerMatcher.start(),
                            end = headerMatcher.end(),
                            dateString = formattedDate,
                            rawHeader = rawHeader,
                            reportInvalidIfMissingDay = false
                        )
                    )
                } else {
                    headers.add(
                        DateHeaderMatch(
                            start = headerMatcher.start(),
                            end = headerMatcher.end(),
                            dateString = null,
                            rawHeader = rawHeader,
                            reportInvalidIfMissingDay = true
                        )
                    )
                }
            }
        }

        if (headers.isEmpty()) return emptyList()

        val results = mutableListOf<CandidateDraw>()
        for (i in headers.indices) {
            val current = headers[i]
            if (current.dateString == null) {
                if (current.reportInvalidIfMissingDay) {
                    results.add(
                        CandidateDraw(
                            draw = null,
                            rawText = current.rawHeader,
                            invalidReason = "Date incomplète ou invalide (jour absent ou invalide) : ${current.rawHeader}"
                        )
                    )
                }
                continue
            }

            val startPos = current.end
            val endPos = if (i + 1 < headers.size) {
                headers[i + 1].start
            } else {
                (startPos + 500).coerceAtMost(cleanText.length)
            }

            if (startPos >= cleanText.length || endPos <= startPos) continue
            val subText = cleanText.substring(startPos, endPos.coerceAtMost(cleanText.length))

            val candidateLine = findResultLineInBlock(subText) ?: continue
            val segmentToParse = extractNumberSegmentFromLine(candidateLine)
            if (segmentToParse.isBlank()) continue

            val extractedTokens = extractNumberTokens(segmentToParse)
            if (extractedTokens.isEmpty()) continue

            if (extractedTokens.size < 5) {
                results.add(
                    CandidateDraw(
                        draw = null,
                        rawText = "${current.dateString} : $candidateLine",
                        invalidReason = "Nombre insuffisant de numéros (${extractedTokens.size}/5 trouvés)"
                    )
                )
                continue
            }

            val nums = extractedTokens.take(5)
            val rawSnippet = "${current.dateString} : ${nums.joinToString("-")}"

            val invalidReason = when {
                nums.any { it !in 0..90 } ->
                    "Numéro(s) hors bornes [0..90] ou collés : ${nums.filter { it !in 0..90 }.joinToString()}"
                nums.toSet().size != 5 ->
                    "Doublon détecté parmi les numéros : ${nums.joinToString()}"
                else -> null
            }

            results.add(
                CandidateDraw(
                    draw = if (invalidReason == null) {
                        LotoDraw(
                            sourceId = sourceId,
                            dateString = current.dateString,
                            drawName = "Tirage Officiel",
                            n1 = nums[0],
                            n2 = nums[1],
                            n3 = nums[2],
                            n4 = nums[3],
                            n5 = nums[4]
                        )
                    } else null,
                    rawText = rawSnippet,
                    invalidReason = invalidReason
                )
            )
        }

        return results
    }

    private fun findResultLineInBlock(subText: String): String? {
        for (rawLine in subText.lines()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            if (line.contains("RESULTAT", ignoreCase = true)) {
                return line
            }
            val cleanedForDigits = line.split(segmentSplitRegex)
                .filter { it.isNotBlank() && !timeTokenRegex.matches(it) }
            if (cleanedForDigits.any { token -> token.any { it.isDigit() } }) {
                return line
            }
        }
        return null
    }

    private fun extractNumberSegmentFromLine(line: String): String {
        if (!line.contains("//")) return line
        val parts = line.split("//")
        return parts.firstOrNull { segment ->
            segment.split(segmentSplitRegex)
                .filter { it.isNotBlank() && !timeTokenRegex.matches(it) }
                .any { token -> token.any { it.isDigit() } }
        } ?: ""
    }

    private fun extractNumberTokens(segment: String): List<Int> {
        val rawTokens = segment.split(segmentSplitRegex)
            .map { it.trim() }
            .filter { it.isNotBlank() && !timeTokenRegex.matches(it) }
            .filter { token -> token.any { it.isDigit() } }

        val numbers = mutableListOf<Int>()
        for (token in rawTokens) {
            val parsed = token.toIntOrNull()
            if (parsed != null) {
                numbers.add(parsed)
            } else {
                // Jeton malformé (ex: 14.43 ou 14a43) : marque invalide pour éviter un faux positif à 5 numéros
                numbers.add(-1)
            }
        }
        return numbers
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

        val frMatcher = frenchDateRegex.matcher(remainingText)
        if (frMatcher.find()) {
            val day = frMatcher.group(1)
            val monthName = (frMatcher.group(2) ?: "").lowercase(Locale.ROOT)
            val year = frMatcher.group(3)
            val monthNumber = frenchMonths[monthName]
            if (day != null && year != null && monthNumber != null) {
                val dInt = day.toIntOrNull()
                val mInt = monthNumber.toIntOrNull()
                val yInt = year.toIntOrNull()
                if (dInt != null && mInt != null && yInt != null && isValidCalendarDate(yInt, mInt, dInt)) {
                    dateString = "$year-$monthNumber-${day.padStart(2, '0')}"
                    remainingText = remainingText.substring(0, frMatcher.start()) + " " + remainingText.substring(frMatcher.end())
                }
            }
        }

        if (dateString == null) {
            val dateMatcher = numericDateRegex.matcher(remainingText)
            if (dateMatcher.find()) {
                val rawDate = dateMatcher.group(1)
                dateString = normalizeDate(rawDate)
                remainingText = remainingText.substring(0, dateMatcher.start()) + " " + remainingText.substring(dateMatcher.end())
            }
        }

        val segment = extractNumberSegmentFromLine(remainingText)
        val extractedNumbers = extractNumberTokens(segment)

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
