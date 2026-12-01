package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PdfReportGenerator
import com.example.data.ReportType
import com.example.data.model.AttendanceStatus
import com.example.data.model.MemberStatus
import com.example.data.model.RolePermissions
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.signOut
import com.example.ui.components.KrrsCard
import com.example.ui.components.KrrsCurvedHeader
import com.example.ui.components.KrrsEmptyState
import com.example.ui.components.KrrsRestrictedScreen
import com.example.ui.components.KrrsStatusPill
import com.example.ui.theme.KrrsBackground
import com.example.ui.theme.KrrsDarkText
import com.example.ui.theme.KrrsError
import com.example.ui.theme.KrrsInfo
import com.example.ui.theme.KrrsNavy
import com.example.ui.theme.KrrsPurple
import com.example.ui.theme.KrrsSecondaryText
import com.example.ui.theme.KrrsSuccess
import com.example.ui.theme.KrrsTurquoise
import com.example.ui.theme.KrrsWarning
import com.example.ui.theme.KrrsWhite
import com.example.ui.viewmodel.KrrsViewModel

@Composable
fun UserManagementScreen(
    viewModel: KrrsViewModel,
    onBack: () -> Unit
) {
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    if (!RolePermissions.canAccessUserManagement(role)) {
        KrrsRestrictedScreen(
            moduleTitle = "User Management",
            requiredRoles = "Administrator",
            onBack = onBack
        )
        return
    }

    val usersState by viewModel.allUsers.collectAsStateWithLifecycle()
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = "User Management",
            subtitle = "Role-Based Access Control (RBAC)",
            showBack = true,
            onBackClick = onBack
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    KrrsCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("KRRS Role Matrix", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = KrrsNavy)
                            UserRole.entries.forEach { r ->
                                Text("• ${r.displayName}: ${r.shortDesc}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                            }
                        }
                    }
                }

                when (val state = usersState) {
                    is UiState.Loading -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = KrrsNavy)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            KrrsEmptyState(
                                icon = Icons.Default.AdminPanelSettings,
                                title = "Unable to Load Users",
                                message = state.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            item {
                                KrrsEmptyState(
                                    icon = Icons.Default.AdminPanelSettings,
                                    title = "No Registered Users",
                                    message = "Users appear here automatically after signing in with Google."
                                )
                            }
                        } else {
                            items(state.data, key = { it.uid }) { user ->
                                KrrsCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { editingUser = user }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(user.displayName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(user.email, style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                KrrsStatusPill(text = user.userRole.displayName, color = KrrsNavy)
                                                KrrsStatusPill(
                                                    text = if (user.activeStatus) "Active" else "Suspended",
                                                    color = if (user.activeStatus) KrrsSuccess else KrrsError
                                                )
                                            }
                                        }
                                        TextButton(onClick = { editingUser = user }) {
                                            Text("Assign", color = KrrsNavy, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingUser != null) {
        val u = editingUser!!
        var chosenRole by remember(u.uid) { mutableStateOf(u.userRole) }
        var isActive by remember(u.uid) { mutableStateOf(u.activeStatus) }

        AlertDialog(
            onDismissRequest = { editingUser = null },
            title = { Text("Manage ${u.displayName}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                    Text("Assigned Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = chosenRole == r,
                            onClick = { chosenRole = r },
                            label = { Text("${r.displayName} — ${r.shortDesc}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = KrrsNavy,
                                selectedLabelColor = KrrsWhite
                            )
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Account Active", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateUserRoleAndStatus(u, chosenRole, isActive)
                        editingUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy)
                ) { Text("Save Role") }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun ReportsScreen(
    viewModel: KrrsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    if (!RolePermissions.canAccessReports(role)) {
        KrrsRestrictedScreen(
            moduleTitle = "Reports",
            requiredRoles = "Administrator, Chairman, Secretary, or Treasurer",
            onBack = onBack
        )
        return
    }

    val members = (viewModel.membersState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val transactions = (viewModel.transactionsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val meetings = (viewModel.meetingsState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()
    val attendance = (viewModel.attendanceState.collectAsStateWithLifecycle().value as? UiState.Success)?.data.orEmpty()

    val canViewFinances = RolePermissions.canAccessFinances(role)
    val availableReports = remember(role) {
        ReportType.entries.filter { rt ->
            when (rt) {
                ReportType.FINANCIAL_SUMMARY, ReportType.INCOME_EXPENSE -> canViewFinances
                else -> true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = "Club Reports & PDF Export",
            subtitle = "Generate & Share Official KRRS Reports",
            showBack = true,
            onBackClick = onBack
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(availableReports, key = { it.name }) { report ->
                    val (icon, color, summaryLine) = when (report) {
                        ReportType.MEMBERSHIP -> Triple(
                            Icons.Default.Groups,
                            KrrsNavy,
                            "Total Registered: ${members.size} members"
                        )
                        ReportType.ACTIVE_INACTIVE -> {
                            val active = members.count { it.memberStatus == MemberStatus.ACTIVE }
                            Triple(
                                Icons.Default.Groups,
                                KrrsSuccess,
                                "Active: $active  •  Inactive: ${members.size - active}"
                            )
                        }
                        ReportType.FINANCIAL_SUMMARY -> {
                            val inc = transactions.filter { it.typeEnum != TransactionType.EXPENSE }.sumOf { it.amount }
                            val exp = transactions.filter { it.typeEnum == TransactionType.EXPENSE }.sumOf { it.amount }
                            Triple(
                                Icons.Default.AccountBalanceWallet,
                                KrrsTurquoise,
                                "Net Balance: RM ${"%.2f".format(inc - exp)} (${transactions.size} txns)"
                            )
                        }
                        ReportType.INCOME_EXPENSE -> {
                            val fees = transactions.filter { it.typeEnum == TransactionType.MEMBERSHIP_FEE }.sumOf { it.amount }
                            Triple(
                                Icons.Default.Assessment,
                                KrrsWarning,
                                "Membership Fees Collected: RM ${"%.2f".format(fees)}"
                            )
                        }
                        ReportType.MEETINGS -> Triple(
                            Icons.Default.Event,
                            KrrsInfo,
                            "Total Meetings: ${meetings.size}"
                        )
                        ReportType.ATTENDANCE -> {
                            val present = attendance.count { it.statusEnum == AttendanceStatus.PRESENT }
                            val pct = if (attendance.isNotEmpty()) (present * 100.0 / attendance.size) else 0.0
                            Triple(
                                Icons.AutoMirrored.Filled.FactCheck,
                                KrrsPurple,
                                "Present: $present / ${attendance.size} (${"%.1f".format(pct)}%)"
                            )
                        }
                    }

                    KrrsCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(report.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(report.subtitle, style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(summaryLine, style = MaterialTheme.typography.labelLarge, color = KrrsNavy, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    PdfReportGenerator.generateReportPdf(
                                        context = context,
                                        reportType = report,
                                        members = members,
                                        transactions = transactions,
                                        meetings = meetings,
                                        attendance = attendance
                                    ).onSuccess { pdfFile ->
                                        PdfReportGenerator.sharePdfFile(context, pdfFile, report.title)
                                        viewModel.emitMessage("PDF exported: ${pdfFile.name}")
                                    }.onFailure { err ->
                                        viewModel.emitMessage(err.localizedMessage ?: "Failed to generate PDF")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("export_pdf_${report.name}")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = KrrsTurquoise, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Export & Share PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: KrrsViewModel,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data

    var showEditProfileDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = "Settings & Profile",
            subtitle = "Account, Notifications & Application Info",
            showBack = onBack != null,
            onBackClick = { onBack?.invoke() }
        )

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // User Profile
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = KrrsNavy)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("User Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("Name: ${profile?.displayName ?: "KRRS Officer"}", style = MaterialTheme.typography.bodyMedium)
                        Text("Email: ${profile?.email ?: "-"}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        Text("Phone: ${profile?.phoneNumber?.ifBlank { "Not set" } ?: "Not set"}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Assigned Role:", style = MaterialTheme.typography.bodySmall)
                            KrrsStatusPill(text = role.displayName, color = KrrsNavy)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = { showEditProfileDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Edit Profile Details", color = KrrsNavy)
                        }
                    }
                }

                // Account Security & Password Management
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = KrrsTurquoise)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Account Security & Password", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "Your account is authenticated using Google Sign-In. Manage your password and 2-step verification securely through Google Account Security.",
                            style = MaterialTheme.typography.bodySmall,
                            color = KrrsSecondaryText
                        )
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://myaccount.google.com/security"))
                                context.startActivity(intent)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Manage Google Password & Security", color = KrrsNavy)
                        }
                    }
                }

                // Notification Settings
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = KrrsInfo)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Notification Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        SettingToggleRow("Meeting Reminders", prefs.meetingReminders) { checked ->
                            viewModel.setNotificationPrefs(checked, prefs.financeAlerts, prefs.announcementAlerts)
                        }
                        SettingToggleRow("Financial Alerts", prefs.financeAlerts) { checked ->
                            viewModel.setNotificationPrefs(prefs.meetingReminders, checked, prefs.announcementAlerts)
                        }
                        SettingToggleRow("Club Announcements", prefs.announcementAlerts) { checked ->
                            viewModel.setNotificationPrefs(prefs.meetingReminders, prefs.financeAlerts, checked)
                        }
                    }
                }

                // Application Information
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = KrrsNavy)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Application Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("KRRS Management System v1.0", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text("Kelab Ronda Roda Selangor (KRRS)", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        Text("Powered by Cloud Firestore & Google Identity RBAC", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                    }
                }

                // Logout Button
                Button(
                    onClick = { signOut(credentialManager, scope) },
                    colors = ButtonDefaults.buttonColors(containerColor = KrrsError, contentColor = KrrsWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("logout_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(profile?.displayName ?: "") }
        var phone by remember { mutableStateOf(profile?.phoneNumber ?: "") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; err = null },
                        label = { Text("Display Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err!!, color = KrrsError, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isBlank()) err = "Display name cannot be empty."
                        else {
                            viewModel.updateOwnProfile(
                                displayName = name,
                                phoneNumber = phone,
                                notificationsEnabled = profile?.notificationsEnabled ?: true
                            ) { showEditProfileDialog = false }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyMedium, color = KrrsDarkText)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
