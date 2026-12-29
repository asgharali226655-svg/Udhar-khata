package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerSummary
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CustomerFormDialog
import com.example.ui.components.EditShopNameDialog
import com.example.ui.components.PdfExportOptionsDialog
import com.example.ui.components.PickCustomerDialog
import com.example.ui.components.RestoreBackupDialog
import com.example.ui.components.TransactionFormDialog
import com.example.ui.screens.CustomerDetailScreen
import com.example.ui.screens.CustomersScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SmartKhataTheme
import com.example.util.BalanceCalculator
import com.example.util.LocaleHelper
import com.example.util.StatementExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SmartKhataApp(viewModel: KhataViewModel) {
    val baseContext = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val language by viewModel.language.collectAsStateWithLifecycle()
    val isUrdu = language == AppLanguage.UR
    val ctx = remember(baseContext, language) {
        LocaleHelper.wrapContext(baseContext, language.code)
    }

    val shopName by viewModel.shopName.collectAsStateWithLifecycle()
    val lastBackupTs by viewModel.lastBackupTimestamp.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val dashboard by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomerSummaries.collectAsStateWithLifecycle()
    val filteredCustomers by viewModel.filteredCustomers.collectAsStateWithLifecycle()
    val topPending by viewModel.topPendingCustomers.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val customerFilter by viewModel.customerFilter.collectAsStateWithLifecycle()
    val selectedCustomer by viewModel.selectedCustomerSummary.collectAsStateWithLifecycle()
    val customerTransactions by viewModel.selectedCustomerTransactions.collectAsStateWithLifecycle()
    val pendingRestore by viewModel.pendingRestorePayload.collectAsStateWithLifecycle()

    // Dialog states
    var showCustomerForm by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerRecord?>(null) }
    var confirmDeleteCustomer by remember { mutableStateOf<CustomerSummary?>(null) }

    var quickActionType by remember { mutableStateOf<TransactionType?>(null) }
    var activeTxCustomer by remember { mutableStateOf<CustomerRecord?>(null) }
    var activeTxInitialType by remember { mutableStateOf(TransactionType.UDHAAR) }
    var editingTransaction by remember { mutableStateOf<TransactionRecord?>(null) }
    var confirmDeleteTransaction by remember { mutableStateOf<TransactionRecord?>(null) }

    var showPdfOptions by remember { mutableStateOf(false) }
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }

    var showEditShopName by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    // SAF launcher: save JSON backup
    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val json = withContext(Dispatchers.IO) { viewModel.createBackupJson() }
                withContext(Dispatchers.IO) {
                    baseContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Output stream unavailable")
                }
                viewModel.markBackupCompleted()
                showMessage(ctx.getString(R.string.backup_saved_msg))
            } catch (_: Exception) {
                showMessage(ctx.getString(R.string.backup_error_msg))
            }
        }
    }

    // SAF launcher: restore JSON backup
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val content = withContext(Dispatchers.IO) {
                    baseContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    }
                }
                if (content.isNullOrBlank() || !viewModel.parseBackupForRestore(content)) {
                    showMessage(ctx.getString(R.string.restore_invalid_msg))
                }
            } catch (_: Exception) {
                showMessage(ctx.getString(R.string.restore_invalid_msg))
            }
        }
    }

    // SAF launcher: save generated PDF statement to device storage
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingPdfFile
        pendingPdfFile = null
        if (uri == null || file == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    baseContext.contentResolver.openOutputStream(uri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("Output stream unavailable")
                }
                showMessage(ctx.getString(R.string.pdf_saved_device_msg))
            } catch (_: Exception) {
                showMessage(ctx.getString(R.string.pdf_error_msg))
            }
        }
    }

    SmartKhataTheme(isUrdu = isUrdu) {
        val currentDetail = selectedCustomer
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 720.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isWide && currentDetail == null) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == AppTab.DASHBOARD,
                                onClick = { viewModel.selectTab(AppTab.DASHBOARD) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.DASHBOARD) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = ctx.getString(R.string.nav_dashboard)
                                    )
                                },
                                label = {
                                    Text(
                                        text = ctx.getString(R.string.nav_dashboard),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_dashboard")
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.CUSTOMERS,
                                onClick = { viewModel.selectTab(AppTab.CUSTOMERS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.CUSTOMERS) Icons.Rounded.Group else Icons.Outlined.Group,
                                        contentDescription = ctx.getString(R.string.nav_customers)
                                    )
                                },
                                label = {
                                    Text(
                                        text = ctx.getString(R.string.nav_customers),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_customers")
                            )
                            NavigationBarItem(
                                selected = selectedTab == AppTab.SETTINGS,
                                onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = ctx.getString(R.string.nav_settings)
                                    )
                                },
                                label = {
                                    Text(
                                        text = ctx.getString(R.string.nav_settings),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_settings")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide && currentDetail == null) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            NavigationRailItem(
                                selected = selectedTab == AppTab.DASHBOARD,
                                onClick = { viewModel.selectTab(AppTab.DASHBOARD) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.DASHBOARD) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = ctx.getString(R.string.nav_dashboard)
                                    )
                                },
                                label = { Text(ctx.getString(R.string.nav_dashboard)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.CUSTOMERS,
                                onClick = { viewModel.selectTab(AppTab.CUSTOMERS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.CUSTOMERS) Icons.Rounded.Group else Icons.Outlined.Group,
                                        contentDescription = ctx.getString(R.string.nav_customers)
                                    )
                                },
                                label = { Text(ctx.getString(R.string.nav_customers)) }
                            )
                            NavigationRailItem(
                                selected = selectedTab == AppTab.SETTINGS,
                                onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == AppTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = ctx.getString(R.string.nav_settings)
                                    )
                                },
                                label = { Text(ctx.getString(R.string.nav_settings)) }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (currentDetail != null) {
                            CustomerDetailScreen(
                                ctx = ctx,
                                summary = currentDetail,
                                transactions = customerTransactions,
                                isUrdu = isUrdu,
                                onBack = { viewModel.closeCustomerDetail() },
                                onEditCustomer = {
                                    editingCustomer = currentDetail.customer
                                    showCustomerForm = true
                                },
                                onDeleteCustomer = {
                                    confirmDeleteCustomer = currentDetail
                                },
                                onAddUdhaar = {
                                    editingTransaction = null
                                    activeTxInitialType = TransactionType.UDHAAR
                                    activeTxCustomer = currentDetail.customer
                                },
                                onAddJama = {
                                    editingTransaction = null
                                    activeTxInitialType = TransactionType.JAMA
                                    activeTxCustomer = currentDetail.customer
                                },
                                onEditTransaction = { tx ->
                                    activeTxCustomer = currentDetail.customer
                                    activeTxInitialType = tx.type
                                    editingTransaction = tx
                                },
                                onDeleteTransaction = { tx ->
                                    confirmDeleteTransaction = tx
                                },
                                onShareWhatsApp = {
                                    val msg = StatementExporter.buildWhatsAppMessage(
                                        context = ctx,
                                        shopName = shopName,
                                        summary = currentDetail,
                                        transactions = customerTransactions,
                                        isUrdu = isUrdu
                                    )
                                    val openedDirect = StatementExporter.shareViaWhatsApp(
                                        context = baseContext,
                                        phone = currentDetail.customer.phone,
                                        message = msg
                                    )
                                    if (!openedDirect) {
                                        showMessage(ctx.getString(R.string.whatsapp_unavailable))
                                    }
                                },
                                onExportPdf = {
                                    showPdfOptions = true
                                },
                                onCallCustomer = {
                                    if (!StatementExporter.openDialer(baseContext, currentDetail.customer.phone)) {
                                        showMessage(ctx.getString(R.string.invalid_phone_for_call))
                                    }
                                }
                            )
                        } else {
                            Crossfade(targetState = selectedTab, label = "tab_crossfade") { tab ->
                                when (tab) {
                                    AppTab.DASHBOARD -> DashboardScreen(
                                        ctx = ctx,
                                        shopName = shopName,
                                        language = language,
                                        dashboard = dashboard,
                                        topPending = topPending,
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onAddCustomer = {
                                            editingCustomer = null
                                            showCustomerForm = true
                                        },
                                        onQuickUdhaar = {
                                            if (allCustomers.isEmpty()) {
                                                editingCustomer = null
                                                showCustomerForm = true
                                            } else {
                                                quickActionType = TransactionType.UDHAAR
                                            }
                                        },
                                        onQuickJama = {
                                            if (allCustomers.isEmpty()) {
                                                editingCustomer = null
                                                showCustomerForm = true
                                            } else {
                                                quickActionType = TransactionType.JAMA
                                            }
                                        },
                                        onViewAllCustomers = { viewModel.selectTab(AppTab.CUSTOMERS) },
                                        onOpenCustomer = { id -> viewModel.openCustomer(id) }
                                    )

                                    AppTab.CUSTOMERS -> CustomersScreen(
                                        ctx = ctx,
                                        language = language,
                                        allCustomersCount = allCustomers.size,
                                        customers = filteredCustomers,
                                        searchQuery = searchQuery,
                                        selectedFilter = customerFilter,
                                        onSearchChange = { viewModel.updateSearchQuery(it) },
                                        onFilterChange = { viewModel.updateCustomerFilter(it) },
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onAddCustomer = {
                                            editingCustomer = null
                                            showCustomerForm = true
                                        },
                                        onOpenCustomer = { id -> viewModel.openCustomer(id) }
                                    )

                                    AppTab.SETTINGS -> SettingsScreen(
                                        ctx = ctx,
                                        shopName = shopName,
                                        language = language,
                                        dashboard = dashboard,
                                        lastBackupTimestamp = lastBackupTs,
                                        onEditShopName = { showEditShopName = true },
                                        onSelectLanguage = { viewModel.setLanguage(it) },
                                        onSaveBackup = {
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                            saveBackupLauncher.launch("SmartKhata_Backup_$stamp.json")
                                        },
                                        onShareBackup = {
                                            scope.launch {
                                                try {
                                                    val json = withContext(Dispatchers.IO) { viewModel.createBackupJson() }
                                                    StatementExporter.shareBackupJsonFile(
                                                        context = baseContext,
                                                        jsonContent = json,
                                                        title = ctx.getString(R.string.btn_backup_share)
                                                    )
                                                    viewModel.markBackupCompleted()
                                                } catch (_: Exception) {
                                                    showMessage(ctx.getString(R.string.backup_error_msg))
                                                }
                                            }
                                        },
                                        onRestoreBackup = {
                                            restoreBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                        },
                                        onClearAllData = { showClearAllConfirm = true }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Dialogs
            if (showCustomerForm) {
                CustomerFormDialog(
                    ctx = ctx,
                    existingCustomer = editingCustomer,
                    onDismiss = {
                        showCustomerForm = false
                        editingCustomer = null
                    },
                    onSave = { name, phone ->
                        val existing = editingCustomer
                        if (existing == null) {
                            viewModel.addCustomer(name, phone) { newId ->
                                showMessage(ctx.getString(R.string.customer_added_msg))
                                viewModel.openCustomer(newId)
                            }
                        } else {
                            viewModel.updateCustomer(existing.copy(name = name, phone = phone)) {
                                showMessage(ctx.getString(R.string.customer_updated_msg))
                            }
                        }
                        showCustomerForm = false
                        editingCustomer = null
                    }
                )
            }

            quickActionType?.let { txType ->
                PickCustomerDialog(
                    ctx = ctx,
                    customers = allCustomers,
                    actionType = txType,
                    onDismiss = { quickActionType = null },
                    onSelect = { chosen ->
                        quickActionType = null
                        editingTransaction = null
                        activeTxInitialType = txType
                        activeTxCustomer = chosen.customer
                    }
                )
            }

            activeTxCustomer?.let { targetCustomer ->
                TransactionFormDialog(
                    ctx = ctx,
                    customerName = targetCustomer.name,
                    initialType = activeTxInitialType,
                    isUrdu = isUrdu,
                    existingTransaction = editingTransaction,
                    onDismiss = {
                        activeTxCustomer = null
                        editingTransaction = null
                    },
                    onSave = { type, amountPaisa, note, ts ->
                        val existing = editingTransaction
                        if (existing == null) {
                            viewModel.addTransaction(targetCustomer.id, type, amountPaisa, note, ts) {
                                showMessage(ctx.getString(R.string.entry_saved_msg))
                            }
                        } else {
                            viewModel.updateTransaction(
                                existing.copy(
                                    type = type,
                                    amountPaisa = amountPaisa,
                                    note = note,
                                    timestamp = ts
                                )
                            ) {
                                showMessage(ctx.getString(R.string.entry_updated_msg))
                            }
                        }
                        activeTxCustomer = null
                        editingTransaction = null
                    }
                )
            }

            confirmDeleteCustomer?.let { target ->
                ConfirmActionDialog(
                    title = ctx.getString(R.string.delete_customer_title),
                    message = ctx.getString(
                        R.string.delete_customer_message,
                        target.customer.name,
                        target.transactionCount
                    ),
                    confirmLabel = ctx.getString(R.string.delete),
                    cancelLabel = ctx.getString(R.string.cancel),
                    isDestructive = true,
                    onDismiss = { confirmDeleteCustomer = null },
                    onConfirm = {
                        confirmDeleteCustomer = null
                        viewModel.deleteCustomer(target.customer.id) {
                            showMessage(ctx.getString(R.string.customer_deleted_msg))
                        }
                    }
                )
            }

            confirmDeleteTransaction?.let { tx ->
                val typeLabel = ctx.getString(
                    if (tx.type == TransactionType.UDHAAR) R.string.udhaar_label else R.string.jama_label
                )
                val formatted = BalanceCalculator.formatPkr(tx.amountPaisa, ctx.getString(R.string.currency_code))
                ConfirmActionDialog(
                    title = ctx.getString(R.string.delete_entry_title),
                    message = ctx.getString(R.string.delete_entry_message, typeLabel, formatted),
                    confirmLabel = ctx.getString(R.string.delete),
                    cancelLabel = ctx.getString(R.string.cancel),
                    isDestructive = true,
                    onDismiss = { confirmDeleteTransaction = null },
                    onConfirm = {
                        confirmDeleteTransaction = null
                        viewModel.deleteTransaction(tx.id) {
                            showMessage(ctx.getString(R.string.entry_deleted_msg))
                        }
                    }
                )
            }

            if (showPdfOptions && currentDetail != null) {
                PdfExportOptionsDialog(
                    ctx = ctx,
                    onDismiss = { showPdfOptions = false },
                    onSharePdf = {
                        showPdfOptions = false
                        scope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    StatementExporter.generateStatementPdfFile(
                                        context = ctx,
                                        shopName = shopName,
                                        summary = currentDetail,
                                        transactions = customerTransactions,
                                        isUrdu = isUrdu
                                    )
                                }
                                StatementExporter.sharePdfFile(
                                    context = baseContext,
                                    pdfFile = file,
                                    title = ctx.getString(R.string.pdf_share_title)
                                )
                                showMessage(ctx.getString(R.string.pdf_generated_msg))
                            } catch (_: Exception) {
                                showMessage(ctx.getString(R.string.pdf_error_msg))
                            }
                        }
                    },
                    onSavePdf = {
                        showPdfOptions = false
                        scope.launch {
                            try {
                                val file = withContext(Dispatchers.IO) {
                                    StatementExporter.generateStatementPdfFile(
                                        context = ctx,
                                        shopName = shopName,
                                        summary = currentDetail,
                                        transactions = customerTransactions,
                                        isUrdu = isUrdu
                                    )
                                }
                                pendingPdfFile = file
                                savePdfLauncher.launch(file.name)
                            } catch (_: Exception) {
                                showMessage(ctx.getString(R.string.pdf_error_msg))
                            }
                        }
                    }
                )
            }

            pendingRestore?.let { payload ->
                RestoreBackupDialog(
                    ctx = ctx,
                    payload = payload,
                    isUrdu = isUrdu,
                    onDismiss = { viewModel.dismissPendingRestore() },
                    onChooseMode = { mode ->
                        viewModel.confirmRestore(mode) { (custCount, txCount) ->
                            showMessage(ctx.getString(R.string.restore_success_msg, custCount, txCount))
                        }
                    }
                )
            }

            if (showEditShopName) {
                EditShopNameDialog(
                    ctx = ctx,
                    currentName = shopName,
                    onDismiss = { showEditShopName = false },
                    onSave = { updated ->
                        viewModel.updateShopName(updated)
                        showEditShopName = false
                    }
                )
            }

            if (showClearAllConfirm) {
                ConfirmActionDialog(
                    title = ctx.getString(R.string.clear_all_title),
                    message = ctx.getString(R.string.clear_all_message),
                    confirmLabel = ctx.getString(R.string.delete),
                    cancelLabel = ctx.getString(R.string.cancel),
                    isDestructive = true,
                    onDismiss = { showClearAllConfirm = false },
                    onConfirm = {
                        showClearAllConfirm = false
                        viewModel.clearAllData {
                            showMessage(ctx.getString(R.string.all_data_cleared_msg))
                        }
                    }
                )
            }
        }
    }
}
