package com.oneclick.sms

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Открывает стандартное приложение «Сообщения» с уже заполненными номером
 * и текстом. Разрешение SEND_SMS при этом не нужно — отправку подтверждает
 * пользователь в самом приложении сообщений.
 */
object SmsComposer {

    fun open(context: Context, phone: String, message: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
            putExtra("sms_body", message)
        }
        addNewTaskIfNeeded(context, intent)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("sms:$phone")).apply {
                putExtra("sms_body", message)
                putExtra(Intent.EXTRA_TEXT, message)
            }
            addNewTaskIfNeeded(context, fallback)
            context.startActivity(fallback)
        }
    }

    private fun addNewTaskIfNeeded(context: Context, intent: Intent) {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
