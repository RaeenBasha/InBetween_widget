package com.inbetween.widget

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.SizeF
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.cos
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var herName: EditText
    private lateinit var hisName: EditText
    private lateinit var dateButton: Button
    private lateinit var typeGroup: RadioGroup
    private lateinit var preview: TextView
    private lateinit var weatherToggle: CheckBox
    private lateinit var sceneryStatus: TextView
    private lateinit var transparencyLabel: TextView

    private var startDate: LocalDate? = null
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        herName = findViewById(R.id.her_name_input)
        hisName = findViewById(R.id.his_name_input)
        dateButton = findViewById(R.id.date_button)
        typeGroup = findViewById(R.id.type_group)
        preview = findViewById(R.id.preview)
        weatherToggle = findViewById(R.id.weather_toggle)
        sceneryStatus = findViewById(R.id.scenery_status)
        transparencyLabel = findViewById(R.id.transparency_label)

        // Opened by the launcher while placing a widget: cancel unless the user saves.
        widgetId = intent?.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_CANCELED, resultIntent())
        }

        CoupleStore.load(this)?.let { c ->
            herName.setText(c.herName)
            hisName.setText(c.hisName)
            startDate = c.startDate
            typeGroup.check(
                when (c.type) {
                    RelationshipType.DATING -> R.id.type_dating
                    RelationshipType.ENGAGED -> R.id.type_engaged
                    RelationshipType.MARRIED -> R.id.type_married
                },
            )
        }
        refreshDate()

        dateButton.setOnClickListener { pickDate() }
        findViewById<Button>(R.id.save_button).setOnClickListener { save() }

        setUpTransparency()
        weatherToggle.isChecked = WeatherStore.load(this).enabled && hasLocationPermission()
        weatherToggle.setOnCheckedChangeListener { _, checked -> onWeatherToggled(checked) }
        findViewById<Button>(R.id.refresh_scenery).setOnClickListener {
            CoupleWidgetProvider.refreshScenery(this)
            renderPreviews()
            // The weather arrives a few seconds later when online.
            handler.postDelayed({ renderPreviews() }, 6_000)
            toast(R.string.scenery_refreshing)
        }
    }

    override fun onResume() {
        super.onResume()
        if (weatherToggle.isChecked) updateLocation()
        renderPreviews()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // region Couple details

    private fun pickDate() {
        val initial = startDate ?: LocalDate.now()
        DatePickerDialog(
            this,
            { _, y, m, d ->
                startDate = LocalDate.of(y, m + 1, d)
                refreshDate()
            },
            initial.year, initial.monthValue - 1, initial.dayOfMonth,
        ).apply {
            datePicker.maxDate = LocalDate.now().plusDays(1)
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1
        }.show()
    }

    private fun refreshDate() {
        val date = startDate
        if (date == null) {
            dateButton.setText(R.string.pick_date)
            preview.text = ""
            return
        }
        dateButton.text = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
        val p = Couple("", "", date, RelationshipType.DATING).durationUntil()
        preview.text = listOf(
            resources.getQuantityString(R.plurals.years, p.years, p.years),
            resources.getQuantityString(R.plurals.months, p.months, p.months),
            resources.getQuantityString(R.plurals.days, p.days, p.days),
        ).joinToString(" · ")
    }

    private fun save() {
        val her = herName.text.toString().trim()
        val his = hisName.text.toString().trim()
        val date = startDate
        if (her.isEmpty() || his.isEmpty()) return toast(R.string.error_names)
        if (date == null) return toast(R.string.error_date)
        val type = when (typeGroup.checkedRadioButtonId) {
            R.id.type_engaged -> RelationshipType.ENGAGED
            R.id.type_married -> RelationshipType.MARRIED
            else -> RelationshipType.DATING
        }
        CoupleStore.save(this, Couple(her, his, date, type))
        CoupleWidgetProvider.updateAll(this)
        renderPreviews()
        toast(R.string.saved)

        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val manager = AppWidgetManager.getInstance(this)
            manager.updateAppWidget(widgetId, CoupleWidgetProvider.buildViews(this, manager, widgetId))
            setResult(RESULT_OK, resultIntent())
            finish()
        }
    }

    // endregion

    // region Scenery

    /** Shows both widget sizes exactly as the home screen will draw them. */
    private fun renderPreviews() {
        val widthDp = resources.displayMetrics.run { widthPixels / density } - 48f
        listOf(
            R.id.preview_compact to SizeF(widthDp, 84f),
            R.id.preview_large to SizeF(widthDp, 160f),
        ).forEach { (containerId, size) ->
            val container = findViewById<FrameLayout>(containerId)
            container.removeAllViews()
            val view = CoupleWidgetProvider.buildViews(this, size).apply(applicationContext, container)
            container.addView(view)
        }
        sceneryStatus.text = describeScenery()
    }

    private fun setUpTransparency() {
        val slider = findViewById<SeekBar>(R.id.transparency_slider)
        val current = AppearanceStore.transparency(this)
        slider.progress = current
        transparencyLabel.text = getString(R.string.transparency_label, current)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                transparencyLabel.text = getString(R.string.transparency_label, value)
                // Live preview without redrawing the scenery on every step
                val alpha = AppearanceStore.imageAlpha(value)
                listOf(R.id.preview_compact, R.id.preview_large).forEach { id ->
                    findViewById<FrameLayout>(id).findViewById<ImageView>(R.id.scene)?.imageAlpha = alpha
                }
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit

            override fun onStopTrackingTouch(bar: SeekBar) {
                AppearanceStore.setTransparency(this@MainActivity, bar.progress)
                CoupleWidgetProvider.updateAll(this@MainActivity)
            }
        })
    }

    private fun describeScenery(): String {
        val scene = SceneClock.current(this)
        val phase = resources.getStringArray(R.array.phase_names)[scene.phase.ordinal]
        val snap = WeatherStore.load(this)
        val parts = mutableListOf(phase)
        if (CoupleStore.load(this)?.isAnniversary() == true) parts += getString(R.string.anniversary_scenery)
        if (snap.enabled) parts += resources.getStringArray(R.array.weather_names)[scene.weather.ordinal]
        val lit = ((1 - cos(2 * Math.PI * scene.moonPhase)) / 2 * 100).roundToInt()
        parts += getString(R.string.moon_lit, lit)
        var text = getString(R.string.scenery_now, parts.joinToString(" · "))
        if (snap.enabled && snap.fetchedAt > 0) {
            val time = Instant.ofEpochMilli(snap.fetchedAt).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
            text += "\n" + getString(R.string.weather_updated, time)
        }
        return text
    }

    private fun onWeatherToggled(checked: Boolean) {
        if (!checked) {
            WeatherStore.setEnabled(this, false)
            CoupleWidgetProvider.updateAll(this)
            renderPreviews()
            return
        }
        if (hasLocationPermission()) {
            enableWeather()
        } else {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), REQUEST_LOCATION)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_LOCATION) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            enableWeather()
        } else {
            weatherToggle.isChecked = false
            toast(R.string.location_denied)
        }
    }

    private fun enableWeather() {
        WeatherStore.setEnabled(this, true)
        updateLocation()
    }

    private fun hasLocationPermission() =
        checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Saves the phone's approximate location while the app is open, so the widget never needs
     * background location access. Uses a recent cached fix when there is one.
     */
    @Suppress("MissingPermission")
    private fun updateLocation() {
        if (!hasLocationPermission()) return
        val lm = getSystemService(LocationManager::class.java)
        val providers = lm.getProviders(true)
        val last = providers
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 6 * WeatherSnapshot.HOUR) {
            onLocation(last)
            return
        }
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { it in providers }
        if (provider == null) {
            if (last != null) onLocation(last) else toast(R.string.location_unavailable)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lm.getCurrentLocation(provider, null, mainExecutor) { loc -> (loc ?: last)?.let(::onLocation) }
        } else {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(location: Location) = onLocation(location)
                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit
            }, Looper.getMainLooper())
        }
    }

    private fun onLocation(location: Location) {
        if (isDestroyed) return
        val before = WeatherStore.load(this)
        WeatherStore.saveLocation(this, location.latitude, location.longitude)
        if (before.lat == null || before.needsRefresh(System.currentTimeMillis())) {
            WeatherJobService.schedule(this)
            handler.postDelayed({ renderPreviews() }, 6_000)
        }
        renderPreviews()
    }

    // endregion

    private fun resultIntent() =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    private companion object {
        const val REQUEST_LOCATION = 7
    }
}
