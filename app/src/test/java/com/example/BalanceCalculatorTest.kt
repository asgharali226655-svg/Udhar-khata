package com.example

import com.example.data.local.CustomerEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CustomerRecord
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.util.BackupSerializer
import com.example.util.BalanceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceCalculatorTest {

    @Test
    fun parseAmountToPaisa_validFormats() {
        assertEquals(150000L, BalanceCalculator.parseAmountToPaisa("1500"))
        assertEquals(125050L, BalanceCalculator.parseAmountToPaisa("1,250.50"))
        assertEquals(25050L, BalanceCalculator.parseAmountToPaisa("250.5"))
        assertEquals(50000L, BalanceCalculator.parseAmountToPaisa("Rs 500"))
        assertEquals(9999L, BalanceCalculator.parseAmountToPaisa("99.99"))
        assertEquals(50000L, BalanceCalculator.parseAmountToPaisa("PKR 500.00"))
        assertEquals(7500L, BalanceCalculator.parseAmountToPaisa("روپے 75"))
    }

    @Test
    fun parseAmountToPaisa_rejectsInvalidAndNonPositive() {
        assertNull(BalanceCalculator.parseAmountToPaisa(""))
        assertNull(BalanceCalculator.parseAmountToPaisa("0"))
        assertNull(BalanceCalculator.parseAmountToPaisa("0.00"))
        assertNull(BalanceCalculator.parseAmountToPaisa("-500"))
        assertNull(BalanceCalculator.parseAmountToPaisa("12.345"))
        assertNull(BalanceCalculator.parseAmountToPaisa("abc"))
        assertNull(BalanceCalculator.parseAmountToPaisa("12..5"))
    }

    @Test
    fun formatPkr_handlesWholeFractionalAndSigns() {
        assertEquals("Rs 0", BalanceCalculator.formatPkr(0L, "Rs"))
        assertEquals("Rs 1,250", BalanceCalculator.formatPkr(125000L, "Rs"))
        assertEquals("PKR 1,250.50", BalanceCalculator.formatPkr(125050L, "PKR"))
        assertEquals("-Rs 500", BalanceCalculator.formatPkr(-50000L, "Rs"))
        assertEquals("+Rs 500", BalanceCalculator.formatPkr(50000L, "Rs", includeSign = true))
        assertEquals("Rs 100,000.05", BalanceCalculator.formatPkr(10000005L, "Rs"))
    }

    @Test
    fun computeSummariesAndDashboard_exactBalances() {
        val c1 = CustomerRecord(1L, "Ali Khan", "03001234567", 1000L) // owes 1,500
        val c2 = CustomerRecord(2L, "Bilal Ahmed", "03219876543", 2000L) // advance 400
        val c3 = CustomerRecord(3L, "Usman Tariq", "03331112223", 3000L) // settled 0
        val c4 = CustomerRecord(4L, "Zainab Bibi", "03455556667", 4000L) // no entries

        val txs = listOf(
            TransactionRecord(1L, 1L, TransactionType.UDHAAR, 250000L, "Flour", 100L),
            TransactionRecord(2L, 1L, TransactionType.JAMA, 100000L, "Cash", 200L),
            TransactionRecord(3L, 2L, TransactionType.UDHAAR, 60000L, "Tea", 150L),
            TransactionRecord(4L, 2L, TransactionType.JAMA, 100000L, "Advance", 250L),
            TransactionRecord(5L, 3L, TransactionType.UDHAAR, 80000L, "Sugar", 300L),
            TransactionRecord(6L, 3L, TransactionType.JAMA, 80000L, "Paid", 400L)
        )

        val summaries = BalanceCalculator.computeCustomerSummaries(listOf(c1, c2, c3, c4), txs)
        val byId = summaries.associateBy { it.customer.id }

        assertEquals(150000L, byId[1L]?.balancePaisa)
        assertEquals(2, byId[1L]?.transactionCount)
        assertEquals(200L, byId[1L]?.lastTransactionTimestamp)

        assertEquals(-40000L, byId[2L]?.balancePaisa)
        assertEquals(0L, byId[3L]?.balancePaisa)
        assertEquals(0L, byId[4L]?.balancePaisa)
        assertNull(byId[4L]?.lastTransactionTimestamp)

        val dashboard = BalanceCalculator.computeDashboardSummary(summaries)
        assertEquals(4, dashboard.totalCustomers)
        assertEquals(390000L, dashboard.totalUdhaarPaisa)
        assertEquals(280000L, dashboard.totalJamaPaisa)
        assertEquals(110000L, dashboard.netBalancePaisa)
        assertEquals(150000L, dashboard.totalReceivablePaisa)
        assertEquals(40000L, dashboard.totalAdvancePaisa)
        assertEquals(6, dashboard.totalTransactions)
        assertEquals(
            dashboard.totalReceivablePaisa - dashboard.totalAdvancePaisa,
            dashboard.netBalancePaisa
        )
    }

    @Test
    fun computeRunningBalances_sortsChronologicallyAndHandlesOutOfOrderEntries() {
        val txs = listOf(
            // Out-of-order input list
            TransactionRecord(3L, 1L, TransactionType.JAMA, 70000L, "Paid", 3000L),
            TransactionRecord(1L, 1L, TransactionType.UDHAAR, 100000L, "Day 1", 1000L),
            TransactionRecord(2L, 1L, TransactionType.UDHAAR, 50050L, "Day 2", 2000L)
        )

        val asc = BalanceCalculator.computeRunningBalances(txs, newestFirst = false)
        assertEquals(100000L, asc[0].runningBalancePaisa)
        assertEquals(150050L, asc[1].runningBalancePaisa)
        assertEquals(80050L, asc[2].runningBalancePaisa)

        val desc = BalanceCalculator.computeRunningBalances(txs, newestFirst = true)
        assertEquals(3L, desc[0].transaction.id)
        assertEquals(80050L, desc[0].runningBalancePaisa)
        assertEquals(100000L, desc[2].runningBalancePaisa)
    }

    @Test
    fun normalizePakistanPhoneForWhatsApp_handlesCommonFormats() {
        assertEquals("923001234567", BalanceCalculator.normalizePakistanPhoneForWhatsApp("0300-1234567"))
        assertEquals("923219876543", BalanceCalculator.normalizePakistanPhoneForWhatsApp("+92 321 9876543"))
        assertEquals("923451112223", BalanceCalculator.normalizePakistanPhoneForWhatsApp("00923451112223"))
        assertEquals("923001234567", BalanceCalculator.normalizePakistanPhoneForWhatsApp("3001234567"))
    }

    @Test
    fun phoneValidation_andInitials() {
        assertTrue(BalanceCalculator.isValidPhone("0300-1234567"))
        assertTrue(BalanceCalculator.isValidPhone("+923001234567"))
        assertFalse(BalanceCalculator.isValidPhone("12345"))
        assertFalse(BalanceCalculator.isValidPhone(""))

        assertEquals("AK", BalanceCalculator.customerInitials("Ali Khan"))
        assertEquals("U", BalanceCalculator.customerInitials("Usman"))
        assertEquals("?", BalanceCalculator.customerInitials("   "))
    }

    @Test
    fun backupSerializer_roundTripAndValidation() {
        val customers = listOf(CustomerEntity(1L, "Haji Akram", "0300-5551234", 100L))
        val transactions = listOf(
            TransactionEntity(10L, 1L, "UDHAAR", 250050L, "Oil", 200L),
            TransactionEntity(11L, 1L, "JAMA", 50000L, "Cash", 300L)
        )

        val json = BackupSerializer.encode("Al-Noor Store", customers, transactions, exportedAt = 999L)
        val decoded = BackupSerializer.decode(json)

        assertNotNull(decoded)
        assertEquals("Al-Noor Store", decoded?.shopName)
        assertEquals(999L, decoded?.exportedAt)
        assertEquals(1, decoded?.customers?.size)
        assertEquals(2, decoded?.transactions?.size)
        assertEquals(250050L, decoded?.transactions?.get(0)?.amountPaisa)

        // Corrupted JSON or invalid app marker must be rejected
        assertNull(BackupSerializer.decode("{invalid json"))
        assertNull(BackupSerializer.decode("""{"app":"OtherApp","schemaVersion":1,"exportedAt":1,"customers":[],"transactions":[]}"""))
        // Orphan transaction referencing non-existent customer must be rejected
        val orphanJson = """{"app":"SmartKhata","schemaVersion":1,"exportedAt":1,"customers":[],"transactions":[{"id":1,"customerId":99,"type":"UDHAAR","amountPaisa":100,"note":"","timestamp":1}]}"""
        assertNull(BackupSerializer.decode(orphanJson))
    }
}
