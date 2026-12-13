package com.oneclick.sms

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.oneclick.sms.databinding.ActivityMainBinding

/**
 * Главный экран: до трёх кнопок (номер + текст), выбор активной кнопки,
 * разрешение на SMS и добавление виджета.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var settings: AppSettings
    private var currentSlot = 0
    private var suppressSlotCallback = false

    private val requestSmsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            updatePermissionState()
            if (granted) {
                toast(getString(R.string.permission_granted))
            } else {
                toast(getString(R.string.permission_denied))
                showPermissionSettingsDialog()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        settings = AppSettings(this)

        currentSlot = intent.getIntExtra(AppSettings.EXTRA_SLOT, settings.selectedSlot)
            .coerceIn(0, AppSettings.BUTTON_COUNT - 1)
        settings.selectedSlot = currentSlot

        selectSlotButton(currentSlot)

        binding.groupSlots.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppressSlotCallback) return@addOnButtonCheckedListener
            val slot = when (checkedId) {
                R.id.btnSlot2 -> 1
                R.id.btnSlot3 -> 2
                else -> 0
            }
            if (slot != currentSlot) {
                saveSlotSilently()
                currentSlot = slot
                settings.selectedSlot = slot
                loadSlot()
                updateSlotButtons()
            }
        }

        binding.etMessage.doAfterTextChanged { updateCounter() }
        binding.btnSave.setOnClickListener { saveSlot(showToast = true) }
        binding.btnTest.setOnClickListener {
            if (saveSlot(showToast = false)) openConfirm()
        }
        binding.btnGrant.setOnClickListener { requestPermission() }
        binding.btnOpenAppSettings.setOnClickListener { openAppSettings() }
        binding.btnPinWidget.setOnClickListener { pinWidget() }

        binding.switchConfirm.isChecked = settings.confirmBeforeSend
        binding.switchConfirm.setOnCheckedChangeListener { _, checked ->
            settings.confirmBeforeSend = checked
        }

        loadSlot()
        updateSlotButtons()
        updatePermissionState()
    }

    override fun onResume() {
        super.onResume()
        updatePermissionState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val slot = intent.getIntExtra(AppSettings.EXTRA_SLOT, settings.selectedSlot)
            .coerceIn(0, AppSettings.BUTTON_COUNT - 1)
        if (slot == currentSlot) return
        saveSlotSilently()
        currentSlot = slot
        settings.selectedSlot = slot
        selectSlotButton(slot)
        loadSlot()
        updateSlotButtons()
    }

    private fun selectSlotButton(slot: Int) {
        suppressSlotCallback = true
        when (slot) {
            1 -> binding.btnSlot2.isChecked = true
            2 -> binding.btnSlot3.isChecked = true
            else -> binding.btnSlot1.isChecked = true
        }
        suppressSlotCallback = false
    }

    private fun loadSlot() {
        val button = settings.button(currentSlot)
        binding.tvSlotTitle.text = getString(R.string.slot_title_format, currentSlot + 1)
        binding.etPhone.setText(button.phone)
        binding.etMessage.setText(button.message.ifBlank { AppSettings.DEFAULT_MESSAGE })
        binding.tilPhone.error = null
        binding.tilMessage.error = null
        updateCounter()
    }

    private fun updateSlotButtons() {
        val buttons = listOf(binding.btnSlot1, binding.btnSlot2, binding.btnSlot3)
        buttons.forEachIndexed { index, button ->
            button.text = if (settings.isConfigured(index)) {
                getString(R.string.slot_button_configured, index + 1)
            } else {
                (index + 1).toString()
            }
        }
    }

    private fun updateCounter() {
        val text = binding.etMessage.text?.toString().orEmpty()
        val parts = SmsSender.countParts(this, text)
        binding.tvCounter.text = getString(R.string.counter_format, text.length, parts)
    }

    private fun updatePermissionState() {
        val granted = SmsSender.isPermissionGranted(this)
        binding.tvPermissionStatus.setText(
            if (granted) R.string.permission_granted_status else R.string.permission_denied_status
        )
        binding.btnGrant.isEnabled = !granted
        binding.btnGrant.setText(
            if (granted) R.string.permission_ok_button else R.string.btn_grant
        )
    }

    /**
     * Сохраняет текущую кнопку. Если данные неполные и [showToast] = false,
     * просто ничего не делает (используется при переключении кнопок).
     */
    private fun saveSlot(showToast: Boolean): Boolean {
        val phone = PhoneNumbers.normalize(binding.etPhone.text?.toString().orEmpty())
        val message = binding.etMessage.text?.toString()?.trim().orEmpty()

        var valid = true
        if (PhoneNumbers.isValid(phone)) {
            binding.tilPhone.error = null
        } else {
            binding.tilPhone.error = getString(R.string.error_phone)
            valid = false
        }

        when {
            message.isEmpty() -> {
                binding.tilMessage.error = getString(R.string.error_message)
                valid = false
            }
            message.length > MAX_MESSAGE_LENGTH -> {
                binding.tilMessage.error =
                    getString(R.string.error_message_too_long, MAX_MESSAGE_LENGTH)
                valid = false
            }
            else -> binding.tilMessage.error = null
        }

        if (!valid) return false

        settings.saveButton(currentSlot, phone, message)
        if (binding.etPhone.text?.toString() != phone) {
            binding.etPhone.setText(phone)
        }
        updateCounter()
        updateSlotButtons()
        SmsWidgetProvider.updateAll(this)
        if (showToast) {
            toast(getString(R.string.saved_format, currentSlot + 1))
        }
        return true
    }

    private fun saveSlotSilently() {
        val phone = PhoneNumbers.normalize(binding.etPhone.text?.toString().orEmpty())
        val message = binding.etMessage.text?.toString()?.trim().orEmpty()
        if (PhoneNumbers.isValid(phone) &&
            message.isNotEmpty() &&
            message.length <= MAX_MESSAGE_LENGTH
        ) {
            settings.saveButton(currentSlot, phone, message)
            SmsWidgetProvider.updateAll(this)
        }
    }

    private fun openConfirm() {
        startActivity(
            Intent(this, ConfirmSendActivity::class.java)
                .putExtra(AppSettings.EXTRA_SLOT, currentSlot)
        )
    }

    private fun requestPermission() {
        if (SmsSender.isPermissionGranted(this)) {
            toast(getString(R.string.permission_granted))
            return
        }
        if (shouldShowRequestPermissionRationale(Manifest.permission.SEND_SMS)) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.permission_rationale_title)
                .setMessage(R.string.permission_rationale_message)
                .setPositiveButton(R.string.btn_allow) { _, _ ->
                    requestSmsPermission.launch(Manifest.permission.SEND_SMS)
                }
                .setNegativeButton(R.string.btn_cancel, null)
                .show()
        } else {
            requestSmsPermission.launch(Manifest.permission.SEND_SMS)
        }
    }

    private fun showPermissionSettingsDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.permission_settings_title)
            .setMessage(R.string.permission_settings_message)
            .setPositiveButton(R.string.btn_open_app_settings) { _, _ -> openAppSettings() }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        runCatching { startActivity(intent) }
    }

    private fun pinWidget() {
        settings.selectedSlot = currentSlot
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(AppWidgetManager::class.java)
            if (manager != null && manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(
                    ComponentName(this, SmsWidgetProvider::class.java),
                    null,
                    null
                )
                toast(getString(R.string.widget_pin_requested))
                return
            }
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.widget_pin_dialog_title)
            .setMessage(R.string.widget_pin_manual)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val MAX_MESSAGE_LENGTH = 500
    }
}
