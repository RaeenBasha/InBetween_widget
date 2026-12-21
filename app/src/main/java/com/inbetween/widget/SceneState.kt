package com.inbetween.widget

import android.content.Context
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.floor

enum class DayPhase { MORNING, DAY, EVENING, NIGHT }

enum class Weather {
    CLEAR, PARTLY_CLOUDY, CLOUDY, FOG, DRIZZLE, RAIN, SNOW, STORM;

    companion object {
        /** Maps a WMO weather code (as returned by Open-Meteo) to what we draw. */
        fun fromWmo(code: Int): Weather = when (code) {
            0 -> CLEAR
            1, 2 -> PARTLY_CLOUDY
            3 -> CLOUDY
            45, 48 -> FOG
            in 51..57 -> DRIZZLE
            in 61..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> CLEAR
        }
    }
}

/** Everything the renderer needs to paint one background. */
data class Scene(
    val phase: DayPhase,
    /** 0 at the start of the day phase, 0.5 at midday, 1 at its end: moves the sun across the sky. */
    val sunProgress: Float,
    /** 0 = new moon, 0.25 = first quarter, 0.5 = full, 0.75 = last quarter. */
    val moonPhase: Double,
    val southernHemisphere: Boolean,
    val weather: Weather,
    /** Changes once a day so stars and raindrops stay put between redraws. */
    val seed: Int,
    /** The couple's anniversary: festive colours, bunting, confetti and hearts (fireworks at night). */
    val celebration: Boolean = false,
)

object SceneClock {
    private const val DEFAULT_SUNRISE = 6 * 60 + 30
    private const val DEFAULT_SUNSET = 18 * 60 + 30

    // A known new moon (2000-01-06 18:14 UTC) and the mean length of a lunar month.
    private const val NEW_MOON_EPOCH_MS = 947_182_440_000L
    private const val SYNODIC_MONTH_DAYS = 29.530588853

    fun current(context: Context, now: ZonedDateTime = ZonedDateTime.now()): Scene {
        val snap = WeatherStore.load(context)
        val (sunrise, sunset) = sunTimes(snap)
        val minute = now.hour * 60 + now.minute
        val (morning, day, evening, night) = boundaries(sunrise, sunset)

        val phase = when {
            minute < morning -> DayPhase.NIGHT
            minute < day -> DayPhase.MORNING
            minute < evening -> DayPhase.DAY
            minute < night -> DayPhase.EVENING
            else -> DayPhase.NIGHT
        }
        val progress = ((minute - day).toFloat() / (evening - day).coerceAtLeast(1)).coerceIn(0f, 1f)
        val nowMs = now.toInstant().toEpochMilli()

        return Scene(
            phase = phase,
            sunProgress = progress,
            moonPhase = moonPhase(now.toInstant()),
            southernHemisphere = (snap.lat ?: 1.0) < 0,
            weather = snap.weatherAt(nowMs),
            seed = now.toLocalDate().toEpochDay().toInt(),
        )
    }

    /** The next moment the widget should be redrawn: a change of scene, noon (new quote) or midnight. */
    fun nextChange(context: Context, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val (sunrise, sunset) = sunTimes(WeatherStore.load(context))
        val minute = now.hour * 60 + now.minute
        val next = (boundaries(sunrise, sunset) + listOf(12 * 60, 24 * 60))
            .filter { it > minute }
            .min()
        return now.toLocalDate().atStartOfDay(now.zone).plusMinutes(next.toLong() + 1)
    }

    fun moonPhase(at: Instant): Double {
        val days = (at.toEpochMilli() - NEW_MOON_EPOCH_MS) / 86_400_000.0
        val cycles = days / SYNODIC_MONTH_DAYS
        return cycles - floor(cycles)
    }

    /** Start of morning, day, evening and night, in minutes after local midnight. */
    private fun boundaries(sunrise: Int, sunset: Int) =
        listOf(sunrise - 40, sunrise + 150, sunset - 90, sunset + 40)

    private fun sunTimes(snap: WeatherSnapshot): Pair<Int, Int> {
        val rise = snap.sunrise
        val set = snap.sunset
        // Fall back when unknown or in polar day/night, where these times stop making sense.
        return if (rise != null && set != null && set - rise in 300..1200) rise to set
        else DEFAULT_SUNRISE to DEFAULT_SUNSET
    }
}
