package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CustomerRecord
import com.example.data.model.CustomerSummary
import com.example.data.model.RestoreMode
import com.example.data.model.TransactionRecord
import com.example.data.model.TransactionType
import com.example.ui.theme.SmartKhataThemeExtras
import com.example.util.BalanceCalculator
import com.example.util.KhataBackupPayload

@Composable
fun CustomerFormDialog(
    ctx: Context,
    existingCustomer: CustomerRecord? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String) -> Unit
) {
    var name by remember(existingCustomer) { mutableStateOf(existingCustomer?.name ?: "") }
    var phone by remember(existingCustomer) { mutableStateOf(existingCustomer?.phone ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    val isEdit = existingCustomer != null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = ctx.getString(if (isEdit) R.string.edit_customer_title else R.string.add_customer_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError != null) nameError = null
                    },
                    label = { Text(ctx.getString(R.string.customer_name_label)) },
                    placeholder = { Text(ctx.getString(R.string.customer_name_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        if (phoneError != null) phoneError = null
                    },
                    label = { Text(ctx.getString(R.string.customer_phone_label)) },
                    placeholder = { Text(ctx.getString(R.string.customer_phone_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    isError = phoneError != null,
                    supportingText = phoneError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_phone_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val trimmedPhone = phone.trim()
                    val validName = trimmedName.isNotEmpty()
                    val validPhone = BalanceCalculator.isValidPhone(trimmedPhone)
                    nameError = if (!validName) ctx.getString(R.string.error_name_required) else null
                    phoneError = if (!validPhone) ctx.getString(R.string.error_phone_invalid) else null
                    if (validName && validPhone) {
                        onSave(trimmedName, trimmedPhone)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_customer_button")
            ) {
                Text(ctx.getString(if (isEdit) R.string.update else R.string.save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(ctx.getString(R.string.cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    ctx: Context,
    customerName: String,
    initialType: TransactionType,
    isUrdu: Boolean,
    existingTransaction: TransactionRecord? = null,
    onDismiss: () -> Unit,
    onSave: (type: TransactionType, amountPaisa: Long, note: String, timestamp: Long) -> Unit
) {
    val semantic = SmartKhataThemeExtras.semantic
    val isEdit = existingTransaction != null
    var selectedType by remember(existingTransaction, initialType) {
        mutableStateOf(existingTransaction?.type ?: initialType)
    }
    var amountInput by remember(existingTransaction) {
        mutableStateOf(
            existingTransaction?.let { BalanceCalculator.paisaToInputString(it.amountPaisa) } ?: ""
        )
    }
    var noteInput by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.note ?: "")
    }
    var selectedTimestamp by remember(existingTransaction) {
        mutableLongStateOf(existingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var amountError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var pendingConfirmAmount by remember { mutableStateOf<Long?>(null) }

    val accentColor = if (selectedType == TransactionType.UDHAAR) semantic.udhaar else semantic.jama

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { chosen ->
                            selectedTimestamp = chosen
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(ctx.getString(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(ctx.getString(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    pendingConfirmAmount?.let { confirmedAmount ->
        val typeLabel = ctx.getString(
            if (selectedType == TransactionType.UDHAAR) R.string.udhaar_label else R.string.jama_label
        )
        val formatted = BalanceCalculator.formatPkr(confirmedAmount, ctx.getString(R.string.currency_code))
        ConfirmActionDialog(
            title = ctx.getString(R.string.confirm_edit_title),
            message = ctx.getString(R.string.confirm_edit_message, typeLabel, formatted),
            confirmLabel = ctx.getString(R.string.confirm),
            cancelLabel = ctx.getString(R.string.cancel),
            isDestructive = false,
            onDismiss = { pendingConfirmAmount = null },
            onConfirm = {
                pendingConfirmAmount = null
                onSave(selectedType, confirmedAmount, noteInput.trim(), selectedTimestamp)
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(
                    text = when {
                        isEdit -> ctx.getString(R.string.edit_entry_title)
                        selectedType == TransactionType.UDHAAR -> ctx.getString(R.string.add_udhaar_title)
                        else -> ctx.getString(R.string.add_jama_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = customerName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Udhaar / Jama toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isUdhaar = selectedType == TransactionType.UDHAAR
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedType = TransactionType.UDHAAR }
                            .testTag("type_udhaar_toggle"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isUdhaar) semantic.udhaar else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isUdhaar) null else BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = ctx.getString(R.string.udhaar_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isUdhaar) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val isJama = selectedType == TransactionType.JAMA
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedType = TransactionType.JAMA }
                            .testTag("type_jama_toggle"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isJama) semantic.jama else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (isJama) null else BorderStroke(1.dp, semantic.cardBorder)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = ctx.getString(R.string.jama_label),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (isJama) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = ctx.getString(
                        if (selectedType == TransactionType.UDHAAR) R.string.udhaar_helper else R.string.jama_helper
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        if (amountError != null) amountError = null
                    },
                    label = { Text(ctx.getString(R.string.amount_label)) },
                    placeholder = { Text(ctx.getString(R.string.amount_hint)) },
                    prefix = {
                        Text(
                            text = "${ctx.getString(R.string.currency_prefix)} ",
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    },
                    singleLine = true,
                    isError = amountError != null,
                    supportingText = amountError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    textStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_amount_input")
                )

                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it },
                    label = { Text(ctx.getString(R.string.note_label)) },
                    placeholder = { Text(ctx.getString(R.string.note_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transaction_note_input")
                )

                // Date selector row
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDatePicker = true }
                        .testTag("transaction_date_picker"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, semantic.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = BalanceCalculator.formatDate(selectedTimestamp, isUrdu),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = ctx.getString(R.string.change_date),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paisa = BalanceCalculator.parseAmountToPaisa(amountInput)
                    if (paisa == null) {
                        amountError = ctx.getString(R.string.error_amount_invalid)
                    } else if (isEdit) {
                        pendingConfirmAmount = paisa
                    } else {
                        onSave(selectedType, paisa, noteInput.trim(), selectedTimestamp)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("save_transaction_button")
            ) {
                Text(ctx.getString(if (isEdit) R.string.update else R.string.save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(ctx.getString(R.string.cancel))
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    isDestructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semantic = SmartKhataThemeExtras.semantic
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) semantic.udhaar else MaterialTheme.colorScheme.primary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_dialog_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.height(48.dp)
            ) {
                Text(cancelLabel)
            }
        }
    )
}

@Composable
fun PickCustomerDialog(
    ctx: Context,
    customers: List<CustomerSummary>,
    actionType: TransactionType,
    onDismiss: () -> Unit,
    onSelect: (CustomerSummary) -> Unit
) {
    val semantic = SmartKhataThemeExtras.semantic
    val title = ctx.getString(
        if (actionType == TransactionType.UDHAAR) R.string.add_udhaar_title else R.string.add_jama_title
    )
    val accent = if (actionType == TransactionType.UDHAAR) semantic.udhaar else semantic.jama

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = accent)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = ctx.getString(R.string.pick_customer_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            if (customers.isEmpty()) {
                Text(
                    text = ctx.getString(R.string.pick_customer_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(customers, key = { it.customer.id }) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(item) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CustomerAvatar(name = item.customer.name, size = 38.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.customer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.customer.phone,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(ctx.getString(R.string.close))
            }
        }
    )
}

@Composable
fun PdfExportOptionsDialog(
    ctx: Context,
    onDismiss: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = ctx.getString(R.string.pdf_options_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onSharePdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pdf_share_option")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(ctx.getString(R.string.pdf_option_share))
                }
                OutlinedButton(
                    onClick = onSavePdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("pdf_save_option")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(ctx.getString(R.string.pdf_option_save))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(ctx.getString(R.string.cancel))
            }
        }
    )
}

@Composable
fun RestoreBackupDialog(
    ctx: Context,
    payload: KhataBackupPayload,
    isUrdu: Boolean,
    onDismiss: () -> Unit,
    onChooseMode: (RestoreMode) -> Unit
) {
    val dateStr = BalanceCalculator.formatDateTime(payload.exportedAt, isUrdu)
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = ctx.getString(R.string.restore_confirm_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = ctx.getString(
                        R.string.restore_confirm_message,
                        payload.customers.size,
                        payload.transactions.size,
                        dateStr
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { onChooseMode(RestoreMode.MERGE) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restore_merge_button")
                ) {
                    Text(ctx.getString(R.string.restore_merge))
                }
                OutlinedButton(
                    onClick = { onChooseMode(RestoreMode.REPLACE) },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SmartKhataThemeExtras.semantic.udhaar
                    ),
                    border = BorderStroke(1.dp, SmartKhataThemeExtras.semantic.udhaarBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("restore_replace_button")
                ) {
                    Text(ctx.getString(R.string.restore_replace))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(ctx.getString(R.string.cancel))
            }
        }
    )
}

@Composable
fun EditShopNameDialog(
    ctx: Context,
    currentName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var input by remember(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = ctx.getString(R.string.edit_shop_name_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text(ctx.getString(R.string.settings_shop_name)) },
                placeholder = { Text(ctx.getString(R.string.default_shop_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shop_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(input.trim()) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text(ctx.getString(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(ctx.getString(R.string.cancel))
            }
        }
    )
}
