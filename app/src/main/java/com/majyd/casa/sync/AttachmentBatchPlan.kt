package com.majyd.casa.sync

internal object AttachmentBatchPlan {
    fun rounds(activeCount: Int, batchSize: Int, maxRounds: Int): Int {
        require(activeCount >= 0 && batchSize > 0 && maxRounds > 0)
        val candidateWindows = (activeCount + batchSize - 1) / batchSize
        return candidateWindows.coerceIn(1, maxRounds)
    }

    fun isCapped(activeCount: Int, batchSize: Int, maxRounds: Int): Boolean {
        require(activeCount >= 0 && batchSize > 0 && maxRounds > 0)
        return (activeCount + batchSize - 1) / batchSize > maxRounds
    }
}
