package com.example.documents

/**
 * Per-business visual preferences for one document family.
 * Colors are ARGB ints and remain independent for invoice, quotation and report exports.
 */
data class DocumentDesign(
    val template: String = "classic",
    val headerColor: Int = 0xFF0F2744.toInt(),
    val accentColor: Int = 0xFF0D7C7B.toInt(),
    val surfaceColor: Int = 0xFFF5F7FA.toInt(),
    val fontScale: Float = 1f,
    val compact: Boolean = false
) {
    fun encode(): String = listOf(
        template,
        headerColor.toUInt().toString(16),
        accentColor.toUInt().toString(16),
        surfaceColor.toUInt().toString(16),
        fontScale.coerceIn(0.85f, 1.2f).toString(),
        compact.toString()
    ).joinToString("|")

    companion object {
        val Default = DocumentDesign()
        fun decode(raw: String?): DocumentDesign {
            if (raw.isNullOrBlank()) return Default
            val parts = raw.split("|")
            if (parts.size != 6) return Default
            return runCatching {
                DocumentDesign(
                    template = parts[0].takeIf { it in setOf("classic", "modern", "minimal") } ?: "classic",
                    headerColor = parts[1].toLong(16).toInt(),
                    accentColor = parts[2].toLong(16).toInt(),
                    surfaceColor = parts[3].toLong(16).toInt(),
                    fontScale = parts[4].toFloat().coerceIn(0.85f, 1.2f),
                    compact = parts[5].toBooleanStrict()
                )
            }.getOrDefault(Default)
        }
    }
}

enum class DocumentDesignType { INVOICE, QUOTATION, REPORT }
