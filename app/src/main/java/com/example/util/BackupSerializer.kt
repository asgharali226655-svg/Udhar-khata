package com.example.util

import com.example.data.local.CustomerEntity
import com.example.data.local.TransactionEntity
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class BackupCustomerDto(
    val id: Long,
    val name: String,
    val phone: String,
    val createdAt: Long
)

@JsonClass(generateAdapter = true)
data class BackupTransactionDto(
    val id: Long,
    val customerId: Long,
    val type: String,
    val amountPaisa: Long,
    val note: String,
    val timestamp: Long
)

@JsonClass(generateAdapter = true)
data class KhataBackupPayload(
    val app: String = APP_MARKER,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val shopName: String = "",
    val customers: List<BackupCustomerDto>,
    val transactions: List<BackupTransactionDto>
) {
    companion object {
        const val APP_MARKER = "SmartKhata"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object BackupSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(KhataBackupPayload::class.java).indent("  ")

    fun encode(
        shopName: String,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>,
        exportedAt: Long = System.currentTimeMillis()
    ): String {
        val payload = KhataBackupPayload(
            app = KhataBackupPayload.APP_MARKER,
            schemaVersion = KhataBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            shopName = shopName,
            customers = customers.map {
                BackupCustomerDto(
                    id = it.id,
                    name = it.name,
                    phone = it.phone,
                    createdAt = it.createdAt
                )
            },
            transactions = transactions.map {
                BackupTransactionDto(
                    id = it.id,
                    customerId = it.customerId,
                    type = it.type,
                    amountPaisa = it.amountPaisa,
                    note = it.note,
                    timestamp = it.timestamp
                )
            }
        )
        return adapter.toJson(payload)
    }

    fun decode(json: String): KhataBackupPayload? {
        return try {
            val payload = adapter.fromJson(json) ?: return null
            if (payload.app != KhataBackupPayload.APP_MARKER) return null
            if (payload.schemaVersion < 1) return null
            // Ensure every transaction refers to a valid customer in the backup and has positive amount
            val customerIds = payload.customers.map { it.id }.toSet()
            val validTx = payload.transactions.all { tx ->
                tx.customerId in customerIds &&
                    tx.amountPaisa > 0L &&
                    (tx.type == "UDHAAR" || tx.type == "JAMA")
            }
            if (!validTx) return null
            payload
        } catch (_: Exception) {
            null
        }
    }
}
