package com.farrelad.dekko.ml

import org.junit.Assert.assertEquals
import org.junit.Test

class BenchmarkStatisticsTest {
    @Test
    fun `median averages middle values and p95 uses nearest rank`() {
        val (median, p95) = benchmarkPercentiles((20 downTo 1).map(Int::toDouble))
        assertEquals(10.5, median, 0.0)
        assertEquals(19.0, p95, 0.0)
    }

    @Test
    fun `single run has identical percentiles`() {
        val (median, p95) = benchmarkPercentiles(listOf(4.0))
        assertEquals(4.0, median, 0.0)
        assertEquals(4.0, p95, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty samples are rejected`() {
        benchmarkPercentiles(emptyList())
    }
}
