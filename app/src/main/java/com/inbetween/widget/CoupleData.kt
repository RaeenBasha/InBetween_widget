package com.inbetween.widget

import android.content.Context
import java.time.LocalDate
import java.time.Period

enum class RelationshipType(val captionRes: Int) {
    DATING(R.string.caption_dating),
    ENGAGED(R.string.caption_engaged),
    MARRIED(R.string.caption_married),
}

data class Couple(
    val herName: String,
    val hisName: String,
    val startDate: LocalDate,
    val type: RelationshipType,
) {
    /** Whole years, months and days from the start date up to [today]. */
    fun durationUntil(today: LocalDate = LocalDate.now()): Period =
        if (startDate.isAfter(today)) Period.ZERO else Period.between(startDate, today)

    /**
     * True on each yearly anniversary of the start date (not the start date itself).
     * Someone who started on 29 February celebrates on 28 February in other years.
     */
    fun isAnniversary(today: LocalDate = LocalDate.now()): Boolean {
        val years = today.year - startDate.year
        return years >= 1 && startDate.plusYears(years.toLong()) == today
    }
}

/** How the widget looks, separate from the couple's details. */
object AppearanceStore {
    private const val PREFS = "appearance"
    private const val KEY_TRANSPARENCY = "background_transparency"

    /** 0 = solid scenery, 100 = no background at all (names and count only). */
    fun transparency(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_TRANSPARENCY, 0)

    fun setTransparency(context: Context, percent: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_TRANSPARENCY, percent.coerceIn(0, 100))
            .apply()
    }

    /** Converts a transparency percentage into the image alpha Android expects (0–255). */
    fun imageAlpha(percent: Int): Int = ((100 - percent.coerceIn(0, 100)) * 255 + 50) / 100
}

object CoupleStore {
    private const val PREFS = "couple"
    private const val KEY_HER = "her_name"
    private const val KEY_HIS = "his_name"
    private const val KEY_DATE = "start_date"
    private const val KEY_TYPE = "type"

    fun load(context: Context): Couple? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val date = p.getString(KEY_DATE, null) ?: return null
        return Couple(
            herName = p.getString(KEY_HER, "") ?: "",
            hisName = p.getString(KEY_HIS, "") ?: "",
            startDate = LocalDate.parse(date),
            type = runCatching { RelationshipType.valueOf(p.getString(KEY_TYPE, "")!!) }
                .getOrDefault(RelationshipType.DATING),
        )
    }

    fun save(context: Context, couple: Couple) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_HER, couple.herName)
            .putString(KEY_HIS, couple.hisName)
            .putString(KEY_DATE, couple.startDate.toString())
            .putString(KEY_TYPE, couple.type.name)
            .apply()
    }
}
