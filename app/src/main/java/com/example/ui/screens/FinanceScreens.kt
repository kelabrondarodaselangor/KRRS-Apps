package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ClubMember
import com.example.data.model.FinancialTransaction
import com.example.data.model.PaymentMethod
import com.example.data.model.RolePermissions
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.ui.components.KrrsCard
import com.example.ui.components.KrrsConfirmDeleteDialog
import com.example.ui.components.KrrsCurvedHeader
import com.example.ui.components.KrrsEmptyState
import com.example.ui.components.KrrsRestrictedScreen
import com.example.ui.components.KrrsStatCard
import com.example.ui.components.KrrsStatusPill
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrrsBackground
import com.example.ui.theme.KrrsDarkText
import com.example.ui.theme.KrrsError
import com.example.ui.theme.KrrsNavy
import com.example.ui.theme.KrrsSecondaryText
import com.example.ui.theme.KrrsSuccess
import com.example.ui.theme.KrrsTurquoise
import com.example.ui.theme.KrrsWhite
import com.example.ui.viewmodel.KrrsViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FinanceScreen(
    viewModel: KrrsViewModel,
    onBack: (() -> Unit)? = null
) {
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    if (!RolePermissions.canAccessFinances(role)) {
        KrrsRestrictedScreen(
            moduleTitle = "Financial Management",
            requiredRoles = "Administrator, Chairman, or Treasurer",
            onBack = { onBack?.invoke() }
        )
        return
    }

    val canEdit = RolePermissions.canEditFinances(role)
    val txnState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val members = (membersState as? UiState.Success)?.data.orEmpty()

    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var periodMode by remember { mutableStateOf("ALL") } // ALL, MONTHLY, ANNUAL
    var showFormDialog by remember { mutableStateOf(false) }
    var editingTxn by remember { mutableStateOf<FinancialTransaction?>(null) }
    var deletingTxn by remember { mutableStateOf<FinancialTransaction?>(null) }

    val fmt = remember {
        NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }
    val currentMonth = remember { SimpleDateFormat("yyyy-MM", Locale.US).format(Date()) }
    val currentYear = remember { SimpleDateFormat("yyyy", Locale.US).format(Date()) }

    Scaffold(
        containerColor = KrrsBackground,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { editingTxn = null; showFormDialog = true },
                    containerColor = KrrsTurquoise,
                    contentColor = KrrsNavy,
                    modifier = Modifier.testTag("add_transaction_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Record Transaction")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            KrrsCurvedHeader(
                title = "Financial Management",
                subtitle = "Income, Expenses & Membership Fees",
                showBack = onBack != null,
                onBackClick = { onBack?.invoke() }
            )

            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                when (val state = txnState) {
                    is UiState.Loading -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = KrrsNavy)
                        }
                    }
                    is UiState.Error -> {
                        Box(Modifier.padding(16.dp)) {
                            KrrsEmptyState(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = "Unable to Load Transactions",
                                message = state.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        val periodFiltered = when (periodMode) {
                            "MONTHLY" -> state.data.filter { it.monthKey == currentMonth }
                            "ANNUAL" -> state.data.filter { it.yearKey == currentYear }
                            else -> state.data
                        }
                        val filtered = periodFiltered.filter {
                            typeFilter == null || it.typeEnum == typeFilter
                        }
                        val totalIncome = periodFiltered
                            .filter { it.typeEnum == TransactionType.INCOME || it.typeEnum == TransactionType.MEMBERSHIP_FEE }
                            .sumOf { it.amount }
                        val totalExpense = periodFiltered
                            .filter { it.typeEnum == TransactionType.EXPENSE }
                            .sumOf { it.amount }
                        val balance = totalIncome - totalExpense

                        LazyColumn(
                            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("ALL" to "All Time", "MONTHLY" to "This Month ($currentMonth)", "ANNUAL" to "Annual ($currentYear)").forEach { (key, label) ->
                                            FilterChip(
                                                selected = periodMode == key,
                                                onClick = { periodMode = key },
                                                label = { Text(label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = KrrsNavy,
                                                    selectedLabelColor = KrrsWhite
                                                )
                                            )
                                        }
                                    }

                                    KrrsStatCard(
                                        title = "Current Club Balance",
                                        value = "RM ${fmt.format(balance)}",
                                        icon = Icons.Default.AccountBalanceWallet,
                                        accentColor = KrrsNavy,
                                        isMono = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        KrrsStatCard(
                                            title = "Total Income",
                                            value = "RM ${fmt.format(totalIncome)}",
                                            icon = Icons.Default.ArrowDownward,
                                            accentColor = KrrsSuccess,
                                            isMono = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        KrrsStatCard(
                                            title = "Total Expenses",
                                            value = "RM ${fmt.format(totalExpense)}",
                                            icon = Icons.Default.ArrowUpward,
                                            accentColor = KrrsError,
                                            isMono = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    item {
                                        FilterChip(
                                            selected = typeFilter == null,
                                            onClick = { typeFilter = null },
                                            label = { Text("All Types") }
                                        )
                                    }
                                    items(TransactionType.entries) { t ->
                                        FilterChip(
                                            selected = typeFilter == t,
                                            onClick = { typeFilter = t },
                                            label = { Text(t.label) }
                                        )
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item {
                                    KrrsEmptyState(
                                        icon = Icons.Default.Payments,
                                        title = "No Financial Transactions",
                                        message = "Recorded income, expenses, and membership fees will appear here.",
                                        actionLabel = if (canEdit) "Record Transaction" else null,
                                        onActionClick = if (canEdit) {
                                            { editingTxn = null; showFormDialog = true }
                                        } else null
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { txn ->
                                    val isExpense = txn.typeEnum == TransactionType.EXPENSE
                                    val amtColor = if (isExpense) KrrsError else KrrsSuccess
                                    val sign = if (isExpense) "-" else "+"

                                    KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    KrrsStatusPill(text = txn.typeEnum.label, color = amtColor)
                                                    Text(
                                                        text = txn.transactionCode,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = JetBrainsMonoFamily
                                                        ),
                                                        color = KrrsSecondaryText
                                                    )
                                                }
                                                Text(
                                                    text = "${sign}RM ${fmt.format(txn.amount)}",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = JetBrainsMonoFamily
                                                    ),
                                                    color = amtColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = txn.description,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = KrrsDarkText,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "${txn.transactionDate} • ${txn.paymentEnum.label} • By ${txn.recordedByName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = KrrsSecondaryText
                                            )
                                            if (txn.remarks.isNotBlank()) {
                                                Text(
                                                    text = "Remarks: ${txn.remarks}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = KrrsSecondaryText
                                                )
                                            }
                                            if (canEdit) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.End
                                                ) {
                                                    IconButton(onClick = { editingTxn = txn; showFormDialog = true }) {
                                                        Icon(Icons.Default.Edit, contentDescription = "Edit transaction", tint = KrrsNavy, modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { deletingTxn = txn }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Delete transaction", tint = KrrsError, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        TransactionFormDialog(
            existing = editingTxn,
            members = members,
            onDismiss = { showFormDialog = false },
            onSave = { date, type, desc, amount, method, memberId, remarks ->
                viewModel.saveTransaction(
                    transactionId = editingTxn?.id,
                    transactionDate = date,
                    transactionType = type,
                    description = desc,
                    amount = amount,
                    paymentMethod = method,
                    memberId = memberId,
                    remarks = remarks
                ) {
                    showFormDialog = false
                }
            }
        )
    }

    if (deletingTxn != null) {
        KrrsConfirmDeleteDialog(
            title = "Delete Transaction",
            message = "Delete ${deletingTxn!!.transactionCode} (RM ${fmt.format(deletingTxn!!.amount)})? This action cannot be undone.",
            onConfirm = {
                viewModel.deleteTransaction(deletingTxn!!)
                deletingTxn = null
            },
            onDismiss = { deletingTxn = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    existing: FinancialTransaction?,
    members: List<ClubMember>,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        type: TransactionType,
        description: String,
        amount: Double,
        method: PaymentMethod,
        memberId: String?,
        remarks: String
    ) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var date by remember { mutableStateOf(existing?.transactionDate ?: today) }
    var type by remember { mutableStateOf(existing?.typeEnum ?: TransactionType.INCOME) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var amountText by remember { mutableStateOf(existing?.amount?.toString() ?: "") }
    var method by remember { mutableStateOf(existing?.paymentEnum ?: PaymentMethod.BANK_TRANSFER) }
    var selectedMemberId by remember { mutableStateOf(existing?.memberId) }
    var remarks by remember { mutableStateOf(existing?.remarks ?: "") }
    var memberDropdownOpen by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Record Transaction" else "Edit Transaction",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Transaction Type", style = MaterialTheme.typography.labelMedium, color = KrrsSecondaryText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TransactionType.entries) { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KrrsNavy,
                                selectedLabelColor = KrrsWhite
                            )
                        )
                    }
                }

                if (type == TransactionType.MEMBERSHIP_FEE && members.isNotEmpty()) {
                    val selectedMemberName = members.firstOrNull { it.id == selectedMemberId }?.let {
                        "${it.membershipNumber} - ${it.fullName}"
                    } ?: "Select Member (Optional)"
                    ExposedDropdownMenuBox(
                        expanded = memberDropdownOpen,
                        onExpandedChange = { memberDropdownOpen = !memberDropdownOpen }
                    ) {
                        OutlinedTextField(
                            value = selectedMemberName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberDropdownOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = memberDropdownOpen,
                            onDismissRequest = { memberDropdownOpen = false }
                        ) {
                            members.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("${m.membershipNumber} - ${m.fullName}") },
                                    onClick = {
                                        selectedMemberId = m.id
                                        if (description.isBlank()) {
                                            description = "Membership Fee - ${m.fullName}"
                                        }
                                        memberDropdownOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it; errorMsg = null },
                    label = { Text("Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMsg = null },
                    label = { Text("Description *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("txn_description_input")
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it; errorMsg = null },
                    label = { Text("Amount (RM) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("txn_amount_input")
                )

                Text("Payment Method", style = MaterialTheme.typography.labelMedium, color = KrrsSecondaryText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentMethod.entries) { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = { method = pm },
                            label = { Text(pm.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = KrrsError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.trim().toDoubleOrNull()
                    when {
                        date.trim().length < 10 -> errorMsg = "Use YYYY-MM-DD date format."
                        description.trim().length < 2 -> errorMsg = "Enter a transaction description."
                        amount == null || amount <= 0.0 -> errorMsg = "Enter an amount greater than 0."
                        else -> onSave(date, type, description, amount, method, selectedMemberId, remarks)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                modifier = Modifier.testTag("save_txn_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
