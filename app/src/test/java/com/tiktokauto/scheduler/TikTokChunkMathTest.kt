package com.tiktokauto.scheduler

import com.tiktokauto.scheduler.domain.TikTokChunkMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokChunkMathTest {

    private val mb = 1024L * 1024L

    @Test
    fun smallVideo_usesSingleChunk() {
        val size = 25L * mb + 123L
        val plan = TikTokChunkMath.plan(size)

        assertEquals(1, plan.totalChunkCount)
        assertEquals(size, plan.chunkSize)
        assertEquals(listOf(0L..(size - 1L)), plan.ranges)
        assertEquals("bytes 0-${size - 1L}/$size", TikTokChunkMath.contentRangeHeader(plan.ranges.first(), size))
    }

    @Test
    fun exact64MbVideo_usesSingleChunk() {
        val size = 64L * mb
        val plan = TikTokChunkMath.plan(size)

        assertEquals(1, plan.totalChunkCount)
        assertEquals(size, plan.chunkSize)
    }

    @Test
    fun largeVideoWithTinyRemainder_mergesRemainderIntoFinalChunk() {
        // 72 MB = 7 * 10 MB + 2 MB remainder -> MUST be 7 chunks, NOT 8 (no <5MB trailing chunk!)
        val size = 72L * mb
        val plan = TikTokChunkMath.plan(size)

        assertEquals(10L * mb, plan.chunkSize)
        assertEquals(7, plan.totalChunkCount)
        assertEquals(7, plan.ranges.size)

        // First 6 chunks are exactly 10 MB
        for (i in 0 until 6) {
            val len = plan.ranges[i].last - plan.ranges[i].first + 1L
            assertEquals(10L * mb, len)
        }
        // Final chunk absorbs trailing 2 MB -> 12 MB
        val finalLen = plan.ranges.last().last - plan.ranges.last().first + 1L
        assertEquals(12L * mb, finalLen)
        assertEquals(size - 1L, plan.ranges.last().last)

        // Verify contiguous byte coverage
        var expectedStart = 0L
        for (range in plan.ranges) {
            assertEquals(expectedStart, range.first)
            expectedStart = range.last + 1L
        }
        assertEquals(size, expectedStart)
        assertTrue(finalLen >= 5L * mb)
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroSize_throwsIllegalArgument() {
        TikTokChunkMath.plan(0L)
    }
}
