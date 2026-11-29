package com.wowsha.repilot

import kotlin.math.min

/** Reading speed choices in Settings. The number is characters per second shown on screen. */
val READING_SPEEDS = listOf(
    Triple("off", "Off", 0),
    Triple("relaxed", "Relaxed", 25),
    Triple("normal", "Normal", 45),
    Triple("quick", "Quick", 90)
)

const val DEFAULT_READING_SPEED = "normal"

fun readingCharsPerSecond(id: String): Int =
    READING_SPEEDS.firstOrNull { it.first == id }?.third ?: READING_SPEEDS.first { it.first == DEFAULT_READING_SPEED }.third

/**
 * How much of the reply is shown after [dtMillis] more time. The model may have produced
 * [available] characters already, but they are revealed at about [charsPerSecond]. When a big
 * backlog builds up the pace rises gently, so a very long reply never makes you wait for minutes.
 * Returns the new number of characters shown (fractional).
 */
fun pacedStep(shown: Double, available: Int, charsPerSecond: Int, dtMillis: Long): Double {
    if (charsPerSecond <= 0) return available.toDouble()
    val backlog = available - shown
    if (backlog <= 0) return available.toDouble()
    val rate = charsPerSecond * (1.0 + backlog / 800.0)
    return min(available.toDouble(), shown + rate * dtMillis / 1000.0)
}

/** Moves a cut position back to a word boundary so text appears word by word. */
fun snapToWord(text: String, n: Int): Int {
    if (n >= text.length) return text.length
    if (n <= 0) return 0
    if (text[n].isWhitespace() || text[n - 1].isWhitespace()) return n
    var i = n
    while (i > 0 && n - i < 12) {
        if (text[i - 1].isWhitespace()) return i
        i--
    }
    return n
}
