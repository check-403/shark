package com.sharkledger.app

import com.sharkledger.app.data.Security
import com.sharkledger.app.data.Xlsx
import com.sharkledger.app.data.computeNextOccurrence
import com.sharkledger.app.ui.centsToInput
import com.sharkledger.app.ui.money
import com.sharkledger.app.ui.parseAmountToCents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.zip.ZipInputStream

class CoreAuditTest {

    @Test
    fun parseAmountToCents_handlesPositiveNegativeAndEdgeCases() {
        assertEquals(0L, parseAmountToCents(""))
        assertEquals(0L, parseAmountToCents("   "))
        assertEquals(0L, parseAmountToCents("."))
        assertEquals(0L, parseAmountToCents("-"))
        assertEquals(0L, parseAmountToCents("-."))
        assertEquals(1230L, parseAmountToCents("12.3"))
        assertEquals(1999L, parseAmountToCents("19.99"))
        assertEquals(1234L, parseAmountToCents("12.345"))
        assertEquals(-1234L, parseAmountToCents("-12.34"))
        assertEquals(-50L, parseAmountToCents("-0.50"))
        assertEquals(-50L, parseAmountToCents("-0.5"))
        assertEquals(-50L, parseAmountToCents("-.5"))
        assertEquals(0L, parseAmountToCents("-0.00"))
        assertEquals(0L, parseAmountToCents("1.2.3"))
        assertEquals(0L, parseAmountToCents("12abc"))
        assertEquals(0L, parseAmountToCents("9999999999999"))
    }

    @Test
    fun centsToInput_andMoney_handleNegativesAndMinLong() {
        assertEquals("", centsToInput(0L))
        assertEquals("12.3", centsToInput(1230L))
        assertEquals("-12.34", centsToInput(-1234L))
        assertEquals("-0.5", centsToInput(-50L))
        assertEquals("-1", centsToInput(-100L))
        assertTrue(money(Long.MIN_VALUE).startsWith("-¥"))
        assertEquals("-¥12.34", money(-1234L))
    }

    @Test
    fun xlsxBuild_escapesSheetNameAndStripsControlChars() {
        val rows = listOf(
            listOf(
                Xlsx.Cell.Text("a&b<c>\"d'\u0000\u000Bok"),
                Xlsx.Cell.Number("19.99")
            )
        )
        val bytes = Xlsx.build(rows, sheetName = "账单/2026:12?[test]*&<>")
        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                entry = zis.nextEntry
            }
        }
        val workbook = entries["xl/workbook.xml"]!!
        assertTrue(workbook.contains("name=\"账单_2026_12__test__&amp;&lt;&gt;\""))
        val sheet = entries["xl/worksheets/sheet1.xml"]!!
        assertTrue(sheet.contains("a&amp;b&lt;c&gt;&quot;d&apos;ok"))
        assertFalse(sheet.contains('\u0000'))
        assertFalse(sheet.contains('\u000B'))
    }

    @Test
    fun securityHash_pbkdf2SaltedAndLegacySha256Compatible() {
        val h1 = Security.hashPbkdf2("123456")
        val h2 = Security.hashPbkdf2("123456")
        assertNotEquals(h1, h2)
        assertTrue(h1.startsWith("pbkdf2:"))
        assertTrue(Security.verifyStoredHash("123456", h1))
        assertFalse(Security.verifyStoredHash("654321", h1))

        val legacy = Security.legacySha256("0-1-2-5")
        assertTrue(Security.verifyStoredHash("0-1-2-5", legacy))
        assertFalse(Security.verifyStoredHash("0-1-2-4", legacy))
    }

    @Test
    fun computeNextOccurrence_preservesDayAnchorAcrossShortAndLeapMonths() {
        val zone = ZoneId.of("Asia/Shanghai")
        fun ms(y: Int, m: Int, d: Int): Long =
            LocalDateTime.of(y, m, d, 9, 0).atZone(zone).toInstant().toEpochMilli()
        fun dateOf(millis: Long) =
            Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

        val jan31 = ms(2025, 1, 31)
        val feb = computeNextOccurrence(cycle = 2, interval = 1, dayOfMonth = 31, fromAt = jan31, zone = zone)
        assertEquals(LocalDateTime.of(2025, 2, 28, 9, 0).toLocalDate(), dateOf(feb))
        val mar = computeNextOccurrence(cycle = 2, interval = 1, dayOfMonth = 31, fromAt = feb, zone = zone)
        assertEquals(LocalDateTime.of(2025, 3, 31, 9, 0).toLocalDate(), dateOf(mar))
        val apr = computeNextOccurrence(cycle = 2, interval = 1, dayOfMonth = 31, fromAt = mar, zone = zone)
        assertEquals(LocalDateTime.of(2025, 4, 30, 9, 0).toLocalDate(), dateOf(apr))
        val may = computeNextOccurrence(cycle = 2, interval = 1, dayOfMonth = 31, fromAt = apr, zone = zone)
        assertEquals(LocalDateTime.of(2025, 5, 31, 9, 0).toLocalDate(), dateOf(may))

        val leapJan31 = ms(2024, 1, 31)
        val leapFeb = computeNextOccurrence(cycle = 2, interval = 1, dayOfMonth = 31, fromAt = leapJan31, zone = zone)
        assertEquals(LocalDateTime.of(2024, 2, 29, 9, 0).toLocalDate(), dateOf(leapFeb))

        val daily = computeNextOccurrence(cycle = 0, interval = 3, dayOfMonth = 1, fromAt = ms(2025, 5, 1), zone = zone)
        assertEquals(LocalDateTime.of(2025, 5, 4, 9, 0).toLocalDate(), dateOf(daily))

        val weekly = computeNextOccurrence(cycle = 1, interval = 2, dayOfMonth = 1, fromAt = ms(2025, 5, 1), zone = zone)
        assertEquals(LocalDateTime.of(2025, 5, 15, 9, 0).toLocalDate(), dateOf(weekly))

        val yearly = computeNextOccurrence(cycle = 3, interval = 1, dayOfMonth = 29, fromAt = ms(2024, 2, 29), zone = zone)
        assertEquals(LocalDateTime.of(2025, 2, 28, 9, 0).toLocalDate(), dateOf(yearly))
    }
}
