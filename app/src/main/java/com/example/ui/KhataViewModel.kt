package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.PreferencesManager
import com.example.data.model.AppLanguage
import com.example.data.model.CustomerFilter
import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerSummary
import com.example.data.model.DashboardSummary
import com.example.data.model.RestoreMode
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.data.model.TransactionWithBalance
import com.example.data.repository.KhataRepository
import com.example.util.BackupSerializer
import com.example.util.KhataBackupPayload
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab {
    DASHBOARD,
    CUSTOMERS,
    SETTINGS
}

@OptIn(ExperimentalCoroutinesApi::class)
class KhataViewModel(
    private val repository: KhataRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    val language: StateFlow<AppLanguage> = preferencesManager.language
    val shopName: StateFlow<String> = preferencesManager.shopName
    val lastBackupTimestamp: StateFlow<Long?> = preferencesManager.lastBackupTimestamp

    private val _selectedTab = MutableStateFlow(AppTab.DASHBOARD)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _selectedCustomerId = MutableStateFlow<Long?>(null)
    val selectedCustomerId: StateFlow<Long?> = _selectedCustomerId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _customerFilter = MutableStateFlow(CustomerFilter.ALL)
    val customerFilter: StateFlow<CustomerFilter> = _customerFilter.asStateFlow()

    private val _pendingRestorePayload = MutableStateFlow<KhataBackupPayload?>(null)
    val pendingRestorePayload: StateFlow<KhataBackupPayload?> = _pendingRestorePayload.asStateFlow()

    val allCustomerSummaries: StateFlow<List<CustomerSummary>> = repository.customerSummaries
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val dashboardSummary: StateFlow<DashboardSummary> = repository.dashboardSummary
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardSummary()
        )

    val filteredCustomers: StateFlow<List<CustomerSummary>> = combine(
        allCustomerSummaries,
        _searchQuery,
        _customerFilter
    ) { summaries, query, filter ->
        val trimmed = query.trim().lowercase()
        val digitsQuery = trimmed.filter { it.isDigit() }
        summaries.filter { item ->
            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.RECEIVABLE -> item.balancePaisa > 0L
                CustomerFilter.SETTLED -> item.balancePaisa == 0L
                CustomerFilter.ADVANCE -> item.balancePaisa < 0L
            }
            if (!matchesFilter) return@filter false
            if (trimmed.isEmpty()) return@filter true
            val nameMatch = item.customer.name.lowercase().contains(trimmed)
            val phoneMatch = item.customer.phone.lowercase().contains(trimmed) ||
                (digitsQuery.isNotEmpty() && item.customer.phone.filter { it.isDigit() }.contains(digitsQuery))
            nameMatch || phoneMatch
        }.sortedWith(
            compareByDescending<CustomerSummary> { it.balancePaisa > 0L }
                .thenByDescending { it.balancePaisa }
                .thenBy { it.customer.name.lowercase() }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val topPendingCustomers: StateFlow<List<CustomerSummary>> = allCustomerSummaries
        .combine(_selectedTab) { summaries, _ ->
            summaries
                .filter { it.balancePaisa > 0L }
                .sortedByDescending { it.balancePaisa }
                .take(5)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val selectedCustomerSummary: StateFlow<CustomerSummary?> = combine(
        allCustomerSummaries,
        _selectedCustomerId
    ) { summaries, id ->
        if (id == null) null else summaries.firstOrNull { it.customer.id == id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val selectedCustomerTransactions: StateFlow<List<TransactionWithBalance>> = _selectedCustomerId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeCustomerTransactions(id)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun selectTab(tab: AppTab) {
        _selectedCustomerId.value = null
        _selectedTab.value = tab
    }

    fun openCustomer(customerId: Long) {
        _selectedCustomerId.value = customerId
    }

    fun closeCustomerDetail() {
        _selectedCustomerId.value = null
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateCustomerFilter(filter: CustomerFilter) {
        _customerFilter.value = filter
    }

    fun setLanguage(lang: AppLanguage) {
        preferencesManager.setLanguage(lang)
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.EN) AppLanguage.UR else AppLanguage.EN
        preferencesManager.setLanguage(next)
    }

    fun updateShopName(name: String) {
        preferencesManager.setShopName(name)
    }

    fun addCustomer(name: String, phone: String, onComplete: (Long) -> Unit = {}) {
        viewModelScope.launch {
            val id = repository.addCustomer(name, phone)
            onComplete(id)
        }
    }

    fun updateCustomer(customer: CustomerRecord, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateCustomer(customer)
            onComplete()
        }
    }

    fun deleteCustomer(customerId: Long, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            if (_selectedCustomerId.value == customerId) {
                _selectedCustomerId.value = null
            }
            onComplete()
        }
    }

    fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amountPaisa: Long,
        note: String,
        timestamp: Long,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                customerId = customerId,
                type = type,
                amountPaisa = amountPaisa,
                note = note,
                timestamp = timestamp
            )
            onComplete()
        }
    }

    fun updateTransaction(transaction: TransactionRecord, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateTransaction(transaction)
            onComplete()
        }
    }

    fun deleteTransaction(transactionId: Long, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
            onComplete()
        }
    }

    suspend fun createBackupJson(): String {
        return repository.exportBackupJson(shopName.value)
    }

    fun markBackupCompleted() {
        preferencesManager.setLastBackupTimestamp(System.currentTimeMillis())
    }

    fun parseBackupForRestore(json: String): Boolean {
        val payload = BackupSerializer.decode(json) ?: return false
        _pendingRestorePayload.value = payload
        return true
    }

    fun dismissPendingRestore() {
        _pendingRestorePayload.value = null
    }

    fun confirmRestore(mode: RestoreMode, onComplete: (Pair<Int, Int>) -> Unit) {
        val payload = _pendingRestorePayload.value ?: return
        viewModelScope.launch {
            val counts = repository.restoreFromBackup(payload, mode)
            if (mode == RestoreMode.REPLACE && payload.shopName.isNotBlank()) {
                preferencesManager.setShopName(payload.shopName)
            }
            _pendingRestorePayload.value = null
            _selectedCustomerId.value = null
            onComplete(counts)
        }
    }

    fun clearAllData(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.clearAllData()
            _selectedCustomerId.value = null
            onComplete()
        }
    }

    companion object {
        fun provideFactory(
            repository: KhataRepository,
            preferencesManager: PreferencesManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return KhataViewModel(repository, preferencesManager) as T
            }
        }
    }
}
