package com.inbetween.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.SizeF
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import org.junit.Assert.assertEquals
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

    private fun layoutWidget(size: SizeF, scene: Scene, quote: Quote = Quotes.all(context).first()): View {
        val density = context.resources.displayMetrics.density
        val w = (size.width * density).toInt()
        val h = (size.height * density).toInt()
        val parent = FrameLayout(context)
        val view = CoupleWidgetProvider.buildViews(context, size, scene, quote).apply(context, parent)
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        return view
    }

    private fun drawWidget(size: SizeF, scene: Scene, quote: Quote = Quotes.all(context).first()): Bitmap {
        val view = layoutWidget(size, scene, quote)
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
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
        // Anniversary: celebration scenery at every time of day, even when it is raining
        sheet("anniversary", listOf(SizeF(340f, 84f), SizeF(340f, 170f)).map { size ->
            DayPhase.values().map { phase -> drawWidget(size, Scene(phase, 0.5f, 0.38, false, Weather.RAIN, 7, celebration = true)) }
        })
        // Sun moving across the day sky
        sheet("sun-path", listOf(listOf(0f, 0.25f, 0.5f, 0.75f, 1f).map {
            drawWidget(SizeF(340f, 170f), Scene(DayPhase.DAY, it, 0.0, false, Weather.CLEAR, 3))
        }))
    }

    /**
     * Every quote must fit in two lines, uncut, with its author fully visible, on a narrow
     * 4x2 widget (300 x 130 dp, the smallest size that shows quotes).
     */
    @Test
    fun everyQuoteFitsOnTwoLines() {
        saveCouple()
        val size = SizeF(300f, 130f)
        val scene = Scene(DayPhase.EVENING, 0f, 0.0, false, Weather.CLEAR, 1)
        val problems = Quotes.all(context).mapNotNull { quote ->
            val root = layoutWidget(size, scene, quote)
            val text = root.findViewById<TextView>(R.id.quote)
            val author = root.findViewById<TextView>(R.id.quote_author)
            val lines = text.layout.lineCount
            val cut = text.layout.getEllipsisCount(lines - 1) > 0
            val content = author.parent as View
            val row = root.findViewById<View>(R.id.her_name).parent as android.view.ViewGroup
            val centre = row.getChildAt(1)
            when {
                cut || lines > 2 -> "cut off (${lines} lines): ${quote.text}"
                author.layout.getEllipsisCount(0) > 0 -> "author cut off: ${quote.author}"
                author.bottom > content.height - content.paddingBottom -> "author below the widget edge: ${quote.author}"
                centre.measuredHeight > row.height -> "count squeezed (${centre.measuredHeight} > ${row.height}px) by: ${quote.text}"
                else -> null
            }
        }
        assertEquals("Quotes that don't fit:\n" + problems.joinToString("\n"), emptyList<String>(), problems)

        // Sheet of the longest quotes, for a visual check
        val longest = Quotes.all(context).sortedByDescending { it.text.length }.take(6)
        sheet("quotes-longest", longest.chunked(2).map { row -> row.map { drawWidget(size, scene, it) } })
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
