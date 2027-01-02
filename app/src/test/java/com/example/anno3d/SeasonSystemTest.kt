package com.example.anno3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonSystemTest {

    @Test
    fun defaultStateIsExactPureSummer() {
        val sim = SeasonSimulation()
        assertEquals(SeasonType.SUMMER, sim.targetSeason)
        assertFalse(sim.autoCycle)
        assertTrue(sim.state.isPureSummer)
        assertEquals(0f, sim.state.spring, 1e-6f)
        assertEquals(1f, sim.state.summer, 1e-6f)
        assertEquals(0f, sim.state.autumn, 1e-6f)
        assertEquals(0f, sim.state.winter, 1e-6f)
    }

    @Test
    fun smoothCrossfadesKeepWeightsNormalizedAndConvergeToEachSeason() {
        val sim = SeasonSimulation()
        val sequence = listOf(
            SeasonType.SPRING,
            SeasonType.AUTUMN,
            SeasonType.WINTER,
            SeasonType.SUMMER
        )

        for (target in sequence) {
            sim.setSeason(target)
            // Mid-transition check (~0.6s)
            repeat(20) {
                sim.step(0.03f)
                val s = sim.state
                val sum = s.spring + s.summer + s.autumn + s.winter
                assertEquals("Weights must remain normalized during crossfade", 1f, sum, 1e-4f)
                assertTrue(s.spring in 0f..1f)
                assertTrue(s.summer in 0f..1f)
                assertTrue(s.autumn in 0f..1f)
                assertTrue(s.winter in 0f..1f)
            }
            // Full convergence (~6s total)
            repeat(180) { sim.step(0.03f) }
            val s = sim.state
            assertEquals(if (target == SeasonType.SPRING) 1f else 0f, s.spring, 1e-3f)
            assertEquals(if (target == SeasonType.SUMMER) 1f else 0f, s.summer, 1e-3f)
            assertEquals(if (target == SeasonType.AUTUMN) 1f else 0f, s.autumn, 1e-3f)
            assertEquals(if (target == SeasonType.WINTER) 1f else 0f, s.winter, 1e-3f)
        }

        // After returning to Summer, shader fast-path flag is restored
        assertTrue(sim.state.isPureSummer)
    }

    @Test
    fun autoCycleAdvancesThroughAllFourSeasonsAndManualPickDisablesAuto() {
        val sim = SeasonSimulation()
        sim.setAutoSeason(true)
        assertTrue(sim.autoCycle)

        val visited = mutableListOf(sim.targetSeason)
        val stepsPerPhase = (SeasonSimulation.AUTO_PHASE_DURATION_SEC / 0.05f).toInt() + 2
        repeat(4) {
            repeat(stepsPerPhase) { sim.step(0.05f) }
            visited.add(sim.targetSeason)
        }

        assertEquals(
            listOf(
                SeasonType.SUMMER,
                SeasonType.AUTUMN,
                SeasonType.WINTER,
                SeasonType.SPRING,
                SeasonType.SUMMER
            ),
            visited
        )

        sim.setSeason(SeasonType.SPRING)
        assertFalse(sim.autoCycle)
        assertEquals(SeasonType.SPRING, sim.targetSeason)
    }
}
