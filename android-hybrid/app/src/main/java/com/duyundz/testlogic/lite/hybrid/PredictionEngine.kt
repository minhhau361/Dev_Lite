package com.duyundz.testlogic.lite.hybrid

import kotlin.random.Random

data class Prediction(
    val firstPercent: Int,
    val secondPercent: Int
) {
    val firstText: String get() = "$firstPercent%"
    val secondText: String get() = "$secondPercent%"
}

object PredictionEngine {
    const val MIN_SESSIONS = 10

    @JvmStatic
    fun predict(
        history: List<String>,
        nextBoolean: () -> Boolean = { Random.nextBoolean() }
    ): Prediction? {
        val total = history.size
        if (total < MIN_SESSIONS) return null

        var first = history.count { it == "L" } * 100 / total
        if (first == 50) {
            first = if (nextBoolean()) 53 else 47
        }

        return Prediction(first, 100 - first)
    }
}
