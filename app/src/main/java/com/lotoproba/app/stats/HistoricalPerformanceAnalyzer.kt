package com.lotoproba.app.stats

import com.lotoproba.app.data.model.LotoDraw
import kotlin.math.sqrt

data class DailyPerformancePoint(
    val drawIndex: Int,
    val dateString: String,
    val comboNumbers: List<Int>,
    val actualNumbers: List<Int>,
    val matchesCount: Int,
    val cumulativeMean: Double,
    val bandLower95: Double,
    val bandUpper95: Double,
    val nap1Number: Int,
    val nap1Matched: Boolean
)

data class MonthlyPerformanceBar(
    val monthKey: String, // "YYYY-MM"
    val drawCount: Int,
    val averageMatches: Double
)

data class HalfComparisonSummary(
    val firstHalfCount: Int,
    val firstHalfMean: Double,
    val secondHalfCount: Int,
    val secondHalfMean: Double
)

data class HistoricalPerformanceReport(
    val totalDrawsAvailable: Int,
    val evaluatedCount: Int,
    val hasEnoughDraws: Boolean,
    val weightsSummary: String,
    val globalMeanMatches: Double,
    val margin95: Double,
    val chanceExpectedMean: Double,
    val verdictText: String,
    val isWithinChanceInterval: Boolean,
    val halfComparison: HalfComparisonSummary,
    val nap1MeanMatches: Double,
    val nap1Margin95: Double,
    val nap1ChanceExpected: Double,
    val nap1HalfComparison: HalfComparisonSummary,
    val monthlyBars: List<MonthlyPerformanceBar>,
    val dailyPoints: List<DailyPerformancePoint>
)

object HistoricalPerformanceAnalyzer {

    const val MIN_DRAWS_REQUIRED = 60
    const val CHANCE_EXPECTED_TOP5 = 25.0 / 91.0 // 0.2747
    const val DAILY_STD_DEV_TOP5 = 0.4977951385861457 // sqrt(0.2478)
    const val CHANCE_EXPECTED_NAP1 = 5.0 / 91.0 // 0.0549

    /**
     * Calcule la combinaison n°1 (et NAP 1) pour un jour t en n'utilisant EXCLUSIVEMENT
     * que les tirages strictement antérieurs fournis dans [priorDraws].
     */
    fun computeCombo1ForPriorDraws(
        priorDraws: List<LotoDraw>,
        weightRecent: Float,
        weightGlobal: Float,
        weightGap: Float
    ): List<Int> {
        val stats = LotoStatsCalculator.calculateNumberStats(priorDraws)
        return LotoStatsCalculator.generate5ProposedCombinations(
            stats = stats,
            weightRecent = weightRecent,
            weightGlobal = weightGlobal,
            weightGap = weightGap
        ).first().numbers
    }

    /**
     * Sélectionne le repère NAP 1 uniquement à partir des statistiques des tirages antérieurs.
     */
    fun selectBestNap1Number(stats: List<NumberStat>): Int {
        if (stats.isEmpty()) return 12
        val best = stats.maxByOrNull { item ->
            val recentBonus = item.recentCount * 12.0
            val gapBonus = when (item.currentGap) {
                in 6..16 -> 25.0
                in 17..28 -> 18.0
                in 0..2 -> 8.0
                else -> 12.0
            }
            val globalRate = item.frequencyPercent * 1.5
            recentBonus + gapBonus + globalRate
        }
        return best?.number ?: 12
    }

    /**
     * Évalue la performance de la méthode de l'application à partir du 60e tirage.
     * Pour chaque tirage t, seuls les tirages strictement antérieurs (date < t) sont utilisés.
     */
    fun analyze(
        draws: List<LotoDraw>,
        weightRecent: Float = 40f,
        weightGlobal: Float = 30f,
        weightGap: Float = 30f,
        shouldContinue: () -> Boolean = { true }
    ): HistoricalPerformanceReport {
        val sortedAsc = draws.sortedBy { it.dateString }
        val totalDraws = sortedAsc.size
        val weightsLabel = "Réc:${weightRecent.toInt()}% | Glob:${weightGlobal.toInt()}% | Ret:${weightGap.toInt()}%"

        if (totalDraws < MIN_DRAWS_REQUIRED) {
            return HistoricalPerformanceReport(
                totalDrawsAvailable = totalDraws,
                evaluatedCount = 0,
                hasEnoughDraws = false,
                weightsSummary = weightsLabel,
                globalMeanMatches = 0.0,
                margin95 = 0.0,
                chanceExpectedMean = CHANCE_EXPECTED_TOP5,
                verdictText = "Au moins $MIN_DRAWS_REQUIRED tirages enregistrés sont requis (actuellement : $totalDraws).",
                isWithinChanceInterval = true,
                halfComparison = HalfComparisonSummary(0, 0.0, 0, 0.0),
                nap1MeanMatches = 0.0,
                nap1Margin95 = 0.0,
                nap1ChanceExpected = CHANCE_EXPECTED_NAP1,
                nap1HalfComparison = HalfComparisonSummary(0, 0.0, 0, 0.0),
                monthlyBars = emptyList(),
                dailyPoints = emptyList()
            )
        }

        val dailyPoints = mutableListOf<DailyPerformancePoint>()
        var cumulativeSum = 0
        var nap1Sum = 0

        // À partir du 60e tirage (index 59, soit 59+ tirages strictement antérieurs)
        for (idx in (MIN_DRAWS_REQUIRED - 1) until totalDraws) {
            if (!shouldContinue()) break
            val targetDraw = sortedAsc[idx]
            val priorDraws = sortedAsc.subList(0, idx).filter { it.dateString < targetDraw.dateString }
            if (priorDraws.isEmpty()) continue

            val stats = LotoStatsCalculator.calculateNumberStats(priorDraws)
            val combo1 = LotoStatsCalculator.generate5ProposedCombinations(
                stats = stats,
                weightRecent = weightRecent,
                weightGlobal = weightGlobal,
                weightGap = weightGap
            ).first().numbers
            val nap1 = selectBestNap1Number(stats)

            val actualList = targetDraw.getNumbersList()
            val actualSet = actualList.toSet()
            val matches = combo1.count { it in actualSet }
            val nap1Hit = nap1 in actualSet

            cumulativeSum += matches
            if (nap1Hit) nap1Sum++

            val countSoFar = dailyPoints.size + 1
            val cumMean = cumulativeSum.toDouble() / countSoFar.toDouble()
            val bandMargin = 1.96 * DAILY_STD_DEV_TOP5 / sqrt(countSoFar.toDouble())

            dailyPoints.add(
                DailyPerformancePoint(
                    drawIndex = idx + 1,
                    dateString = targetDraw.dateString,
                    comboNumbers = combo1,
                    actualNumbers = actualList,
                    matchesCount = matches,
                    cumulativeMean = cumMean,
                    bandLower95 = (CHANCE_EXPECTED_TOP5 - bandMargin).coerceAtLeast(0.0),
                    bandUpper95 = CHANCE_EXPECTED_TOP5 + bandMargin,
                    nap1Number = nap1,
                    nap1Matched = nap1Hit
                )
            )
        }

        val n = dailyPoints.size
        if (n == 0) {
            return HistoricalPerformanceReport(
                totalDrawsAvailable = totalDraws,
                evaluatedCount = 0,
                hasEnoughDraws = false,
                weightsSummary = weightsLabel,
                globalMeanMatches = 0.0,
                margin95 = 0.0,
                chanceExpectedMean = CHANCE_EXPECTED_TOP5,
                verdictText = "Impossible d'évaluer la période (dates insuffisantes).",
                isWithinChanceInterval = true,
                halfComparison = HalfComparisonSummary(0, 0.0, 0, 0.0),
                nap1MeanMatches = 0.0,
                nap1Margin95 = 0.0,
                nap1ChanceExpected = CHANCE_EXPECTED_NAP1,
                nap1HalfComparison = HalfComparisonSummary(0, 0.0, 0, 0.0),
                monthlyBars = emptyList(),
                dailyPoints = emptyList()
            )
        }

        val globalMean = cumulativeSum.toDouble() / n.toDouble()
        val margin95 = 1.96 * sqrt(0.2478) / sqrt(n.toDouble())
        val withinChance = globalMean in (CHANCE_EXPECTED_TOP5 - margin95)..(CHANCE_EXPECTED_TOP5 + margin95)
        val verdictText = if (withinChance) {
            "Dans la marge du hasard"
        } else {
            "Écart au hasard observé : à confirmer sur de nouveaux tirages"
        }

        val mid = n / 2
        val firstHalf = dailyPoints.subList(0, mid)
        val secondHalf = dailyPoints.subList(mid, n)
        val halfComp = HalfComparisonSummary(
            firstHalfCount = firstHalf.size,
            firstHalfMean = if (firstHalf.isNotEmpty()) firstHalf.map { it.matchesCount }.average() else 0.0,
            secondHalfCount = secondHalf.size,
            secondHalfMean = if (secondHalf.isNotEmpty()) secondHalf.map { it.matchesCount }.average() else 0.0
        )

        val nap1Mean = nap1Sum.toDouble() / n.toDouble()
        val nap1DailyStd = sqrt(CHANCE_EXPECTED_NAP1 * (1.0 - CHANCE_EXPECTED_NAP1))
        val nap1Margin95 = 1.96 * nap1DailyStd / sqrt(n.toDouble())
        val nap1HalfComp = HalfComparisonSummary(
            firstHalfCount = firstHalf.size,
            firstHalfMean = if (firstHalf.isNotEmpty()) firstHalf.count { it.nap1Matched }.toDouble() / firstHalf.size else 0.0,
            secondHalfCount = secondHalf.size,
            secondHalfMean = if (secondHalf.isNotEmpty()) secondHalf.count { it.nap1Matched }.toDouble() / secondHalf.size else 0.0
        )

        val monthlyBars = dailyPoints
            .groupBy { pt ->
                if (pt.dateString.length >= 7) pt.dateString.substring(0, 7) else pt.dateString
            }
            .entries
            .sortedBy { it.key }
            .map { (month, points) ->
                MonthlyPerformanceBar(
                    monthKey = month,
                    drawCount = points.size,
                    averageMatches = points.map { it.matchesCount }.average()
                )
            }

        return HistoricalPerformanceReport(
            totalDrawsAvailable = totalDraws,
            evaluatedCount = n,
            hasEnoughDraws = true,
            weightsSummary = weightsLabel,
            globalMeanMatches = globalMean,
            margin95 = margin95,
            chanceExpectedMean = CHANCE_EXPECTED_TOP5,
            verdictText = verdictText,
            isWithinChanceInterval = withinChance,
            halfComparison = halfComp,
            nap1MeanMatches = nap1Mean,
            nap1Margin95 = nap1Margin95,
            nap1ChanceExpected = CHANCE_EXPECTED_NAP1,
            nap1HalfComparison = nap1HalfComp,
            monthlyBars = monthlyBars,
            dailyPoints = dailyPoints
        )
    }
}
