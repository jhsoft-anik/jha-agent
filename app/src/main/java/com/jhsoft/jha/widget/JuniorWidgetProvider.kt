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
 * 桌面小部件:点「Chat」回主界面对话页,点「Voice」直接开应用内语音通话(走主界面已有的
 * [MainActivity.EXTRA_OPEN_VOICE_CALL] 一次性信号)。系统发送更新广播,本身不存状态。
 */
class JuniorWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_junior)
            views.setOnClickPendingIntent(R.id.widget_chat, openApp(context, requestCode = 7910, voice = false))
            views.setOnClickPendingIntent(R.id.widget_voice, openApp(context, requestCode = 7911, voice = true))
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
