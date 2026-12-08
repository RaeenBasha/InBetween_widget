package com.inbetween.widget

import android.content.Context
import java.time.LocalDateTime
import kotlin.random.Random

data class Quote(val text: String, val author: String) {
    /** The quote in curly quotation marks, as shown on the widget. */
    val display: String get() = "“$text”"
}

object Quotes {
    fun all(context: Context): List<Quote> =
        context.resources.getStringArray(R.array.romantic_quotes).map { item ->
            val (text, author) = item.split('|', limit = 2)
            Quote(text.trim(), author.trim())
        }

    /** A random quote that stays the same for 12 hours (midnight–noon, noon–midnight). */
    fun current(context: Context, now: LocalDateTime = LocalDateTime.now()): Quote {
        val quotes = all(context)
        val halfDay = now.toLocalDate().toEpochDay() * 2 + if (now.hour >= 12) 1 else 0
        return quotes[Random(halfDay).nextInt(quotes.size)]
    }
}
