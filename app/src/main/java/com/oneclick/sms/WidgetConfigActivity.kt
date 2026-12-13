package com.oneclick.sms

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.oneclick.sms.databinding.ActivityWidgetConfigBinding

/**
 * Экран выбора кнопки при добавлении виджета на главный экран.
 * Выбор запоминается для конкретного экземпляра виджета.
 */
class WidgetConfigActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWidgetConfigBinding
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        binding = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val settings = AppSettings(this)
        val buttons = listOf(binding.btnSlot1, binding.btnSlot2, binding.btnSlot3)
        buttons.forEachIndexed { index, button ->
            val item = settings.button(index)
            button.text = if (item.phone.isBlank()) {
                getString(R.string.widget_config_slot_empty, index + 1)
            } else {
                getString(R.string.widget_config_slot, index + 1, item.phone)
            }
            button.setOnClickListener { choose(index) }
        }

        binding.btnCancel.setOnClickListener { finish() }
    }

    private fun choose(slot: Int) {
        AppSettings(this).setWidgetSlot(appWidgetId, slot)
        SmsWidgetProvider.updateWidgetById(this, appWidgetId)
        setResult(
            RESULT_OK,
            Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        )
        finish()
    }
}
