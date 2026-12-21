package com.duyundz.testlogic.lite.hybrid

enum class Token { L, H }

data class HistoryStats(
    val total: Int,
    val lowCount: Int,
    val highCount: Int,
    val maxLowStreak: Int,
    val maxHighStreak: Int,
    val dragonRuns: Int
)

object RoadLogic {
    fun computeStats(tokens: List<Token>): HistoryStats {
        var lowCount = 0
        var highCount = 0
        var maxLow = 0
        var maxHigh = 0
        var dragonRuns = 0
        var runToken: Token? = null
        var runLen = 0

        for (token in tokens) {
            if (token == Token.L) lowCount += 1 else highCount += 1
            if (token == runToken) {
                runLen += 1
            } else {
                if (runLen >= 4) dragonRuns += 1
                runToken = token
                runLen = 1
            }
            if (token == Token.L && runLen > maxLow) maxLow = runLen
            if (token == Token.H && runLen > maxHigh) maxHigh = runLen
        }
        if (runLen >= 4) dragonRuns += 1

        return HistoryStats(
            total = tokens.size,
            lowCount = lowCount,
            highCount = highCount,
            maxLowStreak = maxLow,
            maxHighStreak = maxHigh,
            dragonRuns = dragonRuns
        )
    }
}
