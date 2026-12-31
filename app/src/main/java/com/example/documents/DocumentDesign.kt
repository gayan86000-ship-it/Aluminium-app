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
    fun hasReadableContrast(): Boolean =
        contrastRatio(headerColor, 0xFFFFFFFF.toInt()) >= 4.5 &&
            contrastRatio(accentColor, 0xFFFFFFFF.toInt()) >= 4.5 &&
            contrastRatio(surfaceColor, 0xFF101828.toInt()) >= 4.5

    private fun contrastRatio(first: Int, second: Int): Double {
        fun luminance(color: Int): Double {
            fun channel(value: Int): Double {
                val normalized = value / 255.0
                return if (normalized <= 0.04045) normalized / 12.92 else Math.pow((normalized + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * channel((color shr 16) and 0xFF) +
                0.7152 * channel((color shr 8) and 0xFF) +
                0.0722 * channel(color and 0xFF)
        }
        val lighter = maxOf(luminance(first), luminance(second))
        val darker = minOf(luminance(first), luminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun encode(): String = listOf(
        template,
        Integer.toHexString(headerColor),
        Integer.toHexString(accentColor),
        Integer.toHexString(surfaceColor),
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
                ).takeIf { it.hasReadableContrast() } ?: Default
            }.getOrDefault(Default)
        }
    }
}

enum class DocumentDesignType { INVOICE, QUOTATION, REPORT }
