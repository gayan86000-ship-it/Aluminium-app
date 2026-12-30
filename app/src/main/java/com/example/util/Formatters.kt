package com.example.util

import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.US)
    private val isoDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
    private val monthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

    private val qtyDecimalFormat = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US))
    }

    val supportedCurrencyCodes: Set<String> = setOf("USD", "LKR", "INR")

    fun normalizeCurrencyCode(currencyCode: String?): String =
        currencyCode?.trim()?.uppercase(Locale.US)?.takeIf { it in supportedCurrencyCodes } ?: "LKR"

    fun formatCurrency(amount: Double, currencyCode: String = "LKR"): String {
        val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val code = normalizeCurrencyCode(currencyCode)
        val symbols = DecimalFormatSymbols(Locale.US)
        val number = if (code == "INR") {
            val plain = DecimalFormat("0.00", symbols).format(safe)
            val negative = plain.startsWith("-")
            val unsigned = plain.removePrefix("-")
            val parts = unsigned.split(".")
            val integer = parts[0]
            val grouped = if (integer.length <= 3) integer else {
                val lastThree = integer.takeLast(3)
                val prefix = integer.dropLast(3)
                prefix.reversed().chunked(2).joinToString(",").reversed() + "," + lastThree
            }
            (if (negative) "-" else "") + grouped + "." + parts.getOrElse(1) { "00" }
        } else {
            DecimalFormat("#,##0.00", symbols).format(safe)
        }
        return when (code) {
            "USD" -> "$ " + number
            "INR" -> "₹ " + number
            else -> "LKR " + number
        }
    }

    fun formatQuantity(qty: Double): String {
        val safe = if (qty.isNaN() || qty.isInfinite()) 0.0 else qty
        return qtyDecimalFormat.get()!!.format(safe)
    }

    fun formatDate(epochMillis: Long): String {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        return localDate.format(dateFormatter)
    }

    fun formatLocalDate(date: LocalDate): String = date.format(dateFormatter)

    fun toIsoDate(epochMillis: Long): String {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        return localDate.format(isoDateFormatter)
    }

    fun localDateToEpochMillis(date: LocalDate): Long =
        date.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun epochMillisToLocalDate(epochMillis: Long): LocalDate =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()

    fun todayEpochMillis(): Long = localDateToEpochMillis(LocalDate.now(zoneId))

    fun formatMonthYear(year: Int, month: Int): String =
        YearMonth.of(year, month).format(monthYearFormatter)

    fun monthBoundsMillis(year: Int, month: Int): Pair<Long, Long> {
        val ym = YearMonth.of(year, month)
        val start = ym.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun roundCurrency(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToLong() / 100.0
    }

    fun parseNonNegativeDouble(input: String): Double? {
        val trimmed = input.trim().replace(",", "")
        if (trimmed.isEmpty()) return 0.0
        val parsed = trimmed.toDoubleOrNull() ?: return null
        if (parsed < 0.0 || parsed.isNaN() || parsed.isInfinite()) return null
        return parsed
    }

    fun parsePositiveDouble(input: String): Double? {
        val parsed = parseNonNegativeDouble(input) ?: return null
        return if (parsed > 0.0) parsed else null
    }
}

object SecurityUtils {
    fun hashPin(pin: String, salt: String = "AlawalaAlum_Pin_Salt_v1"): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
