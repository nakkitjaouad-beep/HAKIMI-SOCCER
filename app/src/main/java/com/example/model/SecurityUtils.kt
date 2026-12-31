package com.example.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SecurityUtils {

    private val scriptTagRegex = Regex("(?is)<script.*?>.*?</script>")
    private val styleTagRegex = Regex("(?is)<style.*?>.*?</style>")
    private val htmlTagRegex = Regex("<[^>]*>")
    private val jsProtocolRegex = Regex("(?i)javascript\\s*:")
    private val eventAttrRegex = Regex("(?i)\\bon\\w+\\s*=")
    private val controlCharsRegex = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")
    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val multiSpaceRegex = Regex("\\s+")

    /**
     * Protects all user-entered text against HTML/script injection while preserving
     * French accents and Arabic letters.
     */
    fun sanitizeInput(raw: String, maxLength: Int = 200): String {
        val cleaned = raw
            .replace(scriptTagRegex, "")
            .replace(styleTagRegex, "")
            .replace(htmlTagRegex, "")
            .replace(jsProtocolRegex, "")
            .replace(eventAttrRegex, "")
            .replace("<", "")
            .replace(">", "")
            .replace(controlCharsRegex, "")
            .replace(multiSpaceRegex, " ")
            .trim()
        return if (cleaned.length > maxLength) cleaned.substring(0, maxLength).trim() else cleaned
    }

    /**
     * Escapes text specifically for safe HTML rendering if ever needed.
     */
    fun escapeHtml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    /**
     * Protects CSV cells against Excel formula injection (=, +, -, @, tab, CR)
     * and formats safely for semicolon-delimited Excel CSV.
     */
    fun escapeCsvCell(raw: String): String {
        val safe = raw.replace("\r", " ").replace("\n", " ").trim()
        val formulaSafe = if (safe.isNotEmpty() && safe[0] in listOf('=', '+', '-', '@', '\t')) {
            "'$safe"
        } else {
            safe
        }
        val escaped = formulaSafe.replace("\"", "\"\"")
        return if (escaped.contains(';') || escaped.contains('"')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }

    /**
     * Accent-insensitive, case-insensitive normalization for French search.
     */
    fun normalizeForSearch(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
        return decomposed
            .replace(combiningMarksRegex, "")
            .lowercase(Locale.FRENCH)
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    /**
     * Extracts numeric matricule number from values like "HS0001", "hs1", "0001", or "1".
     */
    fun parseMatriculeNumber(raw: String): Int? {
        val cleaned = raw.trim().uppercase(Locale.ROOT)
            .removePrefix("HS")
            .trim()
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() }) return null
        return cleaned.toIntOrNull()
    }

    fun formatMatricule(number: Int): String {
        return "HS" + number.coerceAtLeast(1).toString().padStart(4, '0')
    }

    /**
     * Checks if a member matches a search query by name (accent-insensitive) or
     * matricule ("HS0001", "hs1", "1", etc.).
     */
    fun matchesMemberQuery(query: String, fullName: String, matricule: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true

        val normalizedQuery = normalizeForSearch(trimmed)
        val normalizedName = normalizeForSearch(fullName)
        if (normalizedName.contains(normalizedQuery)) return true

        val normalizedMatricule = normalizeForSearch(matricule)
        if (normalizedMatricule.contains(normalizedQuery)) return true

        val queryNum = parseMatriculeNumber(trimmed)
        val memberNum = parseMatriculeNumber(matricule)
        if (queryNum != null && memberNum != null && queryNum == memberNum) {
            return true
        }
        return false
    }

    /**
     * Formats currency amounts in Moroccan Dirhams (DH), e.g., "1 250 DH" or "125,50 DH".
     */
    fun formatDh(amount: Double): String {
        val symbols = DecimalFormatSymbols(Locale.FRANCE).apply {
            groupingSeparator = ' '
            decimalSeparator = ','
        }
        val rounded = Math.round(amount * 100.0) / 100.0
        val isWhole = Math.abs(rounded - Math.round(rounded).toDouble()) < 0.001
        val pattern = if (isWhole) "#,##0" else "#,##0.##"
        return "${DecimalFormat(pattern, symbols).format(rounded)} DH"
    }

    fun formatDateFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
        return sdf.format(Date(millis))
    }

    fun formatDateTimeFromMillis(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE)
        return sdf.format(Date(millis))
    }

    fun todayIso(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    fun isoToDisplayDate(iso: String): String {
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = parser.parse(iso.trim()) ?: return iso
            SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(date)
        } catch (_: Exception) {
            iso
        }
    }

    fun parseAmount(raw: String): Double? {
        val cleaned = raw.trim().replace(" ", "").replace(",", ".")
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value.isNaN() || value.isInfinite()) return null
        return Math.round(value * 100.0) / 100.0
    }
}
