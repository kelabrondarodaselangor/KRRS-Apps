package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ClubMember
import com.example.data.model.Gender
import com.example.data.model.MemberStatus
import com.example.data.model.RolePermissions
import com.example.data.model.UiState
import com.example.ui.components.KrrsCard
import com.example.ui.components.KrrsConfirmDeleteDialog
import com.example.ui.components.KrrsCurvedHeader
import com.example.ui.components.KrrsEmptyState
import com.example.ui.components.KrrsStatusPill
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.KrrsBackground
import com.example.ui.theme.KrrsDarkText
import com.example.ui.theme.KrrsError
import com.example.ui.theme.KrrsGrey
import com.example.ui.theme.KrrsNavy
import com.example.ui.theme.KrrsSecondaryText
import com.example.ui.theme.KrrsSuccess
import com.example.ui.theme.KrrsTurquoise
import com.example.ui.theme.KrrsTurquoiseSoft
import com.example.ui.theme.KrrsWarning
import com.example.ui.theme.KrrsWhite
import com.example.ui.viewmodel.KrrsViewModel
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemberDirectoryScreen(
    viewModel: KrrsViewModel,
    onBack: (() -> Unit)? = null
) {
    val membersState by viewModel.membersState.collectAsStateWithLifecycle()
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val canEdit = RolePermissions.canEditMembers(role)

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<MemberStatus?>(null) }
    var selectedMember by remember { mutableStateOf<ClubMember?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<ClubMember?>(null) }

    if (selectedMember != null) {
        val freshMember = ((membersState as? UiState.Success)?.data.orEmpty()
            .firstOrNull { it.id == selectedMember!!.id }) ?: selectedMember!!
        MemberDetailScreen(
            member = freshMember,
            canEdit = canEdit,
            onBack = { selectedMember = null },
            onEdit = {
                editingMember = freshMember
                showFormDialog = true
            },
            onToggleStatus = { viewModel.toggleMemberStatus(freshMember) },
            onDelete = {
                viewModel.deleteMember(freshMember) { selectedMember = null }
            }
        )
    } else {
        Scaffold(
            containerColor = KrrsBackground,
            floatingActionButton = {
                if (canEdit) {
                    FloatingActionButton(
                        onClick = {
                            editingMember = null
                            showFormDialog = true
                        },
                        containerColor = KrrsTurquoise,
                        contentColor = KrrsNavy,
                        modifier = Modifier.testTag("add_member_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Register Member")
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
                    title = "Member Directory",
                    subtitle = "Kelab Ronda Roda Selangor",
                    showBack = onBack != null,
                    onBackClick = { onBack?.invoke() }
                ) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, ID, IC, or position...", color = KrrsGrey) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = KrrsNavy) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(KrrsWhite)
                            .testTag("member_search_input")
                    )
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Column(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = statusFilter == null,
                                    onClick = { statusFilter = null },
                                    label = { Text("All Members") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KrrsNavy,
                                        selectedLabelColor = KrrsWhite
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = statusFilter == MemberStatus.ACTIVE,
                                    onClick = { statusFilter = MemberStatus.ACTIVE },
                                    label = { Text("Active") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KrrsSuccess,
                                        selectedLabelColor = KrrsWhite
                                    )
                                )
                            }
                            item {
                                FilterChip(
                                    selected = statusFilter == MemberStatus.INACTIVE,
                                    onClick = { statusFilter = MemberStatus.INACTIVE },
                                    label = { Text("Inactive") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = KrrsWarning,
                                        selectedLabelColor = KrrsWhite
                                    )
                                )
                            }
                        }

                        when (val state = membersState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = KrrsNavy)
                                }
                            }
                            is UiState.Error -> {
                                Box(Modifier.padding(16.dp)) {
                                    KrrsEmptyState(
                                        icon = Icons.Default.Groups,
                                        title = "Unable to Load Members",
                                        message = state.message
                                    )
                                }
                            }
                            is UiState.Success -> {
                                val filtered = state.data.filter { member ->
                                    val matchesStatus = statusFilter == null || member.memberStatus == statusFilter
                                    val q = searchQuery.trim().lowercase()
                                    val matchesQuery = q.isEmpty() ||
                                        member.fullName.lowercase().contains(q) ||
                                        member.membershipNumber.lowercase().contains(q) ||
                                        member.position.lowercase().contains(q) ||
                                        member.phoneNumber.lowercase().contains(q)
                                    matchesStatus && matchesQuery
                                }

                                if (filtered.isEmpty()) {
                                    Box(Modifier.padding(16.dp)) {
                                        KrrsEmptyState(
                                            icon = Icons.Default.Groups,
                                            title = if (state.data.isEmpty()) "No Registered Members" else "No Matching Members",
                                            message = if (state.data.isEmpty()) {
                                                "Tap + to register the first Kelab Ronda Roda Selangor member."
                                            } else {
                                                "Try adjusting your search query or status filter."
                                            },
                                            actionLabel = if (canEdit && state.data.isEmpty()) "Register Member" else null,
                                            onActionClick = if (canEdit && state.data.isEmpty()) {
                                                { editingMember = null; showFormDialog = true }
                                            } else null
                                        )
                                    }
                                } else {
                                    LazyColumn(
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        items(filtered, key = { it.id }) { member ->
                                            KrrsCard(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("member_card_${member.membershipNumber}"),
                                                onClick = { selectedMember = member }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    MemberAvatar(
                                                        fullName = member.fullName,
                                                        photoBase64 = member.photoBase64,
                                                        size = 50.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = member.fullName,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = KrrsDarkText,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = member.membershipNumber,
                                                            style = MaterialTheme.typography.labelMedium.copy(
                                                                fontFamily = JetBrainsMonoFamily
                                                            ),
                                                            color = KrrsNavy
                                                        )
                                                        Text(
                                                            text = "${member.position} • ${member.phoneNumber}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = KrrsSecondaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    KrrsStatusPill(
                                                        text = member.memberStatus.label,
                                                        color = if (member.memberStatus == MemberStatus.ACTIVE) KrrsSuccess else KrrsWarning
                                                    )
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

    if (showFormDialog) {
        MemberFormDialog(
            existing = editingMember,
            onDismiss = { showFormDialog = false },
            onSave = { no, name, ic, dob, gender, addr, phone, email, joined, status, pos, photo ->
                viewModel.saveMember(
                    memberId = editingMember?.id,
                    membershipNumber = no,
                    fullName = name,
                    icNumber = ic,
                    dateOfBirth = dob,
                    gender = gender,
                    address = addr,
                    phoneNumber = phone,
                    email = email,
                    membershipDate = joined,
                    status = status,
                    position = pos,
                    photoBase64 = photo
                ) {
                    showFormDialog = false
                }
            }
        )
    }
}

@Composable
fun MemberDetailScreen(
    member: ClubMember,
    canEdit: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showDigitalCard by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KrrsBackground)
    ) {
        KrrsCurvedHeader(
            title = member.fullName,
            subtitle = member.membershipNumber,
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
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MemberAvatar(
                            fullName = member.fullName,
                            photoBase64 = member.photoBase64,
                            size = 84.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleLarge,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = member.position,
                            style = MaterialTheme.typography.bodyMedium,
                            color = KrrsSecondaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            KrrsStatusPill(text = member.membershipNumber, color = KrrsNavy)
                            KrrsStatusPill(
                                text = member.memberStatus.label,
                                color = if (member.memberStatus == MemberStatus.ACTIVE) KrrsSuccess else KrrsWarning
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { showDigitalCard = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KrrsNavy,
                                contentColor = KrrsWhite
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("digital_card_button")
                        ) {
                            Icon(Icons.Default.CreditCard, contentDescription = null, tint = KrrsTurquoise)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("View Digital Membership Card")
                        }
                    }
                }

                KrrsCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Member Information",
                            style = MaterialTheme.typography.titleMedium,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        MemberInfoRow(Icons.Default.Badge, "IC Number", member.icNumber)
                        MemberInfoRow(Icons.Default.Person, "Gender & DOB", "${member.memberGender.label} • ${member.dateOfBirth.ifBlank { "-" }}")
                        MemberInfoRow(Icons.Default.Phone, "Phone", member.phoneNumber)
                        MemberInfoRow(Icons.Default.Email, "Email", member.email.ifBlank { "-" })
                        MemberInfoRow(Icons.Default.Home, "Address", member.address.ifBlank { "-" })
                        MemberInfoRow(Icons.Default.CreditCard, "Member Since", member.membershipDate)
                    }
                }

                if (canEdit) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleStatus,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                if (member.memberStatus == MemberStatus.ACTIVE) "Deactivate" else "Activate",
                                color = KrrsNavy
                            )
                        }
                        Button(
                            onClick = onEdit,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = KrrsTurquoise, contentColor = KrrsNavy)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = KrrsError, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete Member Record", color = KrrsError)
                    }
                }
            }
        }
    }

    if (showDigitalCard) {
        DigitalMembershipCardDialog(member = member, onDismiss = { showDigitalCard = false })
    }
    if (showDeleteConfirm) {
        KrrsConfirmDeleteDialog(
            title = "Delete Member",
            message = "Are you sure you want to permanently remove ${member.fullName} (${member.membershipNumber})?",
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun MemberInfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null, tint = KrrsTurquoise, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = KrrsSecondaryText)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = KrrsDarkText, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun DigitalMembershipCardDialog(
    member: ClubMember,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = KrrsWhite,
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(215.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_krrs_banner),
                        contentDescription = "KRRS Card Background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_krrs_emblem),
                                    contentDescription = "KRRS Crest",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(KrrsWhite)
                                        .border(1.dp, KrrsTurquoise, RoundedCornerShape(8.dp))
                                        .padding(2.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "KELAB RONDA RODA SELANGOR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KrrsTurquoise,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "OFFICIAL DIGITAL MEMBER ID",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KrrsWhite.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            KrrsStatusPill(
                                text = member.memberStatus.label,
                                color = if (member.memberStatus == MemberStatus.ACTIVE) KrrsTurquoise else KrrsWarning
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            MemberAvatar(
                                fullName = member.fullName,
                                photoBase64 = member.photoBase64,
                                size = 56.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = KrrsWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = member.position,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = KrrsWhite.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = member.membershipNumber,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFamily
                                    ),
                                    color = KrrsTurquoise,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "JOINED: ${member.membershipDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = KrrsWhite.copy(alpha = 0.75f)
                            )
                            Text(
                                text = "SELANGOR, MY",
                                style = MaterialTheme.typography.labelSmall,
                                color = KrrsWhite.copy(alpha = 0.75f)
                            )
                        }
                    }
                }

                // Deterministic QR Verification Matrix & Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val seed = "${member.membershipNumber}|${member.fullName}|${member.id}"
                    VerificationMatrixCanvas(seed = seed, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Digital Verification Code",
                            style = MaterialTheme.typography.labelMedium,
                            color = KrrsDarkText,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Valid for official KRRS events & meeting check-ins.",
                            style = MaterialTheme.typography.bodySmall,
                            color = KrrsSecondaryText
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = KrrsNavy, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerificationMatrixCanvas(seed: String, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .background(KrrsWhite, RoundedCornerShape(8.dp))
            .border(1.dp, KrrsNavy.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
            .padding(6.dp)
    ) {
        val grid = 9
        val cellW = size.width / grid
        val cellH = size.height / grid
        val hash = seed.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val isCorner = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                val bit = if (isCorner) {
                    (r == 0 || r == 2 || r == grid - 1 || r == grid - 3 || c == 0 || c == 2 || c == grid - 1 || c == grid - 3) ||
                        (r == 1 && c == 1) || (r == 1 && c == grid - 2) || (r == grid - 2 && c == 1)
                } else {
                    (((hash xor (r * 31 + c * 17)) ushr ((r + c) % 16)) and 1) == 1
                }
                if (bit) {
                    drawRect(
                        color = KrrsNavy,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW * 0.9f, cellH * 0.9f)
                    )
                }
            }
        }
    }
}

@Composable
fun MemberFormDialog(
    existing: ClubMember?,
    onDismiss: () -> Unit,
    onSave: (
        membershipNumber: String,
        fullName: String,
        icNumber: String,
        dateOfBirth: String,
        gender: Gender,
        address: String,
        phoneNumber: String,
        email: String,
        membershipDate: String,
        status: MemberStatus,
        position: String,
        photoBase64: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }

    var membershipNumber by remember { mutableStateOf(existing?.membershipNumber ?: "KRRS-") }
    var fullName by remember { mutableStateOf(existing?.fullName ?: "") }
    var icNumber by remember { mutableStateOf(existing?.icNumber ?: "") }
    var dateOfBirth by remember { mutableStateOf(existing?.dateOfBirth ?: "") }
    var gender by remember { mutableStateOf(existing?.memberGender ?: Gender.MALE) }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var phoneNumber by remember { mutableStateOf(existing?.phoneNumber ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var membershipDate by remember { mutableStateOf(existing?.membershipDate ?: todayStr) }
    var activeStatus by remember { mutableStateOf((existing?.memberStatus ?: MemberStatus.ACTIVE) == MemberStatus.ACTIVE) }
    var position by remember { mutableStateOf(existing?.position ?: "Ordinary Member") }
    var photoBase64 by remember { mutableStateOf(existing?.photoBase64) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoBase64 = compressUriToBase64(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "Register New Member" else "Edit Member",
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(fullName = fullName, photoBase64 = photoBase64, size = 56.dp)
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }

                OutlinedTextField(
                    value = membershipNumber,
                    onValueChange = { membershipNumber = it; errorMsg = null },
                    label = { Text("Membership Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_no_input")
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMsg = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_name_input")
                )
                OutlinedTextField(
                    value = icNumber,
                    onValueChange = { icNumber = it; errorMsg = null },
                    label = { Text("IC Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_ic_input")
                )
                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    label = { Text("Date of Birth (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it; errorMsg = null },
                    label = { Text("Phone Number *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("member_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = membershipDate,
                    onValueChange = { membershipDate = it },
                    label = { Text("Membership Date (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = position,
                    onValueChange = { position = it; errorMsg = null },
                    label = { Text("Club Position *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active Membership", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = activeStatus, onCheckedChange = { activeStatus = it })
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
                        membershipNumber.trim().length < 2 -> errorMsg = "Enter a valid membership number."
                        fullName.trim().length < 2 -> errorMsg = "Enter member full name."
                        icNumber.trim().length < 6 -> errorMsg = "Enter a valid IC number."
                        phoneNumber.trim().length < 6 -> errorMsg = "Enter a valid phone number."
                        position.trim().length < 2 -> errorMsg = "Enter member position."
                        else -> onSave(
                            membershipNumber,
                            fullName,
                            icNumber,
                            dateOfBirth,
                            gender,
                            address,
                            phoneNumber,
                            email,
                            membershipDate,
                            if (activeStatus) MemberStatus.ACTIVE else MemberStatus.INACTIVE,
                            position,
                            photoBase64
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = KrrsNavy),
                modifier = Modifier.testTag("save_member_button")
            ) {
                Text("Save Member")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun compressUriToBase64(context: Context, uri: Uri): String? {
    return try {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val original = BitmapFactory.decodeStream(stream)
        stream.close()
        if (original == null) return null
        val maxDim = 180
        val ratio = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
        val w = (original.width * ratio).toInt().coerceAtLeast(1)
        val h = (original.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(original, w, h, true)
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 70, baos)
        Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
