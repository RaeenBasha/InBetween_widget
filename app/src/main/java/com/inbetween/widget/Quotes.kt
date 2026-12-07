package com.inbetween.widget

import android.content.Context
import java.time.LocalDateTime
import kotlin.random.Random

object Quotes {
    /** A random quote that stays the same for 12 hours (midnight–noon, noon–midnight). */
    fun current(context: Context, now: LocalDateTime = LocalDateTime.now()): String {
        val quotes = context.resources.getStringArray(R.array.romantic_quotes)
        val halfDay = now.toLocalDate().toEpochDay() * 2 + if (now.hour >= 12) 1 else 0
        return quotes[Random(halfDay).nextInt(quotes.size)]
    }
}
