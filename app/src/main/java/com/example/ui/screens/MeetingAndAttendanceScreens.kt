package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClubMeeting
import com.example.data.model.MeetingStatus
import com.example.data.model.RolePermissions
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
import com.example.ui.theme.KrrsInfo
import com.example.ui.theme.KrrsNavy
import com.example.ui.theme.KrrsSecondaryText
import com.example.ui.theme.KrrsSuccess
import com.example.ui.theme.KrrsTurquoise
import com.example.ui.theme.KrrsWarning
import com.example.ui.theme.KrrsWhite
import com.example.ui.viewmodel.KrrsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MeetingsScreen(
    viewModel: KrrsViewModel,
    initialMeetingId: String? = null,
    onOpenAttendanceForMeeting: (String) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val canEdit = RolePermissions.canEditMeetings(role)
    val meetingsState by viewModel.meetingsState.collectAsStateWithLifecycle()
    val agendasState by viewModel.agendasState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()

    var selectedMeetingId by remember(initialMeetingId) { mutableStateOf(initialMeetingId) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, UPCOMING, PREVIOUS
    var showMeetingForm by remember { mutableStateOf(false) }
    var editingMeeting by remember { mutableStateOf<ClubMeeting?>(null) }

    val meetings = (meetingsState as? UiState.Success)?.data.orEmpty()
    val selectedMeeting = meetings.firstOrNull { it.id == selectedMeetingId }

    if (selectedMeeting != null) {
        val agendas = (agendasState as? UiState.Success)?.data.orEmpty()
            .filter { it.meetingId == selectedMeeting.id }
        val meetingAttendance = (attendanceState as? UiState.Success)?.data.orEmpty()
            .filter { it.meetingId == selectedMeeting.id }

        MeetingDetailScreen(
            meeting = selectedMeeting,
            agendas = agendas,
            attendanceCount = meetingAttendance.size,
            presentCount = meetingAttendance.count { it.statusEnum == AttendanceStatus.PRESENT },
            canEdit = canEdit,
            canMarkAttendance = RolePermissions.canMarkAttendance(role),
            onBack = { selectedMeetingId = null },
            onEditMeeting = {
                editingMeeting = selectedMeeting
                showMeetingForm = true
            },
            onSaveMinutes = { newMinutes, newStatus ->
                viewModel.saveMeeting(
                    meetingId = selectedMeeting.id,
                    title = selectedMeeting.title,
                    meetingDate = selectedMeeting.meetingDate,
                    meetingTime = selectedMeeting.meetingTime,
                    venue = selectedMeeting.venue,
                    agendaSummary = selectedMeeting.agendaSummary,
                    minutes = newMinutes,
                    status = newStatus
                )
            },
            onDeleteMeeting = {
                viewModel.deleteMeeting(selectedMeeting) { selectedMeetingId = null }
            },
            onAddAgenda = { title, presenter, notes ->
                viewModel.saveAgenda(
                    agendaId = null,
                    meetingId = selectedMeeting.id,
                    orderIndex = (agendas.size + 1).toLong(),
                    title = title,
                    presenter = presenter,
                    notes = notes,
                    completedStatus = false
                )
            },
            onToggleAgenda = { agenda -> viewModel.toggleAgendaCompleted(agenda) },
            onDeleteAgenda = { agendaId -> viewModel.deleteAgenda(agendaId) },
            onOpenAttendance = { onOpenAttendanceForMeeting(selectedMeeting.id) }
        )
    } else {
        Scaffold(
            containerColor = KrrsBackground,
            floatingActionButton = {
                if (canEdit) {
                    FloatingActionButton(
                        onClick = { editingMeeting = null; showMeetingForm = true },
                        containerColor = KrrsTurquoise,
                        contentColor = KrrsNavy,
                        modifier = Modifier.testTag("add_meeting_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Create Meeting")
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
                    title = "Meeting Management",
                    subtitle = "Schedules, Agendas & Minutes",
                    showBack = onBack != null,
                    onBackClick = { onBack?.invoke() }
                )

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("ALL" to "All Meetings", "UPCOMING" to "Upcoming", "PREVIOUS" to "Previous / Completed").forEach { (k, label) ->
                                item {
                                    FilterChip(
                                        selected = filterMode == k,
                                        onClick = { filterMode = k },
                                        label = { Text(label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = KrrsNavy,
                                            selectedLabelColor = KrrsWhite
                                        )
                                    )
                                }
                            }
                        }

                        when (val state = meetingsState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = KrrsNavy)
                                }
                            }
                            is UiState.Error -> {
                                Box(Modifier.padding(16.dp)) {
                                    KrrsEmptyState(
                                        icon = Icons.Default.Event,
                                        title = "Unable to Load Meetings",
                                        message = state.message
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val filtered = when (filterMode) {
                                    "UPCOMING" -> state.data.filter {
                                        it.statusEnum == MeetingStatus.SCHEDULED || it.statusEnum == MeetingStatus.ONGOING
                                    }
                                    "PREVIOUS" -> state.data.filter {
                                        it.statusEnum == MeetingStatus.COMPLETED || it.statusEnum == MeetingStatus.CANCELLED
                                    }
                                    else -> state.data
                                }

                                if (filtered.isEmpty()) {
                                    Box(Modifier.padding(16.dp)) {
                                        KrrsEmptyState(
                                            icon = Icons.Default.Event,
                                            title = "No Meetings Found",
                                            message = "Create a club meeting to manage agendas, minutes, and attendance.",
                                            actionLabel = if (canEdit) "Create Meeting" else null,
                                            onActionClick = if (canEdit) {
                                                { editingMeeting = null; showMeetingForm = true }
                                            } else null
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(filtered, key = { it.id }) { meeting ->
                                            val statusColor = when (meeting.statusEnum) {
                                                MeetingStatus.SCHEDULED -> KrrsInfo
                                                MeetingStatus.ONGOING -> KrrsTurquoise
                                                MeetingStatus.COMPLETED -> KrrsSuccess
                                                MeetingStatus.CANCELLED -> KrrsError
                                            }
                                            KrrsCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                onClick = { selectedMeetingId = meeting.id }
                                            ) {
                                                Column(modifier = Modifier.padding(14.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = meeting.meetingCode,
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontFamily = JetBrainsMonoFamily
                                                            ),
                                                            color = KrrsNavy,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        KrrsStatusPill(text = meeting.statusEnum.label, color = statusColor)
                                                    }
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = meeting.title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = KrrsDarkText,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Schedule, null, tint = KrrsSecondaryText, modifier = Modifier.size(15.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("${meeting.meetingDate} at ${meeting.meetingTime}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                                                    }
                                                    Spacer(modifier = Modifier.height(3.dp))
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.LocationOn, null, tint = KrrsSecondaryText, modifier = Modifier.size(15.dp))
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(meeting.venue, style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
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
            }
        }
    }

    if (showMeetingForm) {
        MeetingFormDialog(
            existing = editingMeeting,
            onDismiss = { showMeetingForm = false },
            onSave = { title, date, time, venue, agendaSum, minutes, status ->
                viewModel.saveMeeting(
                    meetingId = editingMeeting?.id,
                    title = title,
                    meetingDate = date,
                    meetingTime = time,
                    venue = venue,
                    agendaSummary = agendaSum,
                    minutes = minutes,
                    status = status
                ) {
                    showMeetingForm = false
                }
            }
        )
    }
}

@Composable
fun MeetingDetailScreen(
    meeting: ClubMeeting,
    agendas: List<com.example.data.model.MeetingAgenda>,
    attendanceCount: Int,
    presentCount: Int,
    canEdit: Boolean,
    canMarkAttendance: Boolean,
    onBack: () -> Unit,
    onEditMeeting: () -> Unit,
    onSaveMinutes: (String, MeetingStatus) -> Unit,
    onDeleteMeeting: () -> Unit,
    onAddAgenda: (String, String, String) -> Unit,
    onToggleAgenda: (com.example.data.model.MeetingAgenda) -> Unit,
    onDeleteAgenda: (String) -> Unit,
    onOpenAttendance: () -> Unit
) {
    BackHandler(onBack = onBack)

    var minutesDraft by remember(meeting.id, meeting.minutes) { mutableStateOf(meeting.minutes) }
    var statusDraft by remember(meeting.id, meeting.status) { mutableStateOf(meeting.statusEnum) }
    var showAddAgendaDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = meeting.title,
            subtitle = "${meeting.meetingCode} • ${meeting.meetingDate}",
            showBack = true,
            onBackClick = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Meeting Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            KrrsStatusPill(text = meeting.statusEnum.label, color = KrrsNavy)
                        }
                        Text("Date & Time: ${meeting.meetingDate} at ${meeting.meetingTime}", style = MaterialTheme.typography.bodyMedium)
                        Text("Venue: ${meeting.venue}", style = MaterialTheme.typography.bodyMedium)
                        if (meeting.agendaSummary.isNotBlank()) {
                            Text("Overview: ${meeting.agendaSummary}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        }
                        Text(
                            text = "Attendance Recorded: $presentCount Present / $attendanceCount Marked",
                            style = MaterialTheme.typography.labelMedium,
                            color = KrrsSuccess,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenAttendance,
                                colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.FactCheck, null, tint = KrrsTurquoise, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (canMarkAttendance) "Mark Attendance" else "View Attendance")
                            }
                            if (canEdit) {
                                OutlinedButton(
                                    onClick = onEditMeeting,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.Edit, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }
                    }
                }

                // Meeting Agendas
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Meeting Agendas (${agendas.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (canEdit) {
                                TextButton(onClick = { showAddAgendaDialog = true }) {
                                    Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Agenda")
                                }
                            }
                        }
                        if (agendas.isEmpty()) {
                            Text("No agenda items added yet.", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                        } else {
                            agendas.forEachIndexed { idx, ag ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = ag.completedStatus,
                                        onCheckedChange = { if (canEdit) onToggleAgenda(ag) },
                                        enabled = canEdit
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${idx + 1}. ${ag.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (ag.presenter.isNotBlank() || ag.notes.isNotBlank()) {
                                            Text(
                                                text = listOfNotNull(
                                                    ag.presenter.takeIf { it.isNotBlank() }?.let { "Lead: $it" },
                                                    ag.notes.takeIf { it.isNotBlank() }
                                                ).joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = KrrsSecondaryText
                                            )
                                        }
                                    }
                                    if (canEdit) {
                                        IconButton(onClick = { onDeleteAgenda(ag.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete agenda", tint = KrrsError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Meeting Minutes
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Meeting Minutes & Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (canEdit) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(MeetingStatus.entries) { st ->
                                    FilterChip(
                                        selected = statusDraft == st,
                                        onClick = { statusDraft = st },
                                        label = { Text(st.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = KrrsNavy,
                                            selectedLabelColor = KrrsWhite
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = minutesDraft,
                                onValueChange = { minutesDraft = it },
                                label = { Text("Official Minutes") },
                                minLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onSaveMinutes(minutesDraft, statusDraft) },
                                colors = ButtonDefaults.buttonColors(containerColor = KrrsTurquoise, contentColor = KrrsNavy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Save Minutes & Status", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                text = meeting.minutes.ifBlank { "No minutes recorded yet." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = KrrsDarkText
                            )
                        }
                    }
                }

                if (canEdit) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Delete, null, tint = KrrsError, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Meeting", color = KrrsError)
                    }
                }
            }
        }
    }

    if (showAddAgendaDialog) {
        var agTitle by remember { mutableStateOf("") }
        var agPresenter by remember { mutableStateOf("") }
        var agNotes by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddAgendaDialog = false },
            title = { Text("Add Agenda Item", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = agTitle,
                        onValueChange = { agTitle = it; err = null },
                        label = { Text("Agenda Title *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = agPresenter,
                        onValueChange = { agPresenter = it },
                        label = { Text("Presenter / PIC") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = agNotes,
                        onValueChange = { agNotes = it },
                        label = { Text("Notes") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err!!, color = KrrsError, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (agTitle.trim().length < 2) err = "Enter agenda title."
                        else {
                            onAddAgenda(agTitle, agPresenter, agNotes)
                            showAddAgendaDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy)
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAgendaDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        KrrsConfirmDeleteDialog(
            title = "Delete Meeting",
            message = "Delete '${meeting.title}'? This cannot be undone.",
            onConfirm = {
                showDeleteConfirm = false
                onDeleteMeeting()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
fun MeetingFormDialog(
    existing: ClubMeeting?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        date: String,
        time: String,
        venue: String,
        agendaSummary: String,
        minutes: String,
        status: MeetingStatus
    ) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableStateOf(existing?.meetingDate ?: today) }
    var time by remember { mutableStateOf(existing?.meetingTime ?: "20:00") }
    var venue by remember { mutableStateOf(existing?.venue ?: "") }
    var agendaSummary by remember { mutableStateOf(existing?.agendaSummary ?: "") }
    var minutes by remember { mutableStateOf(existing?.minutes ?: "") }
    var status by remember { mutableStateOf(existing?.statusEnum ?: MeetingStatus.SCHEDULED) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Schedule Meeting" else "Edit Meeting",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Meeting Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("meeting_title_input")
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it; errorMsg = null },
                    label = { Text("Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it; errorMsg = null },
                    label = { Text("Time (HH:mm) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = venue,
                    onValueChange = { venue = it; errorMsg = null },
                    label = { Text("Venue *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("meeting_venue_input")
                )
                OutlinedTextField(
                    value = agendaSummary,
                    onValueChange = { agendaSummary = it },
                    label = { Text("Agenda Overview") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(MeetingStatus.entries) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) }
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = KrrsError, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        title.trim().length < 2 -> errorMsg = "Enter a meeting title."
                        date.trim().length < 8 -> errorMsg = "Enter a valid date."
                        time.trim().length < 4 -> errorMsg = "Enter a valid time."
                        venue.trim().length < 2 -> errorMsg = "Enter a venue."
                        else -> onSave(title, date, time, venue, agendaSummary, minutes, status)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                modifier = Modifier.testTag("save_meeting_button")
            ) {
                Text("Save Meeting")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    viewModel: KrrsViewModel,
    initialMeetingId: String? = null,
    onBack: (() -> Unit)? = null
) {
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    if (!RolePermissions.canAccessAttendance(role)) {
        KrrsRestrictedScreen(
            moduleTitle = "Attendance Management",
            requiredRoles = "Administrator, Chairman, Secretary, or Committee Member",
            onBack = { onBack?.invoke() }
        )
        return
    }

    val canMark = RolePermissions.canMarkAttendance(role)
    val meetingsState by viewModel.meetingsState.collectAsStateWithLifecycle()
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()

    val meetings = (meetingsState as? UiState.Success)?.data.orEmpty()
    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val allAttendance = (attendanceState as? UiState.Success)?.data.orEmpty()

    var selectedTab by remember { mutableStateOf(0) } // 0 = Mark Attendance, 1 = History & Rates
    var selectedMeetingId by remember(initialMeetingId, meetings) {
        mutableStateOf(initialMeetingId ?: meetings.firstOrNull()?.id)
    }
    var meetingMenuOpen by remember { mutableStateOf(false) }

    val selectedMeeting = meetings.firstOrNull { it.id == selectedMeetingId }
    val existingByCompositeId = remember(allAttendance) {
        allAttendance.associateBy { AttendanceRecord.compositeId(it.meetingId, it.memberId) }
    }

    val draftStatuses = remember { mutableStateMapOf<String, AttendanceStatus>() }
    LaunchedEffect(selectedMeeting?.id, members, allAttendance) {
        draftStatuses.clear()
        val mtgId = selectedMeeting?.id ?: return@LaunchedEffect
        members.forEach { member ->
            val rec = existingByCompositeId[AttendanceRecord.compositeId(mtgId, member.id)]
            draftStatuses[member.id] = rec?.statusEnum ?: AttendanceStatus.PRESENT
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = "Attendance Management",
            subtitle = "Turnout Tracking & Participation Analytics",
            showBack = onBack != null,
            onBackClick = { onBack?.invoke() }
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = KrrsWhite,
            contentColor = KrrsNavy
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Mark Attendance") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("History & Rates") })
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (meetings.isEmpty() || members.isEmpty()) {
                        item {
                            KrrsEmptyState(
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                title = if (meetings.isEmpty()) "No Meetings Available" else "No Registered Members",
                                message = "Both scheduled meetings and registered club members are required to record attendance."
                            )
                        }
                    } else {
                        item {
                            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ExposedDropdownMenuBox(
                                        expanded = meetingMenuOpen,
                                        onExpandedChange = { meetingMenuOpen = !meetingMenuOpen }
                                    ) {
                                        OutlinedTextField(
                                            value = selectedMeeting?.let { "${it.meetingCode} • ${it.title} (${it.meetingDate})" }
                                                ?: "Select Meeting",
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text("Select Meeting") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = meetingMenuOpen) },
                                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                                        )
                                        ExposedDropdownMenu(
                                            expanded = meetingMenuOpen,
                                            onDismissRequest = { meetingMenuOpen = false }
                                        ) {
                                            meetings.forEach { m ->
                                                DropdownMenuItem(
                                                    text = { Text("${m.meetingCode} • ${m.title} (${m.meetingDate})") },
                                                    onClick = {
                                                        selectedMeetingId = m.id
                                                        meetingMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    val presentCount = draftStatuses.values.count { it == AttendanceStatus.PRESENT }
                                    val pct = if (members.isNotEmpty()) (presentCount * 100.0 / members.size) else 0.0
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Present: $presentCount / ${members.size} (${"%.1f".format(pct)}%)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = KrrsNavy,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (canMark) {
                                            TextButton(
                                                onClick = {
                                                    members.forEach { draftStatuses[it.id] = AttendanceStatus.PRESENT }
                                                }
                                            ) {
                                                Text("Mark All Present", color = KrrsTurquoise, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        items(members, key = { it.id }) { member ->
                            val currentStatus = draftStatuses[member.id] ?: AttendanceStatus.PRESENT
                            val alreadySaved = selectedMeeting?.let {
                                existingByCompositeId.containsKey(AttendanceRecord.compositeId(it.id, member.id))
                            } ?: false

                            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(member.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${member.membershipNumber} • ${member.position}", style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                                        }
                                        if (alreadySaved) {
                                            KrrsStatusPill(text = "Recorded", color = KrrsTurquoise)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        AttendanceStatus.entries.forEach { st ->
                                            val stColor = when (st) {
                                                AttendanceStatus.PRESENT -> KrrsSuccess
                                                AttendanceStatus.ABSENT -> KrrsError
                                                AttendanceStatus.EXCUSED -> KrrsWarning
                                            }
                                            FilterChip(
                                                selected = currentStatus == st,
                                                onClick = { if (canMark) draftStatuses[member.id] = st },
                                                enabled = canMark,
                                                label = { Text(st.label) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = stColor,
                                                    selectedLabelColor = KrrsWhite
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (canMark && selectedMeeting != null) {
                            item {
                                Button(
                                    onClick = {
                                        val entries = members.map { m ->
                                            m to (draftStatuses[m.id] ?: AttendanceStatus.PRESENT)
                                        }
                                        viewModel.saveBatchAttendance(
                                            meeting = selectedMeeting,
                                            entries = entries,
                                            existingByCompositeId = existingByCompositeId
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("save_attendance_button")
                                ) {
                                    Icon(Icons.Default.CheckCircle, null, tint = KrrsTurquoise)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Save Attendance Records", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                // History & Attendance Percentage Breakdown
                val totalRecords = allAttendance.size
                val presentRecords = allAttendance.count { it.statusEnum == AttendanceStatus.PRESENT }
                val overallPct = if (totalRecords > 0) (presentRecords * 100.0 / totalRecords) else 0.0

                LazyColumn(
                    modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KrrsStatCard(
                                title = "Overall Attendance",
                                value = "${"%.1f".format(overallPct)}%",
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                accentColor = KrrsSuccess,
                                isMono = true,
                                modifier = Modifier.weight(1f)
                            )
                            KrrsStatCard(
                                title = "Total Check-ins",
                                value = "$presentRecords / $totalRecords",
                                icon = Icons.Default.Event,
                                accentColor = KrrsNavy,
                                isMono = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (allAttendance.isEmpty()) {
                        item {
                            KrrsEmptyState(
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                title = "No Attendance History",
                                message = "Attendance records linked to meetings and members will appear here."
                            )
                        }
                    } else {
                        val groupedByMeeting = allAttendance.groupBy { it.meetingId }
                        items(groupedByMeeting.entries.toList(), key = { it.key }) { (_, recs) ->
                            val first = recs.first()
                            val p = recs.count { it.statusEnum == AttendanceStatus.PRESENT }
                            val rate = if (recs.isNotEmpty()) (p * 100.0 / recs.size) else 0.0
                            KrrsCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(first.meetingTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(first.meetingDate, style = MaterialTheme.typography.bodySmall, color = KrrsSecondaryText)
                                        }
                                        KrrsStatusPill(
                                            text = "$p/${recs.size} (${"%.0f".format(rate)}%)",
                                            color = KrrsNavy
                                        )
                                    }
                                    recs.take(5).forEach { r ->
                                        val c = when (r.statusEnum) {
                                            AttendanceStatus.PRESENT -> KrrsSuccess
                                            AttendanceStatus.ABSENT -> KrrsError
                                            AttendanceStatus.EXCUSED -> KrrsWarning
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("${r.membershipNumber} • ${r.memberName}", style = MaterialTheme.typography.bodySmall)
                                            Text(r.statusEnum.label, style = MaterialTheme.typography.labelSmall, color = c, fontWeight = FontWeight.SemiBold)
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
}
