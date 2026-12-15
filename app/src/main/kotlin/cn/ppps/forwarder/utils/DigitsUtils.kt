package cn.ppps.forwarder.utils

/**
 * Normalizes Persian (۰-۹) and Arabic-Indic (٠-٩) digits typed by the user to ASCII digits before
 * validation/parsing/sending, while keeping the original number format untouched.
 */
object DigitsUtils {

    fun toAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val ascii = when (ch) {
                in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                else -> ch
            }
            sb.append(ascii)
        }
        return sb.toString()
    }

    fun parseIntOrNull(input: String): Int? = toAsciiDigits(input.trim()).toIntOrNull()

    fun parseLongOrNull(input: String): Long? = toAsciiDigits(input.trim()).toLongOrNull()

    fun parseDoubleOrNull(input: String): Double? = toAsciiDigits(input.trim()).toDoubleOrNull()
}
