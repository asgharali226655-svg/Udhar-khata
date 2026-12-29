package com.example.util

import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardSummary
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithBalance
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BalanceCalculator {

    /**
     * Parses a user-entered PKR string (e.g. "1500", "1,500.50", "250.5") into exact integer paisa.
     * Returns null when invalid, non-positive, or overflowing safe bounds.
     */
    fun parseAmountToPaisa(raw: String): Long? {
        val cleaned = raw
            .replace(",", "")
            .replace(" ", "")
            .replace("Rs", "", ignoreCase = true)
            .replace("PKR", "", ignoreCase = true)
            .replace("روپے", "")
            .trim()
        if (cleaned.isEmpty()) return null
        // Allow digits with optional single decimal point and up to 2 decimal places
        if (!cleaned.matches(Regex("^\\d+(\\.\\d{1,2})?$"))) return null
        return try {
            val decimal = BigDecimal(cleaned)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.UNNECESSARY)
            val value = decimal.longValueExact()
            if (value <= 0L || value > MAX_AMOUNT_PAISA) null else value
        } catch (_: Exception) {
            null
        }
    }

    /** Formats paisa back into plain editable string (e.g. 150000 -> "1500", 150050 -> "1500.50"). */
    fun paisaToInputString(paisa: Long): String {
        val absPaisa = kotlin.math.abs(paisa)
        val rupees = absPaisa / 100
        val rem = absPaisa % 100
        return if (rem == 0L) {
            rupees.toString()
        } else {
            String.format(Locale.US, "%d.%02d", rupees, rem)
        }
    }

    /**
     * Formats paisa as a clean PKR currency string using English digits for consistent ledger legibility.
     * Example: 125000L -> "Rs 1,250", 125050L -> "Rs 1,250.50", usePkrCode=true -> "PKR 1,250".
     */
    fun formatPkr(
        paisa: Long,
        prefix: String = "Rs",
        includeSign: Boolean = false
    ): String {
        val isNegative = paisa < 0L
        val absPaisa = kotlin.math.abs(paisa)
        val rupees = absPaisa / 100
        val rem = absPaisa % 100
        val intFormatter = NumberFormat.getIntegerInstance(Locale.US)
        val rupeesText = intFormatter.format(rupees)
        val amountBody = if (rem == 0L) {
            rupeesText
        } else {
            String.format(Locale.US, "%s.%02d", rupeesText, rem)
        }
        val sign = when {
            isNegative -> "-"
            includeSign && paisa > 0L -> "+"
            else -> ""
        }
        return "$sign$prefix $amountBody"
    }

    /** Computes summaries for each customer and sorts by highest pending balance first, then name. */
    fun computeCustomerSummaries(
        customers: List<CustomerRecord>,
        transactions: List<TransactionRecord>
    ): List<CustomerSummary> {
        val grouped = transactions.groupBy { it.customerId }
        return customers.map { customer ->
            val entries = grouped[customer.id].orEmpty()
            var udhaar = 0L
            var jama = 0L
            var lastTs: Long? = null
            for (tx in entries) {
                if (tx.type == TransactionType.UDHAAR) {
                    udhaar += tx.amountPaisa
                } else {
                    jama += tx.amountPaisa
                }
                if (lastTs == null || tx.timestamp > lastTs) {
                    lastTs = tx.timestamp
                }
            }
            CustomerSummary(
                customer = customer,
                totalUdhaarPaisa = udhaar,
                totalJamaPaisa = jama,
                transactionCount = entries.size,
                lastTransactionTimestamp = lastTs
            )
        }
    }

    /** Computes overall dashboard totals directly from customer summaries. */
    fun computeDashboardSummary(summaries: List<CustomerSummary>): DashboardSummary {
        var totalUdhaar = 0L
        var totalJama = 0L
        var totalReceivable = 0L
        var totalAdvance = 0L
        var totalTxCount = 0

        for (s in summaries) {
            totalUdhaar += s.totalUdhaarPaisa
            totalJama += s.totalJamaPaisa
            totalTxCount += s.transactionCount
            val bal = s.balancePaisa
            if (bal > 0L) {
                totalReceivable += bal
            } else if (bal < 0L) {
                totalAdvance += kotlin.math.abs(bal)
            }
        }
        return DashboardSummary(
            totalCustomers = summaries.size,
            totalUdhaarPaisa = totalUdhaar,
            totalJamaPaisa = totalJama,
            totalReceivablePaisa = totalReceivable,
            totalAdvancePaisa = totalAdvance,
            totalTransactions = totalTxCount
        )
    }

    /**
     * Sorts transactions chronologically ascending to calculate exact running balance after every entry,
     * then returns newest-first if [newestFirst] is true.
     */
    fun computeRunningBalances(
        transactions: List<TransactionRecord>,
        newestFirst: Boolean = true
    ): List<TransactionWithBalance> {
        val sortedAsc = transactions.sortedWith(
            compareBy<TransactionRecord> { it.timestamp }.thenBy { it.id }
        )
        var running = 0L
        val result = ArrayList<TransactionWithBalance>(sortedAsc.size)
        for (tx in sortedAsc) {
            running = if (tx.type == TransactionType.UDHAAR) {
                running + tx.amountPaisa
            } else {
                running - tx.amountPaisa
            }
            result.add(TransactionWithBalance(transaction = tx, runningBalancePaisa = running))
        }
        return if (newestFirst) result.asReversed() else result
    }

    /** Validates phone number contains between 7 and 15 digits. */
    fun isValidPhone(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        return digits.length in 7..15
    }

    /**
     * Normalizes Pakistani mobile numbers for WhatsApp deep links (`wa.me/<digits>`).
     * Examples:
     *  - "0300-1234567" -> "923001234567"
     *  - "+92 300 1234567" -> "923001234567"
     *  - "00923001234567" -> "923001234567"
     *  - "3001234567" -> "923001234567"
     */
    fun normalizePakistanPhoneForWhatsApp(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.startsWith("0092") && digits.length == 14 -> digits.substring(2)
            digits.startsWith("92") && digits.length == 12 -> digits
            digits.startsWith("03") && digits.length == 11 -> "92" + digits.substring(1)
            digits.startsWith("3") && digits.length == 10 -> "92$digits"
            digits.startsWith("0") && digits.length >= 10 -> "92" + digits.substring(1)
            else -> digits
        }
    }

    fun formatDate(timestamp: Long, isUrdu: Boolean = false): String {
        val locale = if (isUrdu) Locale("ur", "PK") else Locale.ENGLISH
        return SimpleDateFormat("dd MMM yyyy", locale).format(Date(timestamp))
    }

    fun formatDateShort(timestamp: Long): String {
        return SimpleDateFormat("dd/MM/yy", Locale.US).format(Date(timestamp))
    }

    fun formatDateTime(timestamp: Long, isUrdu: Boolean = false): String {
        val locale = if (isUrdu) Locale("ur", "PK") else Locale.ENGLISH
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", locale).format(Date(timestamp))
    }

    fun customerInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(1).uppercase(Locale.getDefault())
            else -> (parts[0].take(1) + parts[1].take(1)).uppercase(Locale.getDefault())
        }
    }

    /** Max single entry: 99,999,999,999 PKR in paisa (safe Long headroom). */
    const val MAX_AMOUNT_PAISA = 9_999_999_999_900L
}
