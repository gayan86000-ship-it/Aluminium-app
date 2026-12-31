package com.example.data.imports

import com.example.data.local.BankStatementLineEntity
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Strict, preview-friendly CSV parser for bank statements.
 *
 * The caller supplies column indexes after showing a mapping preview. No bank-specific
 * assumptions are made and malformed rows fail the whole import before any database write.
 */
data class BankStatementCsvColumnMapping(
    val date: Int,
    val description: Int,
    val debit: Int,
    val credit: Int,
    val reference: Int? = null,
    val hasHeader: Boolean = true
)

data class BankStatementCsvParseResult(
    val lines: List<BankStatementLineEntity>,
    val header: List<String>,
    val rowCount: Int
)

object BankStatementCsvParser {
    private val dateFormats = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("d/M/uuuu", Locale.ROOT),
        DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT),
        DateTimeFormatter.ofPattern("uuuu/M/d", Locale.ROOT),
        DateTimeFormatter.ofPattern("M/d/uuuu", Locale.ROOT)
    )

    fun parse(
        content: String,
        businessId: Int,
        bankAccountId: Long,
        mapping: BankStatementCsvColumnMapping,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): BankStatementCsvParseResult {
        require(businessId > 0) { "A valid business is required." }
        require(bankAccountId > 0L) { "A valid bank account is required." }
        val rows = parseRecords(content.removePrefix("\uFEFF"))
        require(rows.isNotEmpty()) { "The CSV file is empty." }

        val header = if (mapping.hasHeader) rows.first() else emptyList()
        val dataRows = if (mapping.hasHeader) rows.drop(1) else rows
        require(dataRows.isNotEmpty()) { "The CSV file contains a header but no transaction rows." }

        val indexes = listOfNotNull(mapping.date, mapping.description, mapping.debit, mapping.credit, mapping.reference)
        require(indexes.all { it >= 0 }) { "Column mapping contains an invalid column." }
        require(indexes.distinct().size == indexes.size) { "Each statement field must use a different column." }

        val parsed = dataRows.mapIndexed { index, row ->
            val rowNumber = index + if (mapping.hasHeader) 2 else 1
            fun field(column: Int): String = row.getOrNull(column)?.trim().orEmpty()
            require(row.size > indexes.max()) { "Row $rowNumber has fewer columns than the selected mapping." }

            val description = field(mapping.description)
            require(description.isNotBlank()) { "Row $rowNumber is missing a description." }
            val date = parseDate(field(mapping.date), rowNumber)
            val debit = parseAmount(field(mapping.debit), rowNumber, "debit")
            val credit = parseAmount(field(mapping.credit), rowNumber, "credit")
            require((debit > BigDecimal.ZERO) xor (credit > BigDecimal.ZERO)) {
                "Row $rowNumber must contain either a debit or a credit amount, not both or neither."
            }
            val reference = mapping.reference?.let(::field).orEmpty()
            val dateMillis = date.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val debitValue = debit.toDouble()
            val creditValue = credit.toDouble()
            require(debitValue.isFinite() && creditValue.isFinite()) { "Row $rowNumber contains an amount outside the supported range." }
            val keyMaterial = listOf(date.toString(), description, reference, debit.stripTrailingZeros().toPlainString(), credit.stripTrailingZeros().toPlainString())
                .joinToString("|")
            BankStatementLineEntity(
                businessId = businessId,
                bankAccountId = bankAccountId,
                transactionDateMillis = dateMillis,
                description = description,
                reference = reference,
                debit = debitValue,
                credit = creditValue,
                externalLineKey = sha256(keyMaterial)
            )
        }
        require(parsed.map { it.externalLineKey }.distinct().size == parsed.size) {
            "The CSV contains duplicate statement rows. Remove duplicates before importing."
        }
        return BankStatementCsvParseResult(parsed, header, parsed.size)
    }

    /** Handles quoted delimiters, escaped quotes, CRLF and LF without splitting quoted fields. */
    internal fun parseRecords(content: String): List<List<String>> {
        val delimiter = detectDelimiter(content)
        val records = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        while (i < content.length) {
            val ch = content[i]
            when {
                ch == '"' && quoted && i + 1 < content.length && content[i + 1] == '"' -> {
                    field.append('"'); i++
                }
                ch == '"' -> quoted = !quoted
                ch == delimiter && !quoted -> {
                    row.add(field.toString()); field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !quoted -> {
                    if (ch == '\r' && i + 1 < content.length && content[i + 1] == '\n') i++
                    row.add(field.toString()); field.setLength(0)
                    if (row.any { it.isNotBlank() }) records.add(row)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        require(!quoted) { "The CSV contains an unclosed quoted field." }
        row.add(field.toString())
        if (row.any { it.isNotBlank() }) records.add(row)
        return records
    }

    private fun detectDelimiter(content: String): Char {
        val firstLine = content.lineSequence().firstOrNull().orEmpty()
        val candidates = listOf(',', ';', '\t')
        return candidates.maxByOrNull { candidate ->
            var quoted = false
            var count = 0
            var i = 0
            while (i < firstLine.length) {
                val ch = firstLine[i]
                if (ch == '"' && (i + 1 >= firstLine.length || firstLine[i + 1] != '"')) quoted = !quoted
                else if (ch == candidate && !quoted) count++
                i++
            }
            count
        } ?: ','
    }

    private fun parseDate(value: String, rowNumber: Int): LocalDate {
        for (format in dateFormats) {
            try { return LocalDate.parse(value, format) } catch (_: DateTimeParseException) { }
        }
        throw IllegalArgumentException("Row $rowNumber has an unsupported date. Use YYYY-MM-DD, D/M/YYYY or D-M-YYYY.")
    }

    private fun parseAmount(value: String, rowNumber: Int, label: String): BigDecimal {
        val raw = value.trim().replace(" ", "").replace("\u00A0", "")
        if (raw.isBlank() || raw == "-") return BigDecimal.ZERO
        // Support 1,234.56 (US), 1.234,56 (European) and 1234,56 (decimal comma).
        val commaCount = raw.count { it == ',' }
        val normalized = when {
            raw.contains('.') && raw.contains(',') && raw.lastIndexOf(',') > raw.lastIndexOf('.') ->
                raw.replace(".", "").replace(',', '.')
            raw.contains('.') && raw.contains(',') -> raw.replace(",", "")
            !raw.contains('.') && commaCount == 1 && raw.substringAfter(',').length in 1..2 -> raw.replace(',', '.')
            else -> raw.replace(",", "")
        }
        val amount = try { BigDecimal(normalized) } catch (_: NumberFormatException) {
            throw IllegalArgumentException("Row $rowNumber has an invalid $label amount.")
        }
        require(amount >= BigDecimal.ZERO) { "Row $rowNumber has a negative $label amount." }
        return amount.setScale(2, java.math.RoundingMode.HALF_UP)
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}
