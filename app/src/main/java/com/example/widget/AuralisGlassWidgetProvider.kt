package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.audio.AuralisAudioEngine

/**
 * Real Android Home Screen Liquid Glass Music Widget wired directly to AuralisAudioEngine
 * for Play/Pause, Next, Previous, and One-Tap Liquid Reverb toggling.
 */
class AuralisGlassWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val engine = AuralisAudioEngine.getInstance(context)
        when (intent.action) {
            ACTION_TOGGLE_PLAY -> engine.togglePlayPause()
            ACTION_NEXT -> engine.nextTrack()
            ACTION_PREV -> engine.previousTrack()
            ACTION_TOGGLE_REVERB -> engine.toggleQuickReverbFromWidget()
        }
        syncAllWidgets(context)
    }

    companion object {
        const val ACTION_TOGGLE_PLAY = "com.example.widget.ACTION_TOGGLE_PLAY"
        const val ACTION_NEXT = "com.example.widget.ACTION_NEXT"
        const val ACTION_PREV = "com.example.widget.ACTION_PREV"
        const val ACTION_TOGGLE_REVERB = "com.example.widget.ACTION_TOGGLE_REVERB"

        fun syncAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, AuralisGlassWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val engine = AuralisAudioEngine.getInstance(context)
            val track = engine.currentTrack.value
            val playback = engine.playback.value
            val eq = engine.eqState.value
            val remix = engine.remixState.value

            val views = RemoteViews(context.packageName, R.layout.widget_liquid_glass_player)
            views.setTextViewText(R.id.widget_title, track?.title ?: "Midnight Glass")
            views.setTextViewText(R.id.widget_artist, track?.artist ?: "Auralis Studio")
            views.setImageViewResource(
                R.id.widget_cover,
                track?.coverResId ?: R.drawable.img_cover_midnight_1796547672439
            )

            val fxLabel = buildString {
                if (eq.enabled) append("EQ: ${eq.presetName}") else append("EQ Off")
                if (remix.hasActiveFx) {
                    append(" · ")
                    append(remix.remixTitle)
                }
            }
            views.setTextViewText(R.id.widget_dsp_badge, fxLabel)
            views.setTextViewText(
                R.id.widget_btn_play,
                if (playback.isPlaying) "⏸  Pause" else "▶  Play"
            )
            views.setTextViewText(
                R.id.widget_btn_reverb,
                if (remix.reverbMix > 0.08f && !remix.bypassDryCompare) "Reverb ON" else "Reverb"
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                100,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)
            views.setOnClickPendingIntent(R.id.widget_btn_play, broadcastIntent(context, ACTION_TOGGLE_PLAY, 101))
            views.setOnClickPendingIntent(R.id.widget_btn_next, broadcastIntent(context, ACTION_NEXT, 102))
            views.setOnClickPendingIntent(R.id.widget_btn_prev, broadcastIntent(context, ACTION_PREV, 103))
            views.setOnClickPendingIntent(R.id.widget_btn_reverb, broadcastIntent(context, ACTION_TOGGLE_REVERB, 104))

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun broadcastIntent(context: Context, action: String, reqCode: Int): PendingIntent {
            val intent = Intent(context, AuralisGlassWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
