package io.github.ndev.flockeyes.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import io.github.ndev.flockeyes.App
import io.github.ndev.flockeyes.core.report.BestSpot
import io.github.ndev.flockeyes.debug.DebugLog

/**
 * Finds where a count is being made, if the user has turned that on (Settings → Privacy & data). It asks
 * Android's own location service, only from when a count starts until the position is good enough, the
 * count ends or two minutes have gone. The position is kept with the count and nowhere else.
 */
class Whereabouts private constructor(private val app: App, private val count: Long, private val started: Long) : LocationListener {
    private val main = Handler(Looper.getMainLooper())
    private val lm = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val found = BestSpot()
    private var over = false
    private val giveUp = Runnable { end() }

    @SuppressLint("MissingPermission") // checked in start()
    private fun begin() {
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList()).filter { it != LocationManager.PASSIVE_PROVIDER }
        if (providers.isEmpty()) {
            DebugLog.add("place", "The phone's location is switched off: the count is saved without a place")
            return
        }
        main.postDelayed(giveUp, LONGEST)
        // With only a rough position allowed, some of these may be refused: use the others.
        for (p in providers) runCatching { lm.getLastKnownLocation(p) }.getOrNull()?.let { onLocationChanged(it) }
        for (p in providers) if (!over) runCatching { lm.requestLocationUpdates(p, 1000L, 0f, this, Looper.getMainLooper()) }
    }

    override fun onLocationChanged(l: Location) {
        if (over || !l.hasAccuracy()) return
        // Turned off meanwhile.
        if (!app.prefs.savePlace) return end()
        val age = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000
        if (found.offer(l.latitude, l.longitude, l.accuracy.toDouble(), age)) {
            val spot = found.best
            app.io.execute {
                runCatching { app.db.setSpot(count, started, spot) }.onFailure { DebugLog.error("place", "Couldn't save the place", it) }
                app.dataChanged()
            }
        }
        if (found.done) end()
    }

    // Before Android 11 these have no default, and the system calls them.
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    @Deprecated("Not called since Android 10")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    /** The count has ended. A quick one may be over before the phone knows where it is: it gets a little longer. */
    fun countEnded() {
        main.post {
            if (over) return@post
            if (found.best != null) end() else {
                main.removeCallbacks(giveUp)
                main.postDelayed(giveUp, AFTER)
            }
        }
    }

    /** The count was thrown away. */
    fun cancel() {
        main.post { end() }
    }

    private fun end() {
        if (over) return
        over = true
        main.removeCallbacks(giveUp)
        runCatching { lm.removeUpdates(this) }
        // Not the place itself: the log can be copied into a bug report.
        DebugLog.add("place", found.best?.let { "Place found for count $count, ${it.accuracyText()}" } ?: "No place found for count $count")
    }

    companion object {
        private const val LONGEST = 120_000L
        private const val AFTER = 30_000L
        val PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

        /** Android lets the app know where the phone is (exactly, or roughly). */
        fun allowed(context: Context): Boolean =
            PERMISSIONS.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

        /** The phone's own location switch is on. */
        fun switchedOn(context: Context): Boolean =
            runCatching { LocationManagerCompat.isLocationEnabled(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager) }.getOrDefault(false)

        /** Starts looking, if it's wanted and allowed. */
        fun start(app: App, count: Long, started: Long): Whereabouts? {
            if (!app.prefs.savePlace || !allowed(app)) return null
            val w = Whereabouts(app, count, started)
            w.main.post { if (!w.over) w.begin() }
            return w
        }
    }
}
