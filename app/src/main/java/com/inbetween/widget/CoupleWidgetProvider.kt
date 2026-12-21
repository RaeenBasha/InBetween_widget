package com.inbetween.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import kotlin.math.min

class CoupleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        // Runs every 3 hours (updatePeriodMillis) and after a reboot.
        ids.forEach { manager.updateAppWidget(it, buildViews(context, manager, it)) }
        scheduleNextChange(context)
        if (WeatherStore.load(context).needsRefresh(System.currentTimeMillis())) {
            WeatherJobService.schedule(context)
        }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        // Resized: redraw so the layout and scenery fit the new size.
        manager.updateAppWidget(id, buildViews(context, manager, id))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> updateAll(context)
            ACTION_REFRESH -> refreshScenery(context)
        }
    }

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(tickIntent(context))
    }

    companion object {
        const val ACTION_TICK = "com.inbetween.widget.SCENE_TICK"
        const val ACTION_REFRESH = "com.inbetween.widget.REFRESH_SCENERY"

        /** Widgets at least this tall (dp) get the large layout with a quote. */
        private const val LARGE_MIN_HEIGHT_DP = 130f

        /** Keeps bitmaps small enough to send to the launcher. */
        private const val MAX_BITMAP_WIDTH_PX = 640f

        /** Redraws every placed widget, e.g. after the couple's details change. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CoupleWidgetProvider::class.java))
            ids.forEach { manager.updateAppWidget(it, buildViews(context, manager, it)) }
            if (ids.isNotEmpty()) scheduleNextChange(context)
        }

        /** Redraws now with the current time, and fetches fresh weather when online. */
        fun refreshScenery(context: Context) {
            updateAll(context)
            WeatherJobService.schedule(context)
        }

        fun buildViews(context: Context, manager: AppWidgetManager, id: Int): RemoteViews {
            val sizes = widgetSizes(manager.getAppWidgetOptions(id))
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sizes.size > 1) {
                // Android 12+: the launcher picks the matching layout itself, e.g. on rotation.
                RemoteViews(sizes.associateWith { buildViews(context, it) })
            } else {
                buildViews(context, sizes.first())
            }
        }

        /** Builds the widget for one size in dp. */
        fun buildViews(
            context: Context,
            size: SizeF,
            scene: Scene = SceneClock.current(context),
            quote: Quote = Quotes.current(context),
        ): RemoteViews {
            val large = size.height >= LARGE_MIN_HEIGHT_DP
            val views = RemoteViews(
                context.packageName,
                if (large) R.layout.widget_large else R.layout.widget_compact,
            )

            val couple = CoupleStore.load(context)
            val shown = if (couple?.isAnniversary() == true) scene.copy(celebration = true) else scene

            val density = context.resources.displayMetrics.density
            val pxPerDp = min(density, MAX_BITMAP_WIDTH_PX / size.width)
            views.setImageViewBitmap(
                R.id.scene,
                SceneRenderer.render(size.width, size.height, pxPerDp, shown),
            )
            views.setInt(R.id.scene, "setImageAlpha", AppearanceStore.imageAlpha(AppearanceStore.transparency(context)))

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
                views.setTextViewText(R.id.years, p.years.toString())
                views.setTextViewText(R.id.months, p.months.toString())
                views.setTextViewText(R.id.days, p.days.toString())
                views.setTextViewText(R.id.years_label, res.getQuantityString(R.plurals.unit_years, p.years))
                views.setTextViewText(R.id.months_label, res.getQuantityString(R.plurals.unit_months, p.months))
                views.setTextViewText(R.id.days_label, res.getQuantityString(R.plurals.unit_days, p.days))
                if (large) {
                    views.setTextViewText(R.id.caption, context.getString(couple.type.captionRes))
                    views.setTextViewText(R.id.quote, quote.display)
                    views.setTextViewText(R.id.quote_author, context.getString(R.string.quote_author, quote.author))
                }
            }

            views.setOnClickPendingIntent(
                R.id.root,
                PendingIntent.getActivity(
                    context, 0,
                    Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            views.setOnClickPendingIntent(
                R.id.refresh,
                PendingIntent.getBroadcast(
                    context, 2,
                    Intent(context, CoupleWidgetProvider::class.java).setAction(ACTION_REFRESH),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            return views
        }

        /** The sizes (dp) the launcher may show this widget at, portrait first. */
        private fun widgetSizes(options: Bundle): List<SizeF> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                if (!sizes.isNullOrEmpty()) return sizes.distinct().take(4)
            }
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
            if (minW <= 0 || maxH <= 0) return listOf(SizeF(300f, 80f)) // a 4x1 widget
            return listOf(SizeF(minW.toFloat(), maxH.toFloat()), SizeF(maxW.toFloat(), minH.toFloat())).distinct()
        }

        private fun tickIntent(context: Context): PendingIntent =
            PendingIntent.getBroadcast(
                context, 1,
                Intent(context, CoupleWidgetProvider::class.java).setAction(ACTION_TICK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        /**
         * Redraws at the next sunrise, midday, sunset, nightfall, noon or midnight. The alarm
         * does not wake the phone: it waits until the screen is next on, so it costs no battery.
         */
        private fun scheduleNextChange(context: Context) {
            val at = SceneClock.nextChange(context).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java)
                .set(AlarmManager.RTC, at, tickIntent(context))
        }
    }
}
