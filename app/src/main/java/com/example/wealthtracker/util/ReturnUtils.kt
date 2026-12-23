package com.example.wealthtracker.util

object ReturnUtils {
    /** Percentage gain or loss on an investment. */
    fun returnPercent(invested: Double, current: Double): Double =
        (current - invested) / current * 100

    /** Average amount per investment. */
    fun averageAmount(amounts: List<Double>): Double =
        amounts.reduce { a, b -> a + b } / amounts.size
}
