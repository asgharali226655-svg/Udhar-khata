package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.CustomerEntity
import com.example.data.local.SmartKhataDatabase
import com.example.data.local.TransactionEntity
import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardSummary
import com.example.data.model.RestoreMode
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithBalance
import com.example.util.BalanceCalculator
import com.example.util.BackupSerializer
import com.example.util.KhataBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class KhataRepository(private val database: SmartKhataDatabase) {
    private val dao = database.khataDao()

    val customerSummaries: Flow<List<CustomerSummary>> = combine(
        dao.observeAllCustomers(),
        dao.observeAllTransactions()
    ) { customers, transactions ->
        BalanceCalculator.computeCustomerSummaries(
            customers = customers.map { it.toDomain() },
            transactions = transactions.map { it.toDomain() }
        )
    }

    val dashboardSummary: Flow<DashboardSummary> = customerSummaries.map { summaries ->
        BalanceCalculator.computeDashboardSummary(summaries)
    }

    fun observeCustomer(customerId: Long): Flow<CustomerRecord?> {
        return dao.observeCustomerById(customerId).map { it?.toDomain() }
    }

    fun observeCustomerTransactions(customerId: Long): Flow<List<TransactionWithBalance>> {
        return dao.observeTransactionsForCustomer(customerId).map { list ->
            BalanceCalculator.computeRunningBalances(
                transactions = list.map { it.toDomain() },
                newestFirst = true
            )
        }
    }

    suspend fun addCustomer(name: String, phone: String): Long {
        return dao.insertCustomer(
            CustomerEntity(
                name = name.trim(),
                phone = phone.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateCustomer(customer: CustomerRecord) {
        dao.updateCustomer(
            CustomerEntity(
                id = customer.id,
                name = customer.name.trim(),
                phone = customer.phone.trim(),
                createdAt = customer.createdAt
            )
        )
    }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amountPaisa: Long,
        note: String,
        timestamp: Long
    ): Long {
        return dao.insertTransaction(
            TransactionEntity(
                customerId = customerId,
                type = type.code,
                amountPaisa = amountPaisa,
                note = note.trim(),
                timestamp = timestamp
            )
        )
    }

    suspend fun updateTransaction(transaction: TransactionRecord) {
        dao.updateTransaction(
            TransactionEntity(
                id = transaction.id,
                customerId = transaction.customerId,
                type = transaction.type.code,
                amountPaisa = transaction.amountPaisa,
                note = transaction.note.trim(),
                timestamp = transaction.timestamp
            )
        )
    }

    suspend fun deleteTransaction(transactionId: Long) {
        dao.deleteTransactionById(transactionId)
    }

    suspend fun exportBackupJson(shopName: String): String {
        val customers = dao.getAllCustomersSnapshot()
        val transactions = dao.getAllTransactionsSnapshot()
        return BackupSerializer.encode(
            shopName = shopName,
            customers = customers,
            transactions = transactions
        )
    }

    suspend fun restoreFromBackup(payload: KhataBackupPayload, mode: RestoreMode): Pair<Int, Int> {
        return database.withTransaction {
            when (mode) {
                RestoreMode.REPLACE -> {
                    dao.clearAllTransactions()
                    dao.clearAllCustomers()
                    val idMap = mutableMapOf<Long, Long>()
                    for (c in payload.customers) {
                        val newId = dao.insertCustomer(
                            CustomerEntity(
                                name = c.name.trim(),
                                phone = c.phone.trim(),
                                createdAt = c.createdAt
                            )
                        )
                        idMap[c.id] = newId
                    }
                    val mappedTx = payload.transactions.mapNotNull { tx ->
                        val newCustomerId = idMap[tx.customerId] ?: return@mapNotNull null
                        TransactionEntity(
                            customerId = newCustomerId,
                            type = tx.type,
                            amountPaisa = tx.amountPaisa,
                            note = tx.note,
                            timestamp = tx.timestamp
                        )
                    }
                    if (mappedTx.isNotEmpty()) {
                        dao.insertTransactions(mappedTx)
                    }
                    Pair(payload.customers.size, mappedTx.size)
                }

                RestoreMode.MERGE -> {
                    val existing = dao.getAllCustomersSnapshot()
                    val existingByKey = existing.associateBy {
                        "${it.name.trim().lowercase()}|${it.phone.filter(Char::isDigit)}"
                    }.toMutableMap()
                    val idMap = mutableMapOf<Long, Long>()
                    var addedCustomers = 0

                    for (c in payload.customers) {
                        val key = "${c.name.trim().lowercase()}|${c.phone.filter(Char::isDigit)}"
                        val match = existingByKey[key]
                        if (match != null) {
                            idMap[c.id] = match.id
                        } else {
                            val newId = dao.insertCustomer(
                                CustomerEntity(
                                    name = c.name.trim(),
                                    phone = c.phone.trim(),
                                    createdAt = c.createdAt
                                )
                            )
                            idMap[c.id] = newId
                            existingByKey[key] = CustomerEntity(newId, c.name, c.phone, c.createdAt)
                            addedCustomers++
                        }
                    }

                    val existingTxKeys = dao.getAllTransactionsSnapshot().map {
                        "${it.customerId}|${it.type}|${it.amountPaisa}|${it.timestamp}|${it.note.trim()}"
                    }.toHashSet()

                    val toInsert = payload.transactions.mapNotNull { tx ->
                        val targetCustId = idMap[tx.customerId] ?: return@mapNotNull null
                        val txKey = "$targetCustId|${tx.type}|${tx.amountPaisa}|${tx.timestamp}|${tx.note.trim()}"
                        if (txKey in existingTxKeys) return@mapNotNull null
                        existingTxKeys.add(txKey)
                        TransactionEntity(
                            customerId = targetCustId,
                            type = tx.type,
                            amountPaisa = tx.amountPaisa,
                            note = tx.note,
                            timestamp = tx.timestamp
                        )
                    }
                    if (toInsert.isNotEmpty()) {
                        dao.insertTransactions(toInsert)
                    }
                    Pair(addedCustomers, toInsert.size)
                }
            }
        }
    }

    suspend fun clearAllData() {
        database.withTransaction {
            dao.clearAllTransactions()
            dao.clearAllCustomers()
        }
    }

    private fun CustomerEntity.toDomain() = CustomerRecord(
        id = id,
        name = name,
        phone = phone,
        createdAt = createdAt
    )

    private fun TransactionEntity.toDomain() = TransactionRecord(
        id = id,
        customerId = customerId,
        type = TransactionType.fromCode(type),
        amountPaisa = amountPaisa,
        note = note,
        timestamp = timestamp
    )
}
