package com.example.wealthtracker.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CasParserTest {

    private val sample = """
        Consolidated Account Statement
        01-Apr-2025 To 19-Dec-2026
        Folio No: 1234567890 / 12 PAN: ABCDE1234F KYC: OK PAN: OK
        Test Investor
        B92Z-Aditya Birla Sun Life Liquid Fund - Growth-Direct Plan (Non-Demat) - ISIN: INF209K01VA3(Advisor: DIRECT) Registrar : CAMS
        Opening Unit Balance: 0.000
        01-Apr-2025 Purchase - Via Internet 5,000.00 12.345 405.0223 12.345
        Closing Unit Balance: 12.345 NAV on 19-Dec-2026: INR 420.1234 Total Cost Value: 5,000.00 Market Value on 19-Dec-2026: INR 5,186.42
        PP01-Parag Parikh Flexi Cap Fund - Direct Plan Growth
        (Non-Demat) - ISIN: INF879O01027(Advisor: DIRECT) Registrar : KFINTECH
        Opening Unit Balance: 100.500
        Closing Unit Balance: 1,234.567
        NAV on 19-Dec-2026: INR 85.43
        Total Cost Value: 80,000.00 Market Value on 19-Dec-2026: INR 1,05,469.06
        Folio No: 9988776655 PAN: ABCDE1234F KYC: OK
        HDFC1-HDFC Index Fund - Nifty 50 Plan - Direct Plan - ISIN: INF179K01WA6 Registrar : CAMS
        Closing Unit Balance: 0.000 NAV on 19-Dec-2026: INR 230.00 Total Cost Value: 0.00 Market Value on 19-Dec-2026: INR 0.00
        Q12-Quant Small Cap Fund - Growth - Direct Plan - ISIN: INF966L01689 Registrar : KFINTECH
        Closing Unit Balance: 50.000 NAV on 18-Dec-2026: INR 250.00
    """.trimIndent()

    @Test
    fun parses_holdings_and_skips_zero_balance() {
        val h = CasParser.parse(sample)
        assertEquals(3, h.size)

        val absl = h.first { it.isin == "INF209K01VA3" }
        assertEquals("1234567890/12", absl.folio)
        assertEquals("Aditya Birla Sun Life Liquid Fund - Growth-Direct Plan", absl.schemeName)
        assertEquals(12.345, absl.units, 1e-9)
        assertEquals(420.1234, absl.nav!!, 1e-9)
        assertEquals("19-Dec-2026", absl.navDate)
        assertEquals(5000.0, absl.costValue!!, 1e-9)
        assertEquals(5186.42, absl.marketValue, 1e-9)
    }

    @Test
    fun handles_wrapped_scheme_names_and_values_on_following_lines() {
        val ppfas = CasParser.parse(sample).first { it.isin == "INF879O01027" }
        assertEquals("Parag Parikh Flexi Cap Fund - Direct Plan Growth", ppfas.schemeName)
        assertEquals(1234.567, ppfas.units, 1e-9)
        assertEquals(105469.06, ppfas.marketValue, 1e-6)
        assertEquals(80000.0, ppfas.costValue!!, 1e-9)
    }

    @Test
    fun computes_value_from_units_and_nav_when_missing() {
        val quant = CasParser.parse(sample).first { it.isin == "INF966L01689" }
        assertEquals("9988776655", quant.folio)
        assertEquals(12500.0, quant.marketValue, 1e-9)
        assertNull(quant.costValue)
    }

    @Test
    fun returns_empty_for_unrelated_text() {
        assertTrue(CasParser.parse("Your electricity bill for December").isEmpty())
    }
}
