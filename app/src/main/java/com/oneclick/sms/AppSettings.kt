package com.oneclick.sms

import android.content.Context
import android.content.SharedPreferences

/**
 * Одна кнопка: номер получателя и текст сообщения.
 */
data class SmsButton(
    val phone: String,
    val message: String
)

/**
 * Настройки приложения: до трёх кнопок, привязка виджетов к кнопкам,
 * режим подтверждения. Всё хранится только на устройстве.
 */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrateLegacy()
    }

    /** Кнопка, выбранная в приложении; новые виджеты привязываются к ней. */
    var selectedSlot: Int
        get() = prefs.getInt(KEY_SELECTED_SLOT, 0).coerceIn(0, BUTTON_COUNT - 1)
        set(value) {
            prefs.edit().putInt(KEY_SELECTED_SLOT, value.coerceIn(0, BUTTON_COUNT - 1)).apply()
        }

    /** Показывать окно подтверждения перед отправкой. */
    var confirmBeforeSend: Boolean
        get() = prefs.getBoolean(KEY_CONFIRM, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CONFIRM, value).apply()
        }

    fun button(slot: Int): SmsButton = SmsButton(
        phone = prefs.getString(phoneKey(slot), "").orEmpty(),
        message = prefs.getString(messageKey(slot), "").orEmpty()
    )

    fun saveButton(slot: Int, phone: String, message: String) {
        prefs.edit()
            .putString(phoneKey(slot), phone)
            .putString(messageKey(slot), message)
            .apply()
    }

    fun isConfigured(slot: Int): Boolean = button(slot).let {
        it.phone.isNotBlank() && it.message.isNotBlank()
    }

    /**
     * К какому слоту привязан виджет. Если привязки ещё нет (виджет добавлен
     * кнопкой «Добавить виджет», без экрана выбора), берётся выбранная кнопка
     * и запоминается.
     */
    fun slotForWidget(appWidgetId: Int): Int {
        val stored = prefs.getInt(widgetKey(appWidgetId), -1)
        if (stored in 0 until BUTTON_COUNT) return stored
        val slot = selectedSlot
        prefs.edit().putInt(widgetKey(appWidgetId), slot).apply()
        return slot
    }

    fun setWidgetSlot(appWidgetId: Int, slot: Int) {
        prefs.edit().putInt(widgetKey(appWidgetId), slot.coerceIn(0, BUTTON_COUNT - 1)).apply()
    }

    fun removeWidget(appWidgetId: Int) {
        prefs.edit().remove(widgetKey(appWidgetId)).apply()
    }

    private fun phoneKey(slot: Int) = "phone_$slot"
    private fun messageKey(slot: Int) = "message_$slot"
    private fun widgetKey(appWidgetId: Int) = "widget_slot_$appWidgetId"

    /** Переносит настройки старой версии (один номер, один текст, имя клиента). */
    private fun migrateLegacy() {
        if (prefs.contains(KEY_LEGACY_PHONE) && !prefs.contains(phoneKey(0))) {
            prefs.edit()
                .putString(phoneKey(0), prefs.getString(KEY_LEGACY_PHONE, ""))
                .putString(messageKey(0), prefs.getString(KEY_LEGACY_MESSAGE, DEFAULT_MESSAGE))
                .apply()
        }
        prefs.edit().remove(KEY_LEGACY_CLIENT).apply()
    }

    companion object {
        private const val PREFS_NAME = "sms_button_settings"
        private const val KEY_SELECTED_SLOT = "selected_slot"
        private const val KEY_CONFIRM = "confirm_before_send"
        private const val KEY_LEGACY_PHONE = "phone"
        private const val KEY_LEGACY_MESSAGE = "message"
        private const val KEY_LEGACY_CLIENT = "client_name"

        const val BUTTON_COUNT = 3
        const val EXTRA_SLOT = "com.oneclick.sms.extra.SLOT"
        const val DEFAULT_MESSAGE =
            "Здравствуйте! Это сообщение отправлено с помощью приложения «SMS-кнопка»."
    }
}
