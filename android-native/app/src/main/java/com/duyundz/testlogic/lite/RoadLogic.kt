package com.duyundz.testlogic.lite

enum class Token {
    L, H;

    val label: String get() = name
}

data class BigRoadCell(
    val col: Int,
    val row: Int,
    val token: Token,
    val sessionIndex: Int,
    val streakLength: Int,
    val isTurn: Boolean,
    val isLatest: Boolean
)

data class BigRoadData(
    val cells: List<BigRoadCell>,
    val columns: Int
)

data class BeadCell(
    val col: Int,
    val row: Int,
    val token: Token,
    val sessionIndex: Int,
    val isLatest: Boolean
)

data class BeadPlateData(
    val cells: List<BeadCell>,
    val columns: Int
)

data class HistoryStats(
    val total: Int,
    val lowCount: Int,
    val highCount: Int,
    val currentStreakToken: Token?,
    val currentStreakLength: Int,
    val maxLowStreak: Int,
    val maxHighStreak: Int,
    val dragonRuns: Int
)

object RoadLogic {
    const val ROAD_ROWS = 6

    fun buildBigRoad(tokens: List<Token>, rows: Int = ROAD_ROWS): BigRoadData {
        if (tokens.isEmpty()) return BigRoadData(emptyList(), 0)

        val occupied = HashSet<Long>()
        val cells = ArrayList<BigRoadCell>(tokens.size)

        fun key(col: Int, row: Int): Long = (col.toLong() shl 16) or (row.toLong() and 0xFFFFL)

        var prevToken: Token? = null
        var originCol = -1
        var curCol = 0
        var curRow = 0
        var streakLength = 0
        var maxCol = 0

        for (idx in tokens.indices) {
            val token = tokens[idx]
            val sessionIndex = idx + 1
            val isLatest = idx == tokens.lastIndex
            var isTurn = false

            if (prevToken == null) {
                originCol = 0
                curCol = 0
                curRow = 0
                streakLength = 1
            } else if (token == prevToken) {
                streakLength += 1
                val nextRow = curRow + 1
                if (nextRow < rows && !occupied.contains(key(curCol, nextRow))) {
                    curRow = nextRow
                } else {
                    curCol += 1
                    isTurn = true
                }
            } else {
                var nextOrigin = originCol + 1
                while (occupied.contains(key(nextOrigin, 0))) {
                    nextOrigin += 1
                }
                originCol = nextOrigin
                curCol = nextOrigin
                curRow = 0
                streakLength = 1
            }

            occupied.add(key(curCol, curRow))
            if (curCol > maxCol) maxCol = curCol

            cells.add(
                BigRoadCell(
                    col = curCol,
                    row = curRow,
                    token = token,
                    sessionIndex = sessionIndex,
                    streakLength = streakLength,
                    isTurn = isTurn,
                    isLatest = isLatest
                )
            )
            prevToken = token
        }

        return BigRoadData(cells, maxCol + 1)
    }

    fun buildBeadPlate(tokens: List<Token>, rows: Int = ROAD_ROWS): BeadPlateData {
        if (tokens.isEmpty()) return BeadPlateData(emptyList(), 0)
        val cells = tokens.mapIndexed { idx, token ->
            BeadCell(
                col = idx / rows,
                row = idx % rows,
                token = token,
                sessionIndex = idx + 1,
                isLatest = idx == tokens.lastIndex
            )
        }
        val columns = (tokens.size + rows - 1) / rows
        return BeadPlateData(cells, columns)
    }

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
            currentStreakToken = runToken,
            currentStreakLength = runLen,
            maxLowStreak = maxLow,
            maxHighStreak = maxHigh,
            dragonRuns = dragonRuns
        )
    }
}
