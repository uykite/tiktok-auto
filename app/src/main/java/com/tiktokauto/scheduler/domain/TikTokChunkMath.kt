package com.tiktokauto.scheduler.domain

data class ChunkPlan(
    val chunkSize: Long,
    val totalChunkCount: Int,
    val ranges: List<LongRange>
)

object TikTokChunkMath {
    const val MAX_SINGLE_CHUNK_BYTES: Long = 64L * 1024L * 1024L
    const val MULTI_CHUNK_SIZE_BYTES: Long = 10L * 1024L * 1024L

    fun plan(videoSize: Long): ChunkPlan {
        require(videoSize > 0L) { "Размер видео должен быть больше 0 байт" }

        if (videoSize <= MAX_SINGLE_CHUNK_BYTES) {
            return ChunkPlan(
                chunkSize = videoSize,
                totalChunkCount = 1,
                ranges = listOf(0L..(videoSize - 1L))
            )
        }

        val chunkSize = MULTI_CHUNK_SIZE_BYTES
        val totalChunks = (videoSize / chunkSize).toInt()
        val ranges = ArrayList<LongRange>(totalChunks)

        for (index in 0 until totalChunks) {
            val start = index.toLong() * chunkSize
            val end = if (index == totalChunks - 1) {
                videoSize - 1L
            } else {
                start + chunkSize - 1L
            }
            ranges.add(start..end)
        }

        return ChunkPlan(
            chunkSize = chunkSize,
            totalChunkCount = totalChunks,
            ranges = ranges
        )
    }

    fun contentRangeHeader(range: LongRange, totalSize: Long): String {
        return "bytes ${range.first}-${range.last}/$totalSize"
    }
}
