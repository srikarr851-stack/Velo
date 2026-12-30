package com.velo.vault

import com.velo.vault.data.DateAmountParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ParsingTest {
    @Test fun parsesDayFirstAndIsoDatesStrictly() {
        assertEquals("2026-02-03", DateAmountParser.findDates("Expires 03/02/2026").single().iso)
        assertEquals("2026-02-03", DateAmountParser.findDates("2026-02-03").single().iso)
        assertNull(DateAmountParser.parseDate("31/02/2026"))
        assertNull(DateAmountParser.parseDate("02/03/26"))
    }

    @Test fun parsesIndianAmountsWithoutLosingDecimals() {
        assertEquals(BigDecimal("1234.50"), requireNotNull(DateAmountParser.findAmount("Total ₹1,234.50")).value)
        assertEquals(BigDecimal("2000"), requireNotNull(DateAmountParser.findAmount("Rs. 2,000")).value)
        assertEquals(BigDecimal("42.75"), requireNotNull(DateAmountParser.findAmount("INR 42.75")).value)
    }

    @Test fun calculatesOnlyExplicitWarrantyAndMarksItEstimated() {
        val parsed = DateAmountParser.parseFields("Purchase date: 01/01/2026\nWarranty: 2 years")
        assertEquals("2028-01-01", parsed.expiryDate)
        assertTrue(parsed.expiryEstimated)
        val unknown = DateAmountParser.parseFields("Merchant: Example")
        assertNull(unknown.expiryDate)
        assertNull(unknown.purchaseDate)
    }
}
