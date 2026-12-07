package com.inbetween.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/**
 * Draws the real widget for every time of day and weather into PNG contact sheets under
 * app/build/scene-previews, so the scenery can be reviewed without a phone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScenePreviewTest {

    private val context = RuntimeEnvironment.getApplication()
    private val out = File("build/scene-previews").apply { mkdirs() }

    private val weathers = listOf(
        Weather.CLEAR, Weather.PARTLY_CLOUDY, Weather.CLOUDY,
        Weather.RAIN, Weather.STORM, Weather.SNOW, Weather.FOG,
    )

    private fun saveCouple() = CoupleStore.save(
        context,
        Couple("Ayesha", "Omar", LocalDate.now().minusYears(3).minusMonths(4).minusDays(12), RelationshipType.MARRIED),
    )

    private fun drawWidget(size: SizeF, scene: Scene): Bitmap {
        val density = context.resources.displayMetrics.density
        val w = (size.width * density).toInt()
        val h = (size.height * density).toInt()
        val parent = FrameLayout(context)
        val view = CoupleWidgetProvider.buildViews(context, size, scene).apply(context, parent)
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    private fun sheet(name: String, rows: List<List<Bitmap>>) {
        val gap = 24
        val cellW = rows.maxOf { r -> r.maxOf { it.width } }
        val cellH = rows.maxOf { r -> r.maxOf { it.height } }
        val cols = rows.maxOf { it.size }
        val sheet = Bitmap.createBitmap(cols * (cellW + gap) + gap, rows.size * (cellH + gap) + gap, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(Color.rgb(236, 236, 240))
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, bmp -> c.drawBitmap(bmp, (gap + x * (cellW + gap)).toFloat(), (gap + y * (cellH + gap)).toFloat(), null) }
        }
        File(out, "$name.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun renderAllScenes() {
        saveCouple()
        listOf("4x1" to SizeF(340f, 84f), "4x2" to SizeF(340f, 170f)).forEach { (label, size) ->
            // Rows: weather; columns: morning, day, evening, night
            sheet(
                "widget-$label",
                weathers.map { weather ->
                    DayPhase.values().map { phase -> drawWidget(size, Scene(phase, 0.5f, 0.38, false, weather, 7)) }
                },
            )
        }
        // The moon through a month: new, crescents, quarters, gibbous, full (two rows)
        val moons = (0 until 8).map { i ->
            drawWidget(SizeF(340f, 84f), Scene(DayPhase.NIGHT, 0f, i / 8.0, false, Weather.CLEAR, 3))
        }
        sheet("moon-phases", moons.chunked(4))
        // Sun moving across the day sky
        sheet("sun-path", listOf(listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map {
            drawWidget(SizeF(340f, 170f), Scene(DayPhase.DAY, it, 0.0, false, Weather.CLEAR, 3))
        }))
    }

    @Test
    fun transparencyLevels() {
        saveCouple()
        sheet("transparency", listOf(listOf(0, 50, 100).map { percent ->
            AppearanceStore.setTransparency(context, percent)
            drawWidget(SizeF(340f, 170f), Scene(DayPhase.EVENING, 0f, 0.0, false, Weather.CLEAR, 1))
        }))
        AppearanceStore.setTransparency(context, 0)
    }

    @Test
    fun emptyWidgetInvitesSetup() {
        context.getSharedPreferences("couple", 0).edit().clear().commit()
        sheet("empty", listOf(listOf(drawWidget(SizeF(340f, 84f), Scene(DayPhase.EVENING, 0f, 0.0, false, Weather.CLEAR, 1)))))
    }
}
