package com.example.myapplication

import com.example.myapplication.db.CashClosing
import com.example.myapplication.repository.Money
import org.junit.Assert.*
import org.junit.Test

class MoneyTest {
    @Test fun acceptsFrenchAndDecimalPointAmounts() {
        assertEquals(1500L, Money.parse("1,500"))
        assertEquals(900L, Money.parse(" 0.9 "))
        assertEquals(10000L, Money.parse("10"))
        assertEquals("5,000 DT", Money.label(5000L))
        assertEquals(300L, Money.fromDinars(0.1 + 0.2))
    }

    @Test fun rejectsInvalidAmountsWithoutRoundingThem() {
        listOf("", "NaN", "-1", "1,0001", "1e3", "1,2.3", "1234567890").forEach {
            assertNull(it, Money.parse(it))
        }
    }

    @Test fun reconcilesTheCashExampleFromTheDesign() {
        val record = CashClosing("2026-11-30", 20000, 5000, 3000, 27500, "Écart de monnaie")
        assertEquals(28000L, record.expected)
        assertEquals(-500L, record.difference)
    }
}
