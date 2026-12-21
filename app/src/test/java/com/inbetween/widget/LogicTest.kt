package com.inbetween.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period

@RunWith(RobolectricTestRunner::class)
class LogicTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun moonPhaseMatchesKnownDates() {
        // New moon 2024-01-11 11:57 UTC, full moon 2024-01-25 17:54 UTC
        val nearNew = SceneClock.moonPhase(Instant.parse("2024-01-11T11:57:00Z"))
        assertTrue("new moon was $nearNew", nearNew < 0.02 || nearNew > 0.98)
        assertEquals(0.5, SceneClock.moonPhase(Instant.parse("2024-01-25T17:54:00Z")), 0.03)
    }

    @Test
    fun quoteStaysForTwelveHours() {
        val morning = Quotes.current(context, LocalDateTime.of(2026, 12, 7, 0, 5))
        assertEquals(morning, Quotes.current(context, LocalDateTime.of(2026, 12, 7, 11, 55)))
        val all = Quotes.all(context)
        assertTrue(all.size >= 50)
        all.forEach {
            assertTrue("missing author: $it", it.author.isNotBlank())
            assertTrue("too long for two lines: $it", it.text.length <= 115)
        }
    }

    @Test
    fun anniversaryIsEachYearOnTheStartDate() {
        val couple = Couple("A", "B", LocalDate.of(2020, 6, 14), RelationshipType.MARRIED)
        assertTrue(couple.isAnniversary(LocalDate.of(2021, 6, 14)))
        assertTrue(couple.isAnniversary(LocalDate.of(2026, 6, 14)))
        assertFalse(couple.isAnniversary(LocalDate.of(2020, 6, 14))) // the day itself
        assertFalse(couple.isAnniversary(LocalDate.of(2026, 6, 15)))
        assertFalse(couple.isAnniversary(LocalDate.of(2026, 7, 14)))

        val leap = Couple("A", "B", LocalDate.of(2024, 2, 29), RelationshipType.DATING)
        assertTrue(leap.isAnniversary(LocalDate.of(2025, 2, 28)))
        assertFalse(leap.isAnniversary(LocalDate.of(2025, 3, 1)))
        assertTrue(leap.isAnniversary(LocalDate.of(2028, 2, 29)))
        assertFalse(leap.isAnniversary(LocalDate.of(2028, 2, 28)))
    }

    @Test
    fun transparencyMapsToAlpha() {
        assertEquals(255, AppearanceStore.imageAlpha(0))
        assertEquals(128, AppearanceStore.imageAlpha(50))
        assertEquals(0, AppearanceStore.imageAlpha(100))
        assertEquals(0, AppearanceStore.imageAlpha(150))
    }

    @Test
    fun widgetCanBePlacedOnHomeAndLockScreen() {
        val parser = context.resources.getXml(R.xml.couple_widget_info)
        while (parser.name != "appwidget-provider") parser.next()
        val category = parser.getAttributeIntValue("http://schemas.android.com/apk/res/android", "widgetCategory", 0)
        assertEquals(1, category and 1) // home_screen
        assertEquals(2, category and 2) // keyguard (lock screen)
    }

    /** Without ACCESS_NETWORK_STATE, Android 14+ crashes the app when weather is turned on. */
    @Test
    fun declaresPermissionsForWeatherJob() {
        @Suppress("DEPRECATION")
        val requested = context.packageManager
            .getPackageInfo(context.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
            .requestedPermissions.orEmpty().toList()
        assertTrue(requested.toString(), "android.permission.ACCESS_NETWORK_STATE" in requested)
        assertTrue(requested.toString(), "android.permission.INTERNET" in requested)
    }

    @Test
    fun schedulingWeatherNeverCrashes() {
        WeatherStore.setEnabled(context, true)
        WeatherStore.saveLocation(context, 12.97, 77.59)
        WeatherJobService.schedule(context)
        CoupleWidgetProvider.refreshScenery(context)
    }

    @Test
    fun weatherCodes() {
        assertEquals(Weather.CLEAR, Weather.fromWmo(0))
        assertEquals(Weather.RAIN, Weather.fromWmo(63))
        assertEquals(Weather.RAIN, Weather.fromWmo(81))
        assertEquals(Weather.SNOW, Weather.fromWmo(73))
        assertEquals(Weather.STORM, Weather.fromWmo(95))
        assertEquals(Weather.FOG, Weather.fromWmo(45))
    }

    @Test
    fun durationCountsYearsMonthsDays() {
        val c = Couple("A", "B", LocalDate.of(2020, 2, 29), RelationshipType.MARRIED)
        assertEquals(Period.of(6, 9, 8), c.durationUntil(LocalDate.of(2026, 12, 7)))
        assertEquals(Period.ZERO, c.durationUntil(LocalDate.of(2019, 1, 1)))
    }
}
