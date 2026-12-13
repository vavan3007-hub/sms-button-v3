package com.oneclick.sms

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

/**
 * Виджет размером с иконку. Каждый экземпляр привязан к одной из трёх кнопок
 * и по нажатию открывает окно подтверждения, а не отправляет SMS сразу.
 */
class SmsWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val settings = AppSettings(context)
        appWidgetIds.forEach { widgetId -> settings.removeWidget(widgetId) }
    }

    companion object {

        private const val ACTION_OPEN_APP = "com.oneclick.sms.action.OPEN_APP"
        private const val ACTION_CONFIRM = "com.oneclick.sms.action.CONFIRM"

        private val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(
                ComponentName(context, SmsWidgetProvider::class.java)
            )
            ids.forEach { widgetId -> updateWidget(context, manager, widgetId) }
        }

        fun updateWidgetById(context: Context, appWidgetId: Int) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            updateWidget(context, manager, appWidgetId)
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ) {
            val settings = AppSettings(context)
            val slot = settings.slotForWidget(widgetId)
            val button = settings.button(slot)
            val configured = button.phone.isNotBlank() && button.message.isNotBlank()

            val views = RemoteViews(context.packageName, R.layout.widget_sms)
            views.setTextViewText(
                R.id.widget_label,
                context.getString(R.string.widget_label_format, slot + 1)
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_APP
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AppSettings.EXTRA_SLOT, slot)
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context, widgetId, openAppIntent, flags
            )

            val confirmIntent = Intent(context, ConfirmSendActivity::class.java).apply {
                action = ACTION_CONFIRM
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(AppSettings.EXTRA_SLOT, slot)
            }
            val confirmPendingIntent = PendingIntent.getActivity(
                context, widgetId, confirmIntent, flags
            )

            views.setOnClickPendingIntent(
                R.id.widget_root,
                if (configured) confirmPendingIntent else openAppPendingIntent
            )
            views.setViewVisibility(
                R.id.widget_badge,
                if (configured) View.GONE else View.VISIBLE
            )

            if (configured) {
                views.setContentDescription(
                    R.id.widget_root,
                    context.getString(R.string.widget_content_description, button.phone)
                )
            } else {
                views.setContentDescription(
                    R.id.widget_root,
                    context.getString(R.string.widget_not_configured_title)
                )
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
