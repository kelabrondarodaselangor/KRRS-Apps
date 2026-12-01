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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AnnouncementPriority
import com.example.data.model.MeetingStatus
import com.example.data.model.RolePermissions
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.KrrsCard
import com.example.ui.components.KrrsCurvedHeader
import com.example.ui.components.KrrsEmptyState
import com.example.ui.components.KrrsMenuTile
import com.example.ui.components.KrrsStatCard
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
import com.example.ui.theme.KrrsTurquoiseSoft
import com.example.ui.theme.KrrsWarning
import com.example.ui.theme.KrrsWhite
import com.example.ui.viewmodel.KrrsViewModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun DashboardScreen(
    viewModel: KrrsViewModel,
    onNavigateMembers: () -> Unit,
    onNavigateFinances: () -> Unit,
    onNavigateMeetings: () -> Unit,
    onNavigateAttendance: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateUserManagement: () -> Unit,
    onNavigateSettings: () -> Unit,
    onOpenMeetingDetail: (String) -> Unit
) {
    val profileState by viewModel.currentUserProfile.collectAsStateWithLifecycle()
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val meetingsState by viewModel.meetingsState.collectAsStateWithLifecycle()
    val logsState by viewModel.activityLogsState.collectAsStateWithLifecycle()

    val userName = (profileState as? UiState.Success)?.data?.displayName ?: "KRRS Officer"
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val upcomingMeetings = (meetingsState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.statusEnum == MeetingStatus.SCHEDULED || it.statusEnum == MeetingStatus.ONGOING }
    val logs = (logsState as? UiState.Success)?.data.orEmpty()

    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showPostAnnouncementDialog by remember { mutableStateOf(false) }

    val currencyFmt = remember {
        NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = userName,
            subtitle = "Welcome back • Kelab Ronda Roda Selangor",
            showLogo = true,
            notificationCount = announcements.size,
            onNotificationClick = { showNotificationsSheet = true },
            onProfileClick = onNavigateSettings
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = KrrsTurquoise.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = role.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = KrrsTurquoise,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "KRRS Management Portal",
                    style = MaterialTheme.typography.bodySmall,
                    color = KrrsWhite.copy(alpha = 0.8f)
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. Statistics 2x2 Cards
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Club Overview",
                            style = MaterialTheme.typography.titleMedium,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KrrsStatCard(
                                title = "Total Members",
                                value = summary.totalMembers.toString(),
                                icon = Icons.Default.Groups,
                                accentColor = KrrsNavy,
                                isMono = true,
                                modifier = Modifier.weight(1f)
                            )
                            KrrsStatCard(
                                title = "Active Members",
                                value = summary.activeMembers.toString(),
                                icon = Icons.Default.HowToReg,
                                accentColor = KrrsSuccess,
                                isMono = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KrrsStatCard(
                                title = "Inactive Members",
                                value = summary.inactiveMembers.toString(),
                                icon = Icons.Default.PersonOff,
                                accentColor = KrrsWarning,
                                isMono = true,
                                modifier = Modifier.weight(1f)
                            )
                            val balanceText = if (RolePermissions.canAccessFinances(role)) {
                                "RM ${currencyFmt.format(summary.netBalance)}"
                            } else {
                                "Restricted"
                            }
                            KrrsStatCard(
                                title = "Financial Balance",
                                value = balanceText,
                                icon = Icons.Default.AccountBalanceWallet,
                                accentColor = KrrsTurquoise,
                                isMono = RolePermissions.canAccessFinances(role),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Main Menu 6-Module Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Management Modules",
                            style = MaterialTheme.typography.titleMedium,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KrrsMenuTile(
                                title = "Member Management",
                                subtitle = "Directory, profiles & digital ID cards",
                                icon = Icons.Default.Groups,
                                accentColor = KrrsNavy,
                                isAllowed = RolePermissions.canAccessMembers(role),
                                testTag = "menu_members",
                                onClick = onNavigateMembers,
                                modifier = Modifier.weight(1f)
                            )
                            KrrsMenuTile(
                                title = "Financial Management",
                                subtitle = "Income, expenses & membership fees",
                                icon = Icons.Default.AccountBalanceWallet,
                                accentColor = KrrsTurquoise,
                                isAllowed = RolePermissions.canAccessFinances(role),
                                testTag = "menu_finances",
                                onClick = onNavigateFinances,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KrrsMenuTile(
                                title = "Meeting Management",
                                subtitle = "Schedules, agendas & minutes",
                                icon = Icons.Default.Event,
                                accentColor = KrrsInfo,
                                isAllowed = RolePermissions.canAccessMeetings(role),
                                testTag = "menu_meetings",
                                onClick = onNavigateMeetings,
                                modifier = Modifier.weight(1f)
                            )
                            KrrsMenuTile(
                                title = "Attendance",
                                subtitle = "Mark turnout & participation rates",
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                accentColor = KrrsSuccess,
                                isAllowed = RolePermissions.canAccessAttendance(role),
                                testTag = "menu_attendance",
                                onClick = onNavigateAttendance,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KrrsMenuTile(
                                title = "Reports",
                                subtitle = "PDF summaries & club analytics",
                                icon = Icons.Default.Assessment,
                                accentColor = KrrsWarning,
                                isAllowed = RolePermissions.canAccessReports(role),
                                testTag = "menu_reports",
                                onClick = onNavigateReports,
                                modifier = Modifier.weight(1f)
                            )
                            KrrsMenuTile(
                                title = "User Management",
                                subtitle = "Role assignments & access control",
                                icon = Icons.Default.AdminPanelSettings,
                                accentColor = KrrsPurple,
                                isAllowed = RolePermissions.canAccessUserManagement(role),
                                testTag = "menu_users",
                                onClick = onNavigateUserManagement,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Upcoming Meetings
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Upcoming Meetings",
                                style = MaterialTheme.typography.titleMedium,
                                color = KrrsDarkText,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onNavigateMeetings) {
                                Text("View All", color = KrrsNavy)
                            }
                        }

                        if (upcomingMeetings.isEmpty()) {
                            KrrsEmptyState(
                                icon = Icons.Default.Event,
                                title = "No Upcoming Meetings",
                                message = "Scheduled club meetings will appear here.",
                                actionLabel = if (RolePermissions.canEditMeetings(role)) "Schedule Meeting" else null,
                                onActionClick = if (RolePermissions.canEditMeetings(role)) onNavigateMeetings else null
                            )
                        } else {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(upcomingMeetings.take(5), key = { it.id }) { meeting ->
                                    KrrsCard(
                                        modifier = Modifier.width(260.dp),
                                        onClick = { onOpenMeetingDetail(meeting.id) }
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = meeting.meetingCode,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = KrrsNavy,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                KrrsStatusPill(
                                                    text = meeting.statusEnum.label,
                                                    color = KrrsInfo
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = meeting.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = KrrsDarkText,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = KrrsSecondaryText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "${meeting.meetingDate} • ${meeting.meetingTime}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = KrrsSecondaryText
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = KrrsSecondaryText,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = meeting.venue,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = KrrsSecondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Latest Announcements
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Latest Announcements",
                                style = MaterialTheme.typography.titleMedium,
                                color = KrrsDarkText,
                                fontWeight = FontWeight.Bold
                            )
                            if (RolePermissions.canPostAnnouncements(role)) {
                                TextButton(
                                    onClick = { showPostAnnouncementDialog = true },
                                    modifier = Modifier.testTag("post_announcement_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Post", color = KrrsNavy, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        if (announcements.isEmpty()) {
                            KrrsEmptyState(
                                icon = Icons.Default.Campaign,
                                title = "No Announcements Yet",
                                message = "Club notices and updates from the committee will appear here.",
                                actionLabel = if (RolePermissions.canPostAnnouncements(role)) "Post Announcement" else null,
                                onActionClick = if (RolePermissions.canPostAnnouncements(role)) {
                                    { showPostAnnouncementDialog = true }
                                } else null
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                announcements.take(4).forEach { ann ->
                                    val pillColor = when (ann.priorityEnum) {
                                        AnnouncementPriority.URGENT -> KrrsError
                                        AnnouncementPriority.IMPORTANT -> KrrsWarning
                                        AnnouncementPriority.NORMAL -> KrrsTurquoise
                                    }
                                    KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                KrrsStatusPill(text = ann.priorityEnum.label, color = pillColor)
                                                if (RolePermissions.canPostAnnouncements(role)) {
                                                    IconButton(
                                                        onClick = { viewModel.deleteAnnouncement(ann.id) },
                                                        modifier = Modifier.size(28.dp)
                                                    ) {
                                                        Icon(
                                                            Icons.Default.Delete,
                                                            contentDescription = "Delete announcement",
                                                            tint = KrrsSecondaryText,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = ann.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = KrrsDarkText,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = ann.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = KrrsSecondaryText
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "Posted by ${ann.authorName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = KrrsNavy
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Recent Activities
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Recent Activities",
                            style = MaterialTheme.typography.titleMedium,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        if (logs.isEmpty()) {
                            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.History, contentDescription = null, tint = KrrsSecondaryText)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = "No recent activity logged yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = KrrsSecondaryText
                                    )
                                }
                            }
                        } else {
                            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    logs.take(6).forEach { log ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(KrrsTurquoise)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = log.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = KrrsDarkText,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "${log.moduleEnum.label} • ${log.actorName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = KrrsSecondaryText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showNotificationsSheet) {
        AlertDialog(
            onDismissRequest = { showNotificationsSheet = false },
            title = { Text("Club Notifications & Feed", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (announcements.isEmpty() && logs.isEmpty()) {
                        Text("You're all caught up. No new notifications.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        announcements.take(3).forEach { ann ->
                            Surface(color = KrrsTurquoiseSoft, shape = RoundedCornerShape(10.dp)) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(ann.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                                    Text(ann.message, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        logs.take(3).forEach { log ->
                            Text("• ${log.description}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationsSheet = false }) { Text("Close") }
            }
        )
    }

    if (showPostAnnouncementDialog) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(AnnouncementPriority.NORMAL) }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPostAnnouncementDialog = false },
            title = { Text("Post Announcement", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it; error = null },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it; error = null },
                        label = { Text("Message") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnnouncementPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = KrrsNavy,
                                    selectedLabelColor = KrrsWhite
                                )
                            )
                        }
                    }
                    if (error != null) {
                        Text(error!!, color = KrrsError, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.trim().length < 2 || message.trim().length < 2) {
                            error = "Please enter both title and message."
                        } else {
                            viewModel.postAnnouncement(title, message, priority) {
                                showPostAnnouncementDialog = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy)
                ) {
                    Text("Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPostAnnouncementDialog = false }) { Text("Cancel") }
            }
        )
    }
}
