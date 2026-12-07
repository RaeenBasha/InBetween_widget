package com.inbetween.widget

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class WeatherSnapshot(
    val enabled: Boolean,
    val lat: Double?,
    val lon: Double?,
    val code: Int?,
    val fetchedAt: Long,
    /** Minutes after local midnight. */
    val sunrise: Int?,
    val sunset: Int?,
) {
    /** Old weather is worse than none: after 6 hours we stop drawing it. */
    fun weatherAt(nowMs: Long): Weather =
        if (!enabled || code == null || nowMs - fetchedAt > 6 * HOUR) Weather.CLEAR
        else Weather.fromWmo(code)

    fun needsRefresh(nowMs: Long) = enabled && lat != null && nowMs - fetchedAt > 150 * MINUTE

    companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}

/**
 * Caches the latest weather and sun times for the couple's approximate location.
 * Weather comes from Open-Meteo (free, no account or key). Only the location rounded to
 * about 1 km is sent.
 */
object WeatherStore {
    private const val PREFS = "weather"

    fun load(context: Context): WeatherSnapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        fun int(key: String) = if (p.contains(key)) p.getInt(key, 0) else null
        fun double(key: String) = if (p.contains(key)) p.getFloat(key, 0f).toDouble() else null
        return WeatherSnapshot(
            enabled = p.getBoolean("enabled", false),
            lat = double("lat"),
            lon = double("lon"),
            code = int("code"),
            fetchedAt = p.getLong("fetched_at", 0L),
            sunrise = int("sunrise"),
            sunset = int("sunset"),
        )
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putBoolean("enabled", enabled)
            if (!enabled) clear().putBoolean("enabled", false)
        }.apply()
    }

    fun saveLocation(context: Context, lat: Double, lon: Double) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat("lat", lat.toFloat())
            .putFloat("lon", lon.toFloat())
            .apply()
    }

    /** Blocking network call: run it off the main thread. Returns true on success. */
    fun fetch(context: Context): Boolean {
        val snap = load(context)
        val lat = snap.lat ?: return false
        val lon = snap.lon ?: return false
        if (!snap.enabled) return false

        val url = URL(
            String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f" +
                    "&current=weather_code&daily=sunrise,sunset&timezone=auto&forecast_days=1",
                lat, lon,
            ),
        )
        val conn = url.openConnection() as HttpURLConnection
        return try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            if (conn.responseCode != 200) return false
            val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
            val code = json.getJSONObject("current").getInt("weather_code")
            val daily = json.getJSONObject("daily")
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("code", code)
                .putInt("sunrise", minuteOfDay(daily.getJSONArray("sunrise").getString(0)))
                .putInt("sunset", minuteOfDay(daily.getJSONArray("sunset").getString(0)))
                .putLong("fetched_at", System.currentTimeMillis())
                .apply()
            true
        } catch (e: Exception) {
            false
        } finally {
            conn.disconnect()
        }
    }

    /** "2026-12-07T07:12" -> 432 */
    private fun minuteOfDay(isoLocal: String): Int {
        val time = isoLocal.substringAfter('T')
        return time.substring(0, 2).toInt() * 60 + time.substring(3, 5).toInt()
    }
}
