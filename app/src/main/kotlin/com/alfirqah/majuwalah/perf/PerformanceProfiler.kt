package com.alfirqah.majuwalah.perf

import com.alfirqah.majuwalah.save.GraphicsQuality
import kotlin.math.roundToInt

data class PerformanceSnapshot(
    val fps: Int,
    val avgFrameTimeMs: Float,
    val peakFrameTimeMs: Float,
    val usedHeapMb: Int,
    val maxHeapMb: Int,
    val activeUnits: Int,
    val activeBuildings: Int,
    val activeProjectiles: Int,
    val activeExplosions: Int
)

/**
 * Lightweight frame-rate and memory profiler that tracks rolling frame timings,
 * JVM heap utilization, and entity counts per GraphicsQuality budget.
 */
class PerformanceProfiler(private val sampleWindowSize: Int = 60) {

    private val frameTimesMs = FloatArray(sampleWindowSize)
    private var writeIndex = 0
    private var sampleCount = 0
    private var peakFrameTimeMs = 0f

    fun recordFrame(deltaSeconds: Float) {
        val ms = (deltaSeconds * 1000f).coerceIn(0.1f, 250f)
        frameTimesMs[writeIndex] = ms
        writeIndex = (writeIndex + 1) % sampleWindowSize
        if (sampleCount < sampleWindowSize) sampleCount++
        if (ms > peakFrameTimeMs) peakFrameTimeMs = ms
    }

    fun resetPeak() {
        peakFrameTimeMs = 0f
    }

    fun snapshot(
        activeUnits: Int = 0,
        activeBuildings: Int = 0,
        activeProjectiles: Int = 0,
        activeExplosions: Int = 0
    ): PerformanceSnapshot {
        var sum = 0f
        for (i in 0 until sampleCount) {
            sum += frameTimesMs[i]
        }
        val avgMs = if (sampleCount > 0) sum / sampleCount else 16.67f
        val fps = (1000f / avgMs.coerceAtLeast(1f)).roundToInt().coerceIn(0, 240)

        val rt = Runtime.getRuntime()
        val usedBytes = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        val usedMb = (usedBytes / (1024L * 1024L)).toInt()
        val maxMb = (rt.maxMemory() / (1024L * 1024L)).toInt().coerceAtLeast(usedMb)

        return PerformanceSnapshot(
            fps = fps,
            avgFrameTimeMs = avgMs,
            peakFrameTimeMs = peakFrameTimeMs,
            usedHeapMb = usedMb,
            maxHeapMb = maxMb,
            activeUnits = activeUnits,
            activeBuildings = activeBuildings,
            activeProjectiles = activeProjectiles,
            activeExplosions = activeExplosions
        )
    }

    companion object {
        fun maxProjectilesFor(quality: GraphicsQuality): Int = when (quality) {
            GraphicsQuality.LOW -> 28
            GraphicsQuality.MEDIUM -> 52
            GraphicsQuality.HIGH -> 96
        }

        fun maxExplosionsFor(quality: GraphicsQuality): Int = when (quality) {
            GraphicsQuality.LOW -> 14
            GraphicsQuality.MEDIUM -> 28
            GraphicsQuality.HIGH -> 48
        }

        fun fogRefreshIntervalFor(quality: GraphicsQuality): Float = when (quality) {
            GraphicsQuality.LOW -> 0.25f
            GraphicsQuality.MEDIUM -> 0.16f
            GraphicsQuality.HIGH -> 0.11f
        }
    }
}
