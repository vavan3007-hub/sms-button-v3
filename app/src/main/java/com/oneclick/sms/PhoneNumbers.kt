package com.oneclick.sms

/**
 * Приведение номера к формату +7XXXXXXXXXX (для российских номеров)
 * и простая проверка корректности.
 */
object PhoneNumbers {

    private val stripRegex = Regex("[^0-9+]")

    /**
     * Убирает пробелы, дефисы, скобки. Оставляет только цифры и ведущий «+».
     * Номер вида 8 999 123-45-67 превращается в +79991234567.
     */
    fun normalize(raw: String): String {
        var value = raw.trim().replace(stripRegex, "")
        if (value.startsWith("+")) {
            value = "+" + value.substring(1).replace("+", "")
        } else {
            value = value.replace("+", "")
        }
        if (value.length == 11 && value.startsWith("8")) {
            value = "+7" + value.substring(1)
        }
        return value
    }

    fun isValid(normalized: String): Boolean {
        if (normalized.isEmpty()) return false
        val digits = normalized.count { it.isDigit() }
        if (normalized.startsWith("+")) {
            return digits in 6..15 && digits == normalized.length - 1
        }
        return digits in 6..15 && digits == normalized.length
    }
}
