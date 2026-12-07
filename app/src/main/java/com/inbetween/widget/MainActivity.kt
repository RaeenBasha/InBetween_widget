package com.inbetween.widget

import android.app.Activity
import android.app.DatePickerDialog
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

class MainActivity : Activity() {

    private lateinit var herName: EditText
    private lateinit var hisName: EditText
    private lateinit var dateButton: Button
    private lateinit var typeGroup: RadioGroup
    private lateinit var preview: TextView

    private var startDate: LocalDate? = null
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        herName = findViewById(R.id.her_name_input)
        hisName = findViewById(R.id.his_name_input)
        dateButton = findViewById(R.id.date_button)
        typeGroup = findViewById(R.id.type_group)
        preview = findViewById(R.id.preview)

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
    }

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
        when {
            her.isEmpty() || his.isEmpty() -> return toast(R.string.error_names)
            date == null -> return toast(R.string.error_date)
        }
        val type = when (typeGroup.checkedRadioButtonId) {
            R.id.type_engaged -> RelationshipType.ENGAGED
            R.id.type_married -> RelationshipType.MARRIED
            else -> RelationshipType.DATING
        }
        CoupleStore.save(this, Couple(her, his, date!!, type))
        CoupleWidgetProvider.updateAll(this)
        toast(R.string.saved)

        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            AppWidgetManager.getInstance(this)
                .updateAppWidget(widgetId, CoupleWidgetProvider.buildViews(this))
            setResult(RESULT_OK, resultIntent())
            finish()
        }
    }

    private fun resultIntent() =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
}
