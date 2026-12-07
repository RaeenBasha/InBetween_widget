package com.inbetween.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.ZoneId

class CoupleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, buildViews(context)) }
        scheduleMidnightUpdate(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_MIDNIGHT, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                updateAll(context)
        }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(midnightIntent(context))
    }

    companion object {
        const val ACTION_MIDNIGHT = "com.inbetween.widget.MIDNIGHT_TICK"

        /** Redraws every placed widget, e.g. after the couple's details change. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CoupleWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { manager.updateAppWidget(it, views) }
            scheduleMidnightUpdate(context)
        }

        fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_couple)
            val couple = CoupleStore.load(context)

            if (couple == null) {
                views.setViewVisibility(R.id.content, View.GONE)
                views.setViewVisibility(R.id.empty, View.VISIBLE)
            } else {
                val res = context.resources
                val p = couple.durationUntil()
                views.setViewVisibility(R.id.content, View.VISIBLE)
                views.setViewVisibility(R.id.empty, View.GONE)
                views.setTextViewText(R.id.her_name, couple.herName)
                views.setTextViewText(R.id.his_name, couple.hisName)
                views.setTextViewText(R.id.years, res.getQuantityString(R.plurals.years, p.years, p.years))
                views.setTextViewText(R.id.months, res.getQuantityString(R.plurals.months, p.months, p.months))
                views.setTextViewText(R.id.days, res.getQuantityString(R.plurals.days, p.days, p.days))
                views.setTextViewText(R.id.caption, context.getString(couple.type.captionRes))
            }

            val open = PendingIntent.getActivity(
                context, 0,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.root, open)
            return views
        }

        private fun midnightIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context, 1,
                Intent(context, CoupleWidgetProvider::class.java).setAction(ACTION_MIDNIGHT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        /** Wakes the widget shortly after the next local midnight so the day count rolls over. */
        private fun scheduleMidnightUpdate(context: Context) {
            val nextMidnight = LocalDate.now().plusDays(1)
                .atStartOfDay(ZoneId.systemDefault())
                .toInstant().toEpochMilli() + 60_000
            context.getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC, nextMidnight, midnightIntent(context))
        }
    }
}
