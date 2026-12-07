package com.lotoproba.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.lotoproba.app.data.model.LotoDraw
import com.lotoproba.app.data.network.SampleDataGenerator
import com.lotoproba.app.stats.AuditLight
import com.lotoproba.app.stats.HistoricalPerformanceAnalyzer
import com.lotoproba.app.stats.LogisticLabAnalyzer
import com.lotoproba.app.stats.RandomnessAudit
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AnalysisScreensUnitTest {

    @Test
    fun `chiSqSurvival matches reference critical values for df 90 and df 5`() {
        val p90 = RandomnessAudit.chiSqSurvival(113.145, 90)
        assertEquals(0.0500, p90, 0.0005)

        val p5 = RandomnessAudit.chiSqSurvival(11.0705, 5)
        assertEquals(0.0500, p5, 0.0005)
    }

    @Test
    fun `audit on niger_2years csv reproduces expected chi2 Q and repetition metrics`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val allDraws = SampleDataGenerator.loadTwoYearsHistory(context, "niger_loto")
            .filter { it.dateString <= "2026-11-08" }
            .sortedBy { it.dateString }

        assertEquals(722, allDraws.size)

        val report = RandomnessAudit.runFullAudit(allDraws)

        assertEquals(111.673, report.frequencyChiSquare.statisticValue, 0.01)
        assertEquals(0.0606, report.frequencyChiSquare.pValue, 0.005)

        assertEquals(1.783, report.rankMeanMultivariate.statisticValue, 0.01)
        assertEquals(0.878, report.rankMeanMultivariate.pValue, 0.005)

        assertEquals(0.2607, report.consecutiveObservedMean, 0.01)
        assertEquals(-0.753, report.consecutiveZScore, 0.01)
        assertEquals(0.451, report.consecutiveRepetition.pValue, 0.005)
    }

    @Test
    fun `audit flags 700 identical draws 1 2 3 4 5 as strongly abnormal and RED`() {
        val start = LocalDate.of(2025, 1, 1)
        val riggedDraws = (0 until 700).map { offset ->
            LotoDraw(
                sourceId = "rigged",
                dateString = start.plusDays(offset.toLong()).toString(),
                n1 = 1,
                n2 = 2,
                n3 = 3,
                n4 = 4,
                n5 = 5
            )
        }

        val report = RandomnessAudit.runFullAudit(riggedDraws)
        assertTrue(report.frequencyChiSquare.pValue < 1e-6)
        assertTrue(report.rankMeanMultivariate.pValue < 1e-6)
        assertEquals(AuditLight.RED, report.globalLight)
    }

    @Test
    fun `audit gives GREEN light on 5000 simulated uniform draws with fixed seed`() {
        val rng = Random(42L)
        val start = LocalDate.of(2012, 1, 1)
        val randomDraws = (0 until 5000).map { offset ->
            val picked = mutableSetOf<Int>()
            while (picked.size < 5) {
                picked.add(rng.nextInt(91))
            }
            val s = picked.sorted()
            LotoDraw(
                sourceId = "sim_rng",
                dateString = start.plusDays(offset.toLong()).toString(),
                n1 = s[0],
                n2 = s[1],
                n3 = s[2],
                n4 = s[3],
                n5 = s[4]
            )
        }

        val report = RandomnessAudit.runFullAudit(randomDraws)
        assertEquals(AuditLight.GREEN, report.globalLight)
    }

    @Test
    fun `no future data leakage when modifying draws after day t for Screen 2 and Screen 3`() {
        val rng = Random(99L)
        val start = LocalDate.of(2025, 6, 1)
        val baseDraws = (0 until 140).map { offset ->
            val picked = mutableSetOf<Int>()
            while (picked.size < 5) {
                picked.add(rng.nextInt(91))
            }
            val s = picked.sorted()
            LotoDraw(
                sourceId = "leak_test",
                dateString = start.plusDays(offset.toLong()).toString(),
                n1 = s[0],
                n2 = s[1],
                n3 = s[2],
                n4 = s[3],
                n5 = s[4]
            )
        }

        val targetIdx = 115
        val targetDate = baseDraws[targetIdx].dateString

        // Modifier tous les tirages strictement postérieurs à t
        val alteredFutureDraws = baseDraws.mapIndexed { idx, draw ->
            if (idx > targetIdx) {
                draw.copy(n1 = 86, n2 = 87, n3 = 88, n4 = 89, n5 = 90)
            } else {
                draw
            }
        }

        // Écran 2 : Combinaison n°1 et NAP 1 au jour t
        val perfBase = HistoricalPerformanceAnalyzer.analyze(baseDraws)
        val perfAltered = HistoricalPerformanceAnalyzer.analyze(alteredFutureDraws)

        val pointBase = perfBase.dailyPoints.first { it.dateString == targetDate }
        val pointAltered = perfAltered.dailyPoints.first { it.dateString == targetDate }

        assertEquals(pointBase.comboNumbers, pointAltered.comboNumbers)
        assertEquals(pointBase.nap1Number, pointAltered.nap1Number)

        // Écran 3 : Caractéristiques extraites pour (jour t, numéro 0..90)
        val datasetBase = LogisticLabAnalyzer.buildDataset(baseDraws).filter { it.dayIndex == targetIdx }
        val datasetAltered = LogisticLabAnalyzer.buildDataset(alteredFutureDraws).filter { it.dayIndex == targetIdx }

        assertEquals(91, datasetBase.size)
        assertEquals(91, datasetAltered.size)
        for (i in datasetBase.indices) {
            assertArrayEquals(datasetBase[i].features, datasetAltered[i].features, 1e-12)
        }
    }

    @Test
    fun `logistic regression achieves high AUC on synthetic monotone signal and near 0_5 on random labels`() {
        val rng = Random(2026L)

        // 1) Jeu synthétique où l'étiquette dépend nettement des caractéristiques
        val signalCount = 600
        val signalX = Array(signalCount) {
            DoubleArray(LogisticLabAnalyzer.FEATURE_COUNT) { rng.nextDouble() }
        }
        val signalY = IntArray(signalCount) { i ->
            val score = 2.5 * signalX[i][0] - 2.0 * signalX[i][4] + 1.2 * signalX[i][1]
            if (score > 0.85) 1 else 0
        }
        val splitSignal = (signalCount * 0.7).toInt()
        val signalModel = LogisticLabAnalyzer.trainLogisticRegression(
            trainFeatures = signalX.sliceArray(0 until splitSignal),
            trainLabels = signalY.sliceArray(0 until splitSignal)
        )
        val signalTestProbs = DoubleArray(signalCount - splitSignal) { offset ->
            signalModel.predictProbability(signalX[splitSignal + offset])
        }
        val signalTestLabels = signalY.sliceArray(splitSignal until signalCount)
        val (signalAuc, _) = LogisticLabAnalyzer.computeAucAndMargin95(signalTestProbs, signalTestLabels)
        assertTrue("Expected AUC > 0.75 on synthetic dependent dataset, got $signalAuc", signalAuc > 0.75)

        // 2) Jeu synthétique avec étiquettes aléatoires indépendantes
        val noiseCount = 2400
        val noiseX = Array(noiseCount) {
            DoubleArray(LogisticLabAnalyzer.FEATURE_COUNT) { rng.nextDouble() }
        }
        val noiseY = IntArray(noiseCount) {
            if (rng.nextDouble() < 0.25) 1 else 0
        }
        val splitNoise = (noiseCount * 0.7).toInt()
        val noiseModel = LogisticLabAnalyzer.trainLogisticRegression(
            trainFeatures = noiseX.sliceArray(0 until splitNoise),
            trainLabels = noiseY.sliceArray(0 until splitNoise)
        )
        val noiseTestProbs = DoubleArray(noiseCount - splitNoise) { offset ->
            noiseModel.predictProbability(noiseX[splitNoise + offset])
        }
        val noiseTestLabels = noiseY.sliceArray(splitNoise until noiseCount)
        val (noiseAuc, _) = LogisticLabAnalyzer.computeAucAndMargin95(noiseTestProbs, noiseTestLabels)
        assertTrue("Expected AUC in 0.45..0.55 on random labels, got $noiseAuc", noiseAuc in 0.45..0.55)
    }
}
