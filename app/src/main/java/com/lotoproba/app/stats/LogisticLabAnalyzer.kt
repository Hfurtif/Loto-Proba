package com.lotoproba.app.stats

import com.lotoproba.app.data.model.LotoDraw
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

data class LabeledFeatureSample(
    val dayIndex: Int,
    val dateString: String,
    val number: Int,
    val features: DoubleArray,
    val label: Int
)

data class LogisticModel(
    val weights: DoubleArray,
    val bias: Double,
    val featureMeans: DoubleArray,
    val featureStds: DoubleArray
) {
    fun predictProbability(rawFeatures: DoubleArray): Double {
        var z = bias
        for (f in weights.indices) {
            val std = featureStds[f].let { if (it > 1e-12) it else 1.0 }
            val scaled = (rawFeatures[f] - featureMeans[f]) / std
            z += weights[f] * scaled
        }
        return LogisticLabAnalyzer.sigmoid(z)
    }
}

data class LogisticLabResult(
    val totalDrawsAvailable: Int,
    val evaluatedDaysCount: Int,
    val trainDaysCount: Int,
    val testDaysCount: Int,
    val trainSamplesCount: Int,
    val testSamplesCount: Int,
    val testAuc: Double,
    val testAucMargin95: Double,
    val top5MeanMatches: Double,
    val top5Margin95: Double,
    val chanceExpectedTop5: Double,
    val modelLogLoss: Double,
    val naiveLogLoss: Double,
    val verdictTitle: String,
    val isFavorableAboveChance: Boolean,
    val repeatWarningText: String,
    val weightsLearned: List<Double>
)

object LogisticLabAnalyzer {

    const val START_DRAW_INDEX = 99 // 100e tirage (0-indexé : 99 tirages antérieurs)
    const val MIN_DRAWS_FOR_LAB = 115
    const val FEATURE_COUNT = 6
    const val DEFAULT_ITERATIONS = 300
    const val DEFAULT_LEARNING_RATE = 0.1
    const val DEFAULT_L2_LAMBDA = 0.01
    const val CHANCE_PROBABILITY = 5.0 / 91.0
    const val REPEAT_WARNING =
        "Relancez après de nouveaux tirages : un écart ne compte que s'il se répète au moins 3 fois de suite."

    fun sigmoid(z: Double): Double {
        return if (z >= 0.0) {
            val ez = exp(-z.coerceAtMost(35.0))
            1.0 / (1.0 + ez)
        } else {
            val ez = exp(z.coerceAtLeast(-35.0))
            ez / (1.0 + ez)
        }
    }

    /**
     * Calcule les 6 caractéristiques pour tous les numéros 0..90 à un jour t donné,
     * en n'utilisant EXCLUSIVEMENT que les tirages strictement antérieurs [priorDraws] :
     * [0] fréquence globale, [1] fréquence sur les 10 derniers tirages,
     * [2] sur les 30, [3] sur les 100, [4] retard actuel / t, [5] n / 90.
     */
    fun computeFeaturesForDayFromPriorDraws(priorDraws: List<LotoDraw>): Array<DoubleArray> {
        val sortedPrior = priorDraws.sortedBy { it.dateString }
        val t = sortedPrior.size.coerceAtLeast(1)
        val globalCounts = IntArray(91)
        val counts10 = IntArray(91)
        val counts30 = IntArray(91)
        val counts100 = IntArray(91)
        val lastSeenIndex = IntArray(91) { -1 }

        val w10Start = (sortedPrior.size - 10).coerceAtLeast(0)
        val w30Start = (sortedPrior.size - 30).coerceAtLeast(0)
        val w100Start = (sortedPrior.size - 100).coerceAtLeast(0)

        for (idx in sortedPrior.indices) {
            for (n in sortedPrior[idx].getNumbersList().distinct()) {
                if (n in 0..90) {
                    globalCounts[n]++
                    lastSeenIndex[n] = idx
                    if (idx >= w10Start) counts10[n]++
                    if (idx >= w30Start) counts30[n]++
                    if (idx >= w100Start) counts100[n]++
                }
            }
        }

        val d10 = minOf(10, t).toDouble()
        val d30 = minOf(30, t).toDouble()
        val d100 = minOf(100, t).toDouble()
        val dt = t.toDouble()

        return Array(91) { n ->
            val currentGap = if (lastSeenIndex[n] == -1) t else (t - 1) - lastSeenIndex[n]
            doubleArrayOf(
                globalCounts[n].toDouble() / dt,
                counts10[n].toDouble() / d10,
                counts30[n].toDouble() / d30,
                counts100[n].toDouble() / d100,
                currentGap.toDouble() / dt,
                n.toDouble() / 90.0
            )
        }
    }

    /**
     * Génère les lignes d'apprentissage/test (jour t, numéro n) de façon incrémentale
     * à partir du 100e tirage (strictement identique à computeFeaturesForDayFromPriorDraws).
     */
    fun buildDataset(draws: List<LotoDraw>): List<LabeledFeatureSample> {
        val sortedAsc = draws.sortedBy { it.dateString }
        if (sortedAsc.size <= START_DRAW_INDEX) return emptyList()

        val globalCounts = IntArray(91)
        val lastSeenIndex = IntArray(91) { -1 }
        val drawNumberSets = sortedAsc.map { it.getNumbersList().filter { n -> n in 0..90 }.distinct() }

        for (idx in 0 until START_DRAW_INDEX) {
            for (n in drawNumberSets[idx]) {
                globalCounts[n]++
                lastSeenIndex[n] = idx
            }
        }

        val samples = ArrayList<LabeledFeatureSample>((sortedAsc.size - START_DRAW_INDEX) * 91)

        // Pour des fenêtres exactes de 10, 30, 100 tirages
        val counts10 = IntArray(91)
        val counts30 = IntArray(91)
        val counts100 = IntArray(91)
        for (idx in (START_DRAW_INDEX - 10).coerceAtLeast(0) until START_DRAW_INDEX) {
            for (n in drawNumberSets[idx]) counts10[n]++
        }
        for (idx in (START_DRAW_INDEX - 30).coerceAtLeast(0) until START_DRAW_INDEX) {
            for (n in drawNumberSets[idx]) counts30[n]++
        }
        for (idx in (START_DRAW_INDEX - 100).coerceAtLeast(0) until START_DRAW_INDEX) {
            for (n in drawNumberSets[idx]) counts100[n]++
        }

        for (dayIdx in START_DRAW_INDEX until sortedAsc.size) {
            val t = dayIdx
            val dt = t.toDouble()
            val d10 = minOf(10, t).toDouble()
            val d30 = minOf(30, t).toDouble()
            val d100 = minOf(100, t).toDouble()
            val targetDate = sortedAsc[dayIdx].dateString
            val targetSet = drawNumberSets[dayIdx].toSet()

            for (n in 0..90) {
                val gap = if (lastSeenIndex[n] == -1) t else (t - 1) - lastSeenIndex[n]
                val features = doubleArrayOf(
                    globalCounts[n].toDouble() / dt,
                    counts10[n].toDouble() / d10,
                    counts30[n].toDouble() / d30,
                    counts100[n].toDouble() / d100,
                    gap.toDouble() / dt,
                    n.toDouble() / 90.0
                )
                samples.add(
                    LabeledFeatureSample(
                        dayIndex = dayIdx,
                        dateString = targetDate,
                        number = n,
                        features = features,
                        label = if (n in targetSet) 1 else 0
                    )
                )
            }

            // Met à jour les compteurs avec les numéros du jourIdx après avoir extrait le jourIdx
            for (n in drawNumberSets[dayIdx]) {
                globalCounts[n]++
                lastSeenIndex[n] = dayIdx
                counts10[n]++
                counts30[n]++
                counts100[n]++
            }
            if (dayIdx - 10 >= 0) {
                for (n in drawNumberSets[dayIdx - 10]) counts10[n]--
            }
            if (dayIdx - 30 >= 0) {
                for (n in drawNumberSets[dayIdx - 30]) counts30[n]--
            }
            if (dayIdx - 100 >= 0) {
                for (n in drawNumberSets[dayIdx - 100]) counts100[n]--
            }
        }

        return samples
    }

    /**
     * Entraîne une régression logistique avec standardisation (calculée uniquement sur train)
     * et descente de gradient régularisée L2.
     */
    fun trainLogisticRegression(
        trainFeatures: Array<DoubleArray>,
        trainLabels: IntArray,
        iterations: Int = DEFAULT_ITERATIONS,
        learningRate: Double = DEFAULT_LEARNING_RATE,
        l2Lambda: Double = DEFAULT_L2_LAMBDA,
        onProgress: (Float) -> Unit = {},
        shouldContinue: () -> Boolean = { true }
    ): LogisticModel {
        val m = trainFeatures.size
        require(m > 0 && m == trainLabels.size) { "Jeu d'apprentissage invalide." }
        val numFeatures = trainFeatures[0].size

        val means = DoubleArray(numFeatures)
        val stds = DoubleArray(numFeatures)

        for (i in 0 until m) {
            val row = trainFeatures[i]
            for (f in 0 until numFeatures) {
                means[f] += row[f]
            }
        }
        for (f in 0 until numFeatures) {
            means[f] /= m.toDouble()
        }

        for (i in 0 until m) {
            val row = trainFeatures[i]
            for (f in 0 until numFeatures) {
                val diff = row[f] - means[f]
                stds[f] += diff * diff
            }
        }
        for (f in 0 until numFeatures) {
            val variance = stds[f] / m.toDouble()
            val s = sqrt(variance)
            stds[f] = if (s > 1e-12) s else 1.0
        }

        val scaledX = Array(m) { i ->
            DoubleArray(numFeatures) { f ->
                (trainFeatures[i][f] - means[f]) / stds[f]
            }
        }

        val weights = DoubleArray(numFeatures)
        var bias = 0.0
        val gradW = DoubleArray(numFeatures)
        val invM = 1.0 / m.toDouble()

        for (iter in 0 until iterations) {
            if (!shouldContinue()) break

            gradW.fill(0.0)
            var gradB = 0.0

            for (i in 0 until m) {
                val xRow = scaledX[i]
                var z = bias
                for (f in 0 until numFeatures) {
                    z += weights[f] * xRow[f]
                }
                val pred = sigmoid(z)
                val err = pred - trainLabels[i].toDouble()
                gradB += err
                for (f in 0 until numFeatures) {
                    gradW[f] += err * xRow[f]
                }
            }

            bias -= learningRate * (gradB * invM)
            for (f in 0 until numFeatures) {
                val reg = l2Lambda * weights[f]
                weights[f] -= learningRate * ((gradW[f] * invM) + reg)
            }

            if (iter % 5 == 0 || iter == iterations - 1) {
                onProgress((iter + 1).toFloat() / iterations.toFloat())
            }
        }

        return LogisticModel(
            weights = weights,
            bias = bias,
            featureMeans = means,
            featureStds = stds
        )
    }

    /**
     * Calcule l'AUC (ROC) exact par statistique de rangs (avec gestion des ex-aequo)
     * et sa marge d'erreur approximative à 95 % (Hanley-McNeil).
     */
    fun computeAucAndMargin95(scores: DoubleArray, labels: IntArray): Pair<Double, Double> {
        val nTotal = scores.size
        if (nTotal == 0) return Pair(0.5, 0.0)
        val posCount = labels.count { it == 1 }
        val negCount = nTotal - posCount
        if (posCount == 0 || negCount == 0) return Pair(0.5, 0.0)

        val indices = Array(nTotal) { it }
        indices.sortWith(compareBy { scores[it] })

        var rankSumPos = 0.0
        var idx = 0
        while (idx < nTotal) {
            var end = idx + 1
            val sVal = scores[indices[idx]]
            while (end < nTotal && scores[indices[end]] == sVal) {
                end++
            }
            // Rangs moyens (1-indexés) pour le bloc [idx, end)
            val avgRank = (idx + 1 + end) / 2.0
            for (k in idx until end) {
                if (labels[indices[k]] == 1) {
                    rankSumPos += avgRank
                }
            }
            idx = end
        }

        val p = posCount.toDouble()
        val n = negCount.toDouble()
        val auc = ((rankSumPos - (p * (p + 1.0) / 2.0)) / (p * n)).coerceIn(0.0, 1.0)

        // Erreur standard de Hanley-McNeil
        val q1 = auc / (2.0 - auc)
        val q2 = (2.0 * auc * auc) / (1.0 + auc)
        val num = auc * (1.0 - auc) +
            (p - 1.0) * (q1 - auc * auc) +
            (n - 1.0) * (q2 - auc * auc)
        val se = sqrt((num / (p * n)).coerceAtLeast(0.0))
        return Pair(auc, 1.96 * se)
    }

    fun computeLogLoss(probs: DoubleArray, labels: IntArray): Double {
        if (probs.isEmpty()) return 0.0
        var sum = 0.0
        val eps = 1e-12
        for (i in probs.indices) {
            val p = probs[i].coerceIn(eps, 1.0 - eps)
            val y = labels[i]
            sum += if (y == 1) -ln(p) else -ln(1.0 - p)
        }
        return sum / probs.size.toDouble()
    }

    /**
     * Exécute l'expérience complète :
     * - démarre au 100e tirage
     * - découpe chronologique 70 % apprentissage / 30 % test (jamais vus)
     * - calcule AUC (+ marge 95 %), moyenne top-5 par jour (+ IC 95 %), log-loss vs modèle naïf (5/91).
     */
    fun runExperiment(
        draws: List<LotoDraw>,
        iterations: Int = DEFAULT_ITERATIONS,
        learningRate: Double = DEFAULT_LEARNING_RATE,
        l2Lambda: Double = DEFAULT_L2_LAMBDA,
        onProgress: (Float) -> Unit = {},
        shouldContinue: () -> Boolean = { true }
    ): LogisticLabResult? {
        val sortedAsc = draws.sortedBy { it.dateString }
        if (sortedAsc.size < MIN_DRAWS_FOR_LAB) return null

        onProgress(0.05f)
        val allSamples = buildDataset(sortedAsc)
        if (allSamples.isEmpty()) return null
        if (!shouldContinue()) return null

        val distinctDays = allSamples.map { it.dayIndex }.distinct()
        if (distinctDays.size < 10) return null

        val trainDaysCount = ((distinctDays.size * 0.70).toInt()).coerceIn(5, distinctDays.size - 3)
        val splitDayThreshold = distinctDays[trainDaysCount - 1]

        val trainSamples = allSamples.filter { it.dayIndex <= splitDayThreshold }
        val testSamples = allSamples.filter { it.dayIndex > splitDayThreshold }
        if (trainSamples.isEmpty() || testSamples.isEmpty()) return null

        val trainX = Array(trainSamples.size) { trainSamples[it].features }
        val trainY = IntArray(trainSamples.size) { trainSamples[it].label }

        val model = trainLogisticRegression(
            trainFeatures = trainX,
            trainLabels = trainY,
            iterations = iterations,
            learningRate = learningRate,
            l2Lambda = l2Lambda,
            onProgress = { trainPct ->
                onProgress(0.10f + trainPct * 0.80f)
            },
            shouldContinue = shouldContinue
        )
        if (!shouldContinue()) return null

        val testProbs = DoubleArray(testSamples.size) { idx ->
            model.predictProbability(testSamples[idx].features)
        }
        val testLabels = IntArray(testSamples.size) { testSamples[it].label }

        val (auc, aucMargin) = computeAucAndMargin95(testProbs, testLabels)
        val modelLogLoss = computeLogLoss(testProbs, testLabels)
        val naiveProbs = DoubleArray(testSamples.size) { CHANCE_PROBABILITY }
        val naiveLogLoss = computeLogLoss(naiveProbs, testLabels)

        val testByDay = testSamples.withIndex().groupBy { it.value.dayIndex }
        val dailyTop5Matches = testByDay.values.map { dayItems ->
            val top5 = dayItems
                .sortedByDescending { indexed -> testProbs[indexed.index] }
                .take(5)
            top5.count { it.value.label == 1 }
        }
        val testDaysCount = dailyTop5Matches.size
        val top5Mean = if (testDaysCount > 0) dailyTop5Matches.average() else 0.0
        val top5Margin = if (testDaysCount > 0) {
            1.96 * HistoricalPerformanceAnalyzer.DAILY_STD_DEV_TOP5 / sqrt(testDaysCount.toDouble())
        } else {
            0.0
        }

        val upperChance = HistoricalPerformanceAnalyzer.CHANCE_EXPECTED_TOP5 + top5Margin
        val isFavorable = top5Mean > upperChance
        val verdictTitle = if (isFavorable) {
            "Écart favorable à confirmer"
        } else {
            "Pas mieux que le hasard"
        }

        onProgress(1.0f)

        return LogisticLabResult(
            totalDrawsAvailable = sortedAsc.size,
            evaluatedDaysCount = distinctDays.size,
            trainDaysCount = trainDaysCount,
            testDaysCount = testDaysCount,
            trainSamplesCount = trainSamples.size,
            testSamplesCount = testSamples.size,
            testAuc = auc,
            testAucMargin95 = aucMargin,
            top5MeanMatches = top5Mean,
            top5Margin95 = top5Margin,
            chanceExpectedTop5 = HistoricalPerformanceAnalyzer.CHANCE_EXPECTED_TOP5,
            modelLogLoss = modelLogLoss,
            naiveLogLoss = naiveLogLoss,
            verdictTitle = verdictTitle,
            isFavorableAboveChance = isFavorable,
            repeatWarningText = REPEAT_WARNING,
            weightsLearned = model.weights.toList()
        )
    }
}
