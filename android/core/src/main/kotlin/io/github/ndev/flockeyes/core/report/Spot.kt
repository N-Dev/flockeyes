package io.github.ndev.flockeyes.core.report

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Where a count was made: degrees north and east, and how far out that may be (metres). */
class Spot(val lat: Double, val lon: Double, val accuracy: Double) {
    /** "53.52631° N, 7.33900° W" (five places is about a metre). */
    fun text(): String = "%.5f° %s, %.5f° %s".format(Locale.ROOT, abs(lat), if (lat < 0) "S" else "N", abs(lon), if (lon < 0) "W" else "E")

    /** "within about 12 m". */
    fun accuracyText(): String = if (accuracy < 1000) "within about ${accuracy.roundToInt().coerceAtLeast(1)} m" else "within about %.1f km".format(Locale.ROOT, accuracy / 1000)

    /** The same as a pair a map takes: "53.526310,-7.339000". */
    fun query(): String = "%.6f,%.6f".format(Locale.ROOT, lat, lon)
}

/**
 * Picks the best of the positions the phone reports while a count begins: the first ones are often rough,
 * or from before.
 */
class BestSpot(private val goodEnough: Double = GOOD, private val maxAgeMs: Long = MAX_AGE) {
    var best: Spot? = null
        private set

    /** No better one is worth waiting for. */
    val done: Boolean get() = best?.let { it.accuracy <= goodEnough } ?: false

    /** Takes a position `ageMs` old. True if it's the best yet (and should be saved). */
    fun offer(lat: Double, lon: Double, accuracy: Double, ageMs: Long): Boolean {
        if (!lat.isFinite() || !lon.isFinite() || abs(lat) > 90 || abs(lon) > 180) return false
        if (!accuracy.isFinite() || accuracy <= 0) return false
        // An old one may be from the last field.
        if (ageMs > maxAgeMs) return false
        val b = best
        if (b != null && accuracy >= b.accuracy) return false
        best = Spot(lat, lon, accuracy)
        return true
    }

    companion object {
        /** Metres: enough to tell which field, or which gate. */
        const val GOOD = 15.0
        const val MAX_AGE = 60_000L
    }
}
