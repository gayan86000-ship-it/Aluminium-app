package com.example

import com.example.data.imports.BankStatementCsvColumnMapping
import com.example.data.imports.BankStatementCsvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class BankStatementCsvParserTest {
    private val mapping = BankStatementCsvColumnMapping(
        date = 0, description = 1, reference = 2, debit = 3, credit = 4
    )

    @Test
    fun `parses comma CSV with quoted commas and escaped quotes`() {
        val csv = "Date,Description,Reference,Debit,Credit\n" +
            "2026-12-01,\"Customer, deposit\",\"INV-001\",,12500.00\n" +
            "2026-12-02,\"Fee for \"\"SMS\"\"\",FEE-01,50.00,"
        val result = BankStatementCsvParser.parse(csv, 3, 9, mapping, ZoneOffset.UTC)
        assertEquals(2, result.rowCount)
        assertEquals("Customer, deposit", result.lines[0].description)
        assertEquals("INV-001", result.lines[0].reference)
        assertEquals(12500.0, result.lines[0].credit, 0.001)
        assertEquals(50.0, result.lines[1].debit, 0.001)
        assertEquals(LocalDate.of(2026, 12, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), result.lines[0].transactionDateMillis)
    }

    @Test
    fun `parses semicolon delimited statement and date formats`() {
        val csv = "Date;Narration;Ref;Withdrawal;Deposit\r\n03/12/2026;Cash withdrawal;ATM-1;2,500.00;"
        val result = BankStatementCsvParser.parse(csv, 1, 4, mapping, ZoneOffset.UTC)
        assertEquals(2500.0, result.lines.single().debit, 0.001)
        assertEquals("ATM-1", result.lines.single().reference)
    }

    @Test
    fun `rejects rows with both debit and credit`() {
        val csv = "Date,Description,Reference,Debit,Credit\n2026-12-01,Invalid,REF,10,20"
        assertThrows(IllegalArgumentException::class.java) {
            BankStatementCsvParser.parse(csv, 1, 1, mapping, ZoneOffset.UTC)
        }
    }

    @Test
    fun `rejects duplicate statement lines before database insertion`() {
        val csv = "Date,Description,Reference,Debit,Credit\n" +
            "2026-12-01,Same,REF-1,,100\n" +
            "2026-12-01,Same,REF-1,,100"
        assertThrows(IllegalArgumentException::class.java) {
            BankStatementCsvParser.parse(csv, 1, 1, mapping, ZoneOffset.UTC)
        }
    }

    @Test
    fun `rejects malformed quoted CSV`() {
        assertThrows(IllegalArgumentException::class.java) {
            BankStatementCsvParser.parse("Date,Description,Reference,Debit,Credit\n2026-12-01,\"open,REF,,1", 1, 1, mapping)
        }
    }

    @Test
    fun `rejects unsupported negative amounts`() {
        val csv = "Date,Description,Reference,Debit,Credit\n2026-12-01,Invalid,REF,-10,"
        assertThrows(IllegalArgumentException::class.java) {
            BankStatementCsvParser.parse(csv, 1, 1, mapping)
        }
    }

    @Test
    fun `parses decimal comma amount format`() {
        // This CSV uses a comma delimiter, so decimal-comma values must be quoted.
        val quoted = "Date,Description,Reference,Debit,Credit\n2026-12-01,Deposit,REF,,\"1234,56\""
        val result = BankStatementCsvParser.parse(quoted, 1, 1, mapping, ZoneOffset.UTC)
        assertEquals(1234.56, result.lines.single().credit, 0.001)
    }


    @Test
    fun `parses European thousands and decimal separators`() {
        val csv = "Date;Description;Reference;Debit;Credit\n2026-12-01;Deposit;REF;;\"1.234,56\""
        val result = BankStatementCsvParser.parse(csv, 1, 1, mapping, ZoneOffset.UTC)
        assertEquals(1234.56, result.lines.single().credit, 0.001)
    }

}
