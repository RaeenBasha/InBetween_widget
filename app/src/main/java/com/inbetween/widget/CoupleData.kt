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
