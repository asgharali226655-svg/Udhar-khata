package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SmartKhataDatabase
import com.example.data.model.RestoreMode
import com.example.data.model.TransactionType
import com.example.data.repository.KhataRepository
import com.example.util.BackupSerializer
import com.example.util.LocaleHelper
import com.example.util.StatementExporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KhataRepositoryRobolectricTest {

    private lateinit var database: SmartKhataDatabase
    private lateinit var repository: KhataRepository
    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, SmartKhataDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = KhataRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun crudAndBalanceRecalculation_workAccurately() = runTest {
        val c1Id = repository.addCustomer("Muhammad Usman", "0300-1112233")
        val t1Id = repository.addTransaction(c1Id, TransactionType.UDHAAR, 500000L, "Ration", 1000L)
        repository.addTransaction(c1Id, TransactionType.JAMA, 200000L, "Cash", 2000L)

        var summaries = repository.customerSummaries.first()
        assertEquals(1, summaries.size)
        assertEquals(300000L, summaries[0].balancePaisa)

        // Edit first Udhaar entry from 5,000 to 3,500 => balance should become 1,500
        val currentTx = repository.observeCustomerTransactions(c1Id).first()
            .first { it.transaction.id == t1Id }.transaction
        repository.updateTransaction(currentTx.copy(amountPaisa = 350000L))

        summaries = repository.customerSummaries.first()
        assertEquals(150000L, summaries[0].balancePaisa)

        // Delete first entry => only Jama 2,000 remains => balance becomes -2,000 (advance)
        repository.deleteTransaction(t1Id)
        summaries = repository.customerSummaries.first()
        assertEquals(-200000L, summaries[0].balancePaisa)

        // Deleting customer cascades to all transactions
        repository.deleteCustomer(c1Id)
        val dashboard = repository.dashboardSummary.first()
        assertEquals(0, dashboard.totalCustomers)
        assertEquals(0, dashboard.totalTransactions)
        assertEquals(0L, dashboard.netBalancePaisa)
    }

    @Test
    fun backupAndRestore_replaceAndMergeModes() = runTest {
        val c1 = repository.addCustomer("Bilal Store", "0321-4445566")
        repository.addTransaction(c1, TransactionType.UDHAAR, 120000L, "Rice", 100L)
        repository.addTransaction(c1, TransactionType.JAMA, 20000L, "Part payment", 200L)

        val backupJson = repository.exportBackupJson("Al-Madina Mart")
        val payload = BackupSerializer.decode(backupJson)
        assertNotNull(payload)

        // Clear database and restore with REPLACE
        repository.clearAllData()
        assertEquals(0, repository.dashboardSummary.first().totalCustomers)

        val replaced = repository.restoreFromBackup(payload!!, RestoreMode.REPLACE)
        assertEquals(Pair(1, 2), replaced)
        var dash = repository.dashboardSummary.first()
        assertEquals(1, dash.totalCustomers)
        assertEquals(100000L, dash.netBalancePaisa)

        // Merge same backup again => zero duplicates created
        val mergedAgain = repository.restoreFromBackup(payload, RestoreMode.MERGE)
        assertEquals(Pair(0, 0), mergedAgain)
        dash = repository.dashboardSummary.first()
        assertEquals(1, dash.totalCustomers)
        assertEquals(2, dash.totalTransactions)
        assertEquals(100000L, dash.netBalancePaisa)
    }

    @Test
    fun bilingualResourcesAndWhatsAppStatement_renderCorrectly() = runTest {
        val cId = repository.addCustomer("Tariq Mahmood", "0333-7778899")
        repository.addTransaction(cId, TransactionType.UDHAAR, 250000L, "Flour bag", 1000L)
        val summary = repository.customerSummaries.first().first()
        val txs = repository.observeCustomerTransactions(cId).first()

        val enCtx = LocaleHelper.wrapContext(context, "en")
        val urCtx = LocaleHelper.wrapContext(context, "ur")

        assertEquals("Smart Khata", enCtx.getString(R.string.app_name))
        assertEquals("سمارٹ کھاتہ", urCtx.getString(R.string.app_name))

        val enMsg = StatementExporter.buildWhatsAppMessage(enCtx, "Noor Mart", summary, txs, isUrdu = false)
        assertTrue(enMsg.contains("Tariq Mahmood"))
        assertTrue(enMsg.contains("PKR 2,500"))
        assertTrue(enMsg.contains("Noor Mart"))

        val urMsg = StatementExporter.buildWhatsAppMessage(urCtx, "نور مارٹ", summary, txs, isUrdu = true)
        assertTrue(urMsg.contains("Tariq Mahmood"))
        assertTrue(urMsg.contains("PKR 2,500"))
        assertTrue(urMsg.contains("نور مارٹ"))
    }
}
