package com.oneclick.sms

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.oneclick.sms.databinding.ActivityConfirmBinding

/**
 * Окно подтверждения (или сразу действие, если подтверждение выключено).
 *
 * Если разрешение SEND_SMS выдано — SMS отправляется из приложения.
 * Если нет — открывается стандартное приложение «Сообщения» с готовым
 * номером и текстом, пользователю остаётся нажать «Отправить» там.
 */
class ConfirmSendActivity : AppCompatActivity() {

    private lateinit var binding: ActivityConfirmBinding
    private lateinit var button: SmsButton
    private var slot = 0
    private var sending = false
    private var uiReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val settings = AppSettings(this)
        slot = intent.getIntExtra(AppSettings.EXTRA_SLOT, settings.selectedSlot)
            .coerceIn(0, AppSettings.BUTTON_COUNT - 1)
        button = settings.button(slot)

        if (!settings.isConfigured(slot)) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra(AppSettings.EXTRA_SLOT, slot)
            )
            finish()
            return
        }

        // Подтверждение выключено: сразу отправляем или открываем «Сообщения».
        if (!settings.confirmBeforeSend) {
            performAction()
            return
        }

        binding = ActivityConfirmBinding.inflate(layoutInflater)
        setContentView(binding.root)
        uiReady = true
        render()

        binding.btnSend.setOnClickListener { performAction() }
        binding.btnCancel.setOnClickListener { finish() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!uiReady || sending) return

        val settings = AppSettings(this)
        val newSlot = intent.getIntExtra(AppSettings.EXTRA_SLOT, settings.selectedSlot)
            .coerceIn(0, AppSettings.BUTTON_COUNT - 1)
        if (newSlot == slot) return

        if (!settings.isConfigured(newSlot)) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .putExtra(AppSettings.EXTRA_SLOT, newSlot)
            )
            finish()
            return
        }

        slot = newSlot
        button = settings.button(newSlot)
        render()
    }

    private fun render() {
        binding.tvPhone.text = button.phone
        binding.tvMessage.text = button.message
        binding.tvParts.text = getString(
            R.string.parts_info,
            SmsSender.countParts(this, button.message),
            button.message.length
        )

        val granted = SmsSender.isPermissionGranted(this)
        binding.tvHint.setText(
            if (granted) R.string.dialog_hint_send else R.string.dialog_hint_open
        )
        binding.btnSend.setText(
            if (granted) R.string.btn_send else R.string.btn_open_messages
        )
    }

    private fun performAction() {
        if (SmsSender.isPermissionGranted(this)) {
            sendSms()
        } else {
            openMessages()
        }
    }

    private fun sendSms() {
        if (sending) return
        sending = true
        if (uiReady) setBusy(true)

        try {
            SmsSender.send(this, button.phone, button.message)
            Toast.makeText(
                this,
                getString(R.string.sent_to, button.phone),
                Toast.LENGTH_LONG
            ).show()
            finish()
        } catch (t: Throwable) {
            sending = false
            if (uiReady) {
                setBusy(false)
                showSendFailed(t)
            } else {
                Toast.makeText(
                    this,
                    getString(R.string.send_failed_message),
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    private fun openMessages() {
        try {
            SmsComposer.open(this, button.phone, button.message)
            finish()
        } catch (t: Throwable) {
            Toast.makeText(this, R.string.sms_app_not_found, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    private fun setBusy(busy: Boolean) {
        binding.btnSend.isEnabled = !busy
        binding.btnCancel.isEnabled = !busy
        binding.btnSend.setText(if (busy) R.string.sending else R.string.btn_send)
    }

    private fun showSendFailed(t: Throwable) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.send_failed_title)
            .setMessage(t.localizedMessage ?: getString(R.string.send_failed_message))
            .setPositiveButton(R.string.btn_open_messages) { _, _ -> openMessages() }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }
}
