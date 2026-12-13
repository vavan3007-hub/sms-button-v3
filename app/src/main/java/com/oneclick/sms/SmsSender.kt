package com.oneclick.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

/**
 * Отправка SMS через стандартный SmsManager.
 * Длинный текст автоматически разбивается на части (multipart).
 */
object SmsSender {

    fun isPermissionGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun countParts(context: Context, message: String): Int = try {
        smsManager(context).divideMessage(message).size.coerceAtLeast(1)
    } catch (t: Throwable) {
        if (message.length <= 70) 1 else (message.length + 66) / 67
    }

    fun send(context: Context, phone: String, message: String) {
        val manager = smsManager(context)
        val parts = manager.divideMessage(message)
        manager.sendMultipartTextMessage(phone, null, parts, null, null)
    }

    private fun smsManager(context: Context): SmsManager {
        val manager: SmsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }
        return manager ?: throw IllegalStateException("SmsManager недоступен на этом устройстве")
    }
}
