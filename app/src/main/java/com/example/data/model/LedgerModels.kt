package com.example.data.model

enum class TransactionType(val code: String) {
    UDHAAR("UDHAAR"),
    JAMA("JAMA");

    companion object {
        fun fromCode(code: String): TransactionType {
            return if (code.equals("JAMA", ignoreCase = true)) JAMA else UDHAAR
        }
    }
}

enum class AppLanguage(val code: String) {
    EN("en"),
    UR("ur");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return if (code == "ur") UR else EN
        }
    }
}

enum class CustomerFilter {
    ALL,
    RECEIVABLE,
    SETTLED,
    ADVANCE
}

enum class RestoreMode {
    REPLACE,
    MERGE
}

data class CustomerRecord(
    val id: Long,
    val name: String,
    val phone: String,
    val createdAt: Long
)

data class TransactionRecord(
    val id: Long,
    val customerId: Long,
    val type: TransactionType,
    val amountPaisa: Long,
    val note: String,
    val timestamp: Long
)

data class CustomerSummary(
    val customer: CustomerRecord,
    val totalUdhaarPaisa: Long,
    val totalJamaPaisa: Long,
    val transactionCount: Int,
    val lastTransactionTimestamp: Long?
) {
    /** Positive => customer owes shopkeeper (You'll get). Negative => advance (You'll give). */
    val balancePaisa: Long
        get() = totalUdhaarPaisa - totalJamaPaisa
}

data class TransactionWithBalance(
    val transaction: TransactionRecord,
    val runningBalancePaisa: Long
)

data class DashboardSummary(
    val totalCustomers: Int = 0,
    val totalUdhaarPaisa: Long = 0L,
    val totalJamaPaisa: Long = 0L,
    val totalReceivablePaisa: Long = 0L,
    val totalAdvancePaisa: Long = 0L,
    val totalTransactions: Int = 0
) {
    val netBalancePaisa: Long
        get() = totalUdhaarPaisa - totalJamaPaisa
}
