package com.lotoproba.app.stats

import com.lotoproba.app.data.model.LotoDraw
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

enum class AuditLight(val label: String) {
    GREEN("Vert — Aucune anomalie détectée"),
    ORANGE("Orange — Écart modéré à surveiller"),
    RED("Rouge — Écart fort détecté")
}

enum class AuditBadge(val label: String) {
    NORMAL("Normal"),
    WATCH("À surveiller"),
    ABNORMAL("Anormal")
}

data class AuditTestResult(
    val id: String,
    val title: String,
    val explanation: String,
    val statisticLabel: String,
    val statisticValue: Double,
    val pValue: Double,
    val badge: AuditBadge
)

data class TemporalRegularityResult(
    val title: String,
    val explanation: String,
    val firstHalfCount: Int,
    val secondHalfCount: Int,
    val firstHalfChi2: Double,
    val firstHalfPValue: Double,
    val secondHalfChi2: Double,
    val secondHalfPValue: Double,
    val minPValue: Double,
    val badge: AuditBadge
)

data class AuditHistoryPoint(
    val drawCount: Int,
    val dateString: String,
    val light: AuditLight,
    val minPValue: Double
)

data class RandomnessAuditReport(
    val totalDrawsAnalyzed: Int,
    val hasEnoughDraws: Boolean,
    val globalLight: AuditLight,
    val minCorePValue: Double,
    val frequencyChiSquare: AuditTestResult,
    val rankMeanMultivariate: AuditTestResult,
    val consecutiveRepetition: AuditTestResult,
    val consecutiveObservedMean: Double,
    val consecutiveZScore: Double,
    val consecutivePairsCount: Int,
    val temporalRegularity: TemporalRegularityResult,
    val permanentNote: String,
    val timelineHistory: List<AuditHistoryPoint>
)

object RandomnessAudit {

    const val TOTAL_NUMBERS = 91 // 0 à 90
    const val COMBINATION_SIZE = 5
    const val PERMANENT_AUDIT_NOTE =
        "Avec plusieurs tests, une p-valeur proche de 0,05 apparaît par hasard environ 1 fois sur 20 par test. " +
            "Seule une anomalie forte et durable est significative. Un voyant vert ne prouve pas le hasard, " +
            "il montre qu'aucune anomalie n'est détectée."

    private const val ITMAX = 1000
    private const val EPS = 3.0e-12
    private const val FPMIN = 1.0e-300

    /**
     * Fonction ln(Gamma(z)) par approximation de Lanczos (haute précision).
     */
    fun logGamma(z: Double): Double {
        val cof = doubleArrayOf(
            76.18009172947146,
            -86.50532032941677,
            24.01409824083091,
            -1.231739572450155,
            0.001208650973866179,
            -0.000005395239384953
        )
        var x = z
        var y = z
        var tmp = x + 5.5
        tmp -= (x + 0.5) * ln(tmp)
        var ser = 1.000000000190015
        for (j in 0 until 6) {
            y += 1.0
            ser += cof[j] / y
        }
        return -tmp + ln(2.5066282746310005 * ser / x)
    }

    /**
     * Fonction gamma incomplète régularisée inférieure P(a, x) par série entière (recommandée pour x < a + 1).
     */
    private fun gammaPSeries(a: Double, x: Double): Double {
        if (x <= 0.0) return 0.0
        val gln = logGamma(a)
        var ap = a
        var sum = 1.0 / a
        var del = sum
        for (n in 1..ITMAX) {
            ap += 1.0
            del *= x / ap
            sum += del
            if (abs(del) < abs(sum) * EPS) {
                return (sum * exp(-x + a * ln(x) - gln)).coerceIn(0.0, 1.0)
            }
        }
        return (sum * exp(-x + a * ln(x) - gln)).coerceIn(0.0, 1.0)
    }

    /**
     * Fonction gamma incomplète régularisée supérieure Q(a, x) par fraction continue (Lentz modifiée, x >= a + 1).
     */
    private fun gammaQContinuedFraction(a: Double, x: Double): Double {
        val gln = logGamma(a)
        var b = x + 1.0 - a
        var c = 1.0 / FPMIN
        var d = if (abs(b) < FPMIN) 1.0 / FPMIN else 1.0 / b
        var h = d
        for (i in 1..ITMAX) {
            val an = -i.toDouble() * (i.toDouble() - a)
            b += 2.0
            d = an * d + b
            if (abs(d) < FPMIN) d = FPMIN
            c = b + an / c
            if (abs(c) < FPMIN) c = FPMIN
            d = 1.0 / d
            val del = d * c
            h *= del
            if (abs(del - 1.0) < EPS) {
                break
            }
        }
        return (exp(-x + a * ln(x) - gln) * h).coerceIn(0.0, 1.0)
    }

    /**
     * Fonction de survie du χ² : P(X >= chi2) pour X ~ χ²(df).
     * Utilise Q(a, x) = 1 - P(a, x) avec a = df / 2 et x = chi2 / 2 :
     * série pour x < a + 1, fraction continue sinon.
     */
    fun chiSqSurvival(chi2: Double, df: Int): Double {
        if (df <= 0 || chi2 <= 0.0) return 1.0
        val a = df / 2.0
        val x = chi2 / 2.0
        return if (x < a + 1.0) {
            (1.0 - gammaPSeries(a, x)).coerceIn(0.0, 1.0)
        } else {
            gammaQContinuedFraction(a, x).coerceIn(0.0, 1.0)
        }
    }

    /**
     * Fonction d'erreur erf(x).
     */
    fun erf(x: Double): Double {
        if (x == 0.0) return 0.0
        val ax = abs(x)
        val x2 = ax * ax
        val p = if (x2 < 1.5) {
            gammaPSeries(0.5, x2)
        } else {
            1.0 - gammaQContinuedFraction(0.5, x2)
        }
        return if (x >= 0.0) p else -p
    }

    /**
     * p-valeur bilatérale de la loi normale centrée réduite : 2 * (1 - Phi(|z|)) = erfc(|z| / sqrt(2)).
     */
    fun normalTwoSidedPValue(z: Double): Double {
        val az = abs(z)
        if (az == 0.0) return 1.0
        val x = (az * az) / 2.0
        return if (x < 1.5) {
            (1.0 - gammaPSeries(0.5, x)).coerceIn(0.0, 1.0)
        } else {
            gammaQContinuedFraction(0.5, x).coerceIn(0.0, 1.0)
        }
    }

    /**
     * Inversion d'une matrice carrée (notamment 5x5) par élimination de Gauss-Jordan avec pivot partiel.
     */
    fun invertMatrix(matrix: Array<DoubleArray>): Array<DoubleArray> {
        val n = matrix.size
        val aug = Array(n) { r ->
            DoubleArray(2 * n) { c ->
                if (c < n) matrix[r][c] else if (c - n == r) 1.0 else 0.0
            }
        }

        for (col in 0 until n) {
            var pivotRow = col
            var maxVal = abs(aug[col][col])
            for (r in col + 1 until n) {
                val candidate = abs(aug[r][col])
                if (candidate > maxVal) {
                    maxVal = candidate
                    pivotRow = r
                }
            }
            require(maxVal > 1e-15) { "Matrice singulière non inversible." }

            if (pivotRow != col) {
                val temp = aug[col]
                aug[col] = aug[pivotRow]
                aug[pivotRow] = temp
            }

            val pivot = aug[col][col]
            for (c in 0 until 2 * n) {
                aug[col][c] /= pivot
            }

            for (r in 0 until n) {
                if (r != col) {
                    val factor = aug[r][col]
                    if (factor != 0.0) {
                        for (c in 0 until 2 * n) {
                            aug[r][c] -= factor * aug[col][c]
                        }
                    }
                }
            }
        }

        return Array(n) { r ->
            DoubleArray(n) { c -> aug[r][c + n] }
        }
    }

    /**
     * Test a) χ² des fréquences pour des tirages donnés.
     */
    fun computeFrequencyChiSquare(draws: List<LotoDraw>): AuditTestResult {
        val m = draws.size
        if (m == 0) {
            return AuditTestResult(
                id = "chi_square_freq",
                title = "a) χ² des fréquences (0 à 90)",
                explanation = "Vérifie si les 91 numéros apparaissent avec des fréquences compatibles avec un tirage équiprobable.",
                statisticLabel = "χ² (dl = 90)",
                statisticValue = 0.0,
                pValue = 1.0,
                badge = AuditBadge.NORMAL
            )
        }

        val counts = IntArray(TOTAL_NUMBERS)
        for (draw in draws) {
            for (n in draw.getNumbersList().distinct()) {
                if (n in 0..90) counts[n]++
            }
        }

        val expected = m * 5.0 / TOTAL_NUMBERS.toDouble()
        var chi2 = 0.0
        for (n in 0 until TOTAL_NUMBERS) {
            val diff = counts[n] - expected
            chi2 += (diff * diff) / expected
        }
        val pVal = chiSqSurvival(chi2, TOTAL_NUMBERS - 1)
        val badge = badgeFromPValue(pVal)

        return AuditTestResult(
            id = "chi_square_freq",
            title = "a) χ² des fréquences (0 à 90)",
            explanation = "Compare les sorties observées de chaque numéro de 0 à 90 à l'attente théorique (${"%.2f".format(expected)} par numéro sur $m tirages).",
            statisticLabel = "χ² (dl = 90)",
            statisticValue = chi2,
            pValue = pVal,
            badge = badge
        )
    }

    /**
     * Test b) Test multivarié de la moyenne par rang (k = 5, N = 91, valeurs décalées à 1..91).
     */
    fun computeRankMeanMultivariateTest(draws: List<LotoDraw>): AuditTestResult {
        val validDraws = draws.mapNotNull { draw ->
            val sortedShifted = draw.getNumbersList()
                .filter { it in 0..90 }
                .distinct()
                .sorted()
                .map { it + 1 }
            if (sortedShifted.size == COMBINATION_SIZE) sortedShifted else null
        }

        val m = validDraws.size
        if (m == 0) {
            return AuditTestResult(
                id = "rank_mean_q",
                title = "b) Moyenne par rang (Q multivarié)",
                explanation = "Vérifie si la position moyenne du 1er au 5e numéro trié suit l'ordre théorique d'un tirage uniforme sans remise.",
                statisticLabel = "Q (dl = 5)",
                statisticValue = 0.0,
                pValue = 1.0,
                badge = AuditBadge.NORMAL
            )
        }

        val k = COMBINATION_SIZE
        val nTotal = TOTAL_NUMBERS

        val meanObs = DoubleArray(k)
        for (vals in validDraws) {
            for (idx in 0 until k) {
                meanObs[idx] += vals[idx].toDouble()
            }
        }
        for (idx in 0 until k) {
            meanObs[idx] /= m.toDouble()
        }

        val mu = DoubleArray(k) { idx ->
            val i = (idx + 1).toDouble()
            i * (nTotal + 1).toDouble() / (k + 1).toDouble()
        }

        val denom = (k + 1).toDouble() * (k + 1).toDouble() * (k + 2).toDouble()
        val factor = (nTotal + 1).toDouble() * (nTotal - k).toDouble() / denom
        val cov = Array(k) { r ->
            DoubleArray(k) { c ->
                val i = minOf(r, c) + 1
                val j = maxOf(r, c) + 1
                i.toDouble() * (k + 1 - j).toDouble() * factor
            }
        }

        val invCov = invertMatrix(cov)
        val diff = DoubleArray(k) { idx -> meanObs[idx] - mu[idx] }

        var qQuad = 0.0
        for (r in 0 until k) {
            var rowSum = 0.0
            for (c in 0 until k) {
                rowSum += invCov[r][c] * diff[c]
            }
            qQuad += diff[r] * rowSum
        }
        val qStat = (m.toDouble() * qQuad).coerceAtLeast(0.0)
        val pVal = chiSqSurvival(qStat, k)

        return AuditTestResult(
            id = "rank_mean_q",
            title = "b) Moyenne par rang (Q multivarié)",
            explanation = "Vérifie conjointement les moyennes des 5 positions triées (du plus petit au plus grand) par rapport au modèle hypergéométrique.",
            statisticLabel = "Q (dl = 5)",
            statisticValue = qStat,
            pValue = pVal,
            badge = badgeFromPValue(pVal)
        )
    }

    /**
     * Test c) Répétition d'un tirage à l'autre.
     */
    fun computeConsecutiveRepetitionTest(sortedDrawsAsc: List<LotoDraw>): Triple<AuditTestResult, Double, Pair<Double, Int>> {
        val pairCount = sortedDrawsAsc.size - 1
        if (pairCount <= 0) {
            val emptyRes = AuditTestResult(
                id = "consecutive_rep",
                title = "c) Répétition d'un tirage à l'autre",
                explanation = "Mesure si deux tirages consécutifs partagent plus ou moins de numéros que l'attente théorique (0,275).",
                statisticLabel = "z normal",
                statisticValue = 0.0,
                pValue = 1.0,
                badge = AuditBadge.NORMAL
            )
            return Triple(emptyRes, 0.0, Pair(0.0, 0))
        }

        var sumOverlap = 0
        var prevSet = sortedDrawsAsc[0].getNumbersList().distinct().toSet()
        for (idx in 1 until sortedDrawsAsc.size) {
            val currSet = sortedDrawsAsc[idx].getNumbersList().distinct().toSet()
            sumOverlap += prevSet.count { it in currSet }
            prevSet = currSet
        }

        val observedMean = sumOverlap.toDouble() / pairCount.toDouble()
        val expected = 25.0 / 91.0
        val variance = 5.0 * (5.0 / 91.0) * (86.0 / 91.0) * (86.0 / 90.0)
        val z = (observedMean - expected) / sqrt(variance / pairCount.toDouble())
        val pVal = normalTwoSidedPValue(z)

        val result = AuditTestResult(
            id = "consecutive_rep",
            title = "c) Répétition d'un tirage à l'autre",
            explanation = "Moyenne observée : ${"%.4f".format(observedMean)} numéro(s) en commun entre deux tirages successifs (attendu : 0,2747 sur $pairCount paires).",
            statisticLabel = "z (paires = $pairCount)",
            statisticValue = z,
            pValue = pVal,
            badge = badgeFromPValue(pVal)
        )
        return Triple(result, observedMean, Pair(z, pairCount))
    }

    /**
     * Audit complet incluant les 4 tests (a, b, c, d), le voyant global et la frise tous les 30 tirages.
     */
    fun runFullAudit(draws: List<LotoDraw>): RandomnessAuditReport {
        val sortedAsc = draws.sortedBy { it.dateString }
        val total = sortedAsc.size

        val testA = computeFrequencyChiSquare(sortedAsc)
        val testB = computeRankMeanMultivariateTest(sortedAsc)
        val (testC, obsMeanC, zAndPairsC) = computeConsecutiveRepetitionTest(sortedAsc)

        val mid = total / 2
        val firstHalf = if (mid > 0) sortedAsc.subList(0, mid) else emptyList()
        val secondHalf = if (total - mid > 0) sortedAsc.subList(mid, total) else emptyList()
        val firstRes = computeFrequencyChiSquare(firstHalf)
        val secondRes = computeFrequencyChiSquare(secondHalf)
        val minTempP = minOf(firstRes.pValue, secondRes.pValue)

        val testD = TemporalRegularityResult(
            title = "d) Régularité dans le temps (2 moitiés)",
            explanation = "Applique le test χ² séparément sur la 1re moitié (${firstHalf.size} tirages) et la 2e moitié (${secondHalf.size} tirages) de l'historique.",
            firstHalfCount = firstHalf.size,
            secondHalfCount = secondHalf.size,
            firstHalfChi2 = firstRes.statisticValue,
            firstHalfPValue = firstRes.pValue,
            secondHalfChi2 = secondRes.statisticValue,
            secondHalfPValue = secondRes.pValue,
            minPValue = minTempP,
            badge = badgeFromPValue(minTempP)
        )

        val minCoreP = minOf(testA.pValue, testB.pValue, testC.pValue)
        val globalLight = lightFromMinPValue(minCoreP)

        val historyPoints = mutableListOf<AuditHistoryPoint>()
        if (total >= 30) {
            var checkpoint = 30
            while (checkpoint <= total) {
                val slice = sortedAsc.subList(0, checkpoint)
                val pA = computeFrequencyChiSquare(slice).pValue
                val pB = computeRankMeanMultivariateTest(slice).pValue
                val (resC, _, _) = computeConsecutiveRepetitionTest(slice)
                val sliceMinP = minOf(pA, pB, resC.pValue)
                historyPoints.add(
                    AuditHistoryPoint(
                        drawCount = checkpoint,
                        dateString = slice.last().dateString,
                        light = lightFromMinPValue(sliceMinP),
                        minPValue = sliceMinP
                    )
                )
                checkpoint += 30
            }
        }

        return RandomnessAuditReport(
            totalDrawsAnalyzed = total,
            hasEnoughDraws = total >= 10,
            globalLight = globalLight,
            minCorePValue = minCoreP,
            frequencyChiSquare = testA,
            rankMeanMultivariate = testB,
            consecutiveRepetition = testC,
            consecutiveObservedMean = obsMeanC,
            consecutiveZScore = zAndPairsC.first,
            consecutivePairsCount = zAndPairsC.second,
            temporalRegularity = testD,
            permanentNote = PERMANENT_AUDIT_NOTE,
            timelineHistory = historyPoints
        )
    }

    fun lightFromMinPValue(minP: Double): AuditLight = when {
        minP >= 0.01 -> AuditLight.GREEN
        minP >= 0.001 -> AuditLight.ORANGE
        else -> AuditLight.RED
    }

    fun badgeFromPValue(pValue: Double): AuditBadge = when {
        pValue >= 0.01 -> AuditBadge.NORMAL
        pValue >= 0.001 -> AuditBadge.WATCH
        else -> AuditBadge.ABNORMAL
    }
}
