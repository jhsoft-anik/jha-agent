package com.jhsoft.jha.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.jhsoft.jha.R
import com.jhsoft.jha.ui.MainActivity

/**
 * Robot home-screen widget: the launcher robot face lives on any launcher's
 * home screen. Tapping the robot (or Talk) opens the in-app voice call via
 * MainActivity's one-shot EXTRA_OPEN_VOICE_CALL; Chat opens the chat page.
 * The widget only launches activities, so it also revives a stopped app
 * process. System update broadcasts only; no state kept here.
 */
class JuniorRobotWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_junior_robot)
            val voice = openApp(context, requestCode = 7912, voice = true)
            views.setOnClickPendingIntent(R.id.widget_robot_root, voice)
            views.setOnClickPendingIntent(R.id.widget_robot_face, voice)
            views.setOnClickPendingIntent(R.id.widget_robot_talk, voice)
            views.setOnClickPendingIntent(
                R.id.widget_robot_chat,
                openApp(context, requestCode = 7913, voice = false),
            )
            manager.updateAppWidget(id, views)
        }
    }

    private fun openApp(context: Context, requestCode: Int, voice: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .apply { if (voice) putExtra(MainActivity.EXTRA_OPEN_VOICE_CALL, true) }
        return PendingIntent.getActivity(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
