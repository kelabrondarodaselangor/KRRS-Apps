package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.KrrsRepository
import com.example.data.PreferencesManager
import com.example.data.model.ActivityLog
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPriority
import com.example.data.model.AttendanceRecord
import com.example.data.model.AttendanceStatus
import com.example.data.model.ClubMeeting
import com.example.data.model.ClubMember
import com.example.data.model.FinancialTransaction
import com.example.data.model.Gender
import com.example.data.model.MeetingAgenda
import com.example.data.model.MeetingStatus
import com.example.data.model.MemberStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.RolePermissions
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardSummary(
    val totalMembers: Int = 0,
    val activeMembers: Int = 0,
    val inactiveMembers: Int = 0,
    val totalIncome: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalMembershipFees: Double = 0.0,
    val netBalance: Double = 0.0,
    val upcomingMeetingsCount: Int = 0
)

class KrrsViewModel(
    private val repository: KrrsRepository,
    private val preferencesManager: PreferencesManager,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val isBootstrapUser: Boolean =
        firebaseUser.isEmailVerified &&
            firebaseUser.email.equals(KrrsRepository.BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)

    val preferences: StateFlow<AppPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val currentUserProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeCurrentUserProfile(currentUserId)
            .toUiState("user profile")

    val currentRole: StateFlow<UserRole> = currentUserProfile
        .map { state ->
            when (state) {
                is UiState.Success -> {
                    val doc = state.data
                    if (doc != null) doc.userRole
                    else if (isBootstrapUser) UserRole.ADMINISTRATOR
                    else UserRole.COMMITTEE_MEMBER
                }
                else -> if (isBootstrapUser) UserRole.ADMINISTRATOR else UserRole.COMMITTEE_MEMBER
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = if (isBootstrapUser) UserRole.ADMINISTRATOR else UserRole.COMMITTEE_MEMBER
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val allUsers: StateFlow<UiState<List<UserProfile>>> = currentRole
        .flatMapLatest { role ->
            if (role == UserRole.ADMINISTRATOR || isBootstrapUser) {
                repository.observeAllUsers(currentUserId, isBootstrapUser)
                    .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load users"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val membersState: StateFlow<UiState<List<ClubMember>>> =
        repository.observeMembers(currentUserId).toUiState("members")

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val transactionsState: StateFlow<UiState<List<FinancialTransaction>>> = currentRole
        .flatMapLatest { role ->
            if (RolePermissions.canAccessFinances(role)) {
                repository.observeTransactions(currentUserId)
                    .map<List<FinancialTransaction>, UiState<List<FinancialTransaction>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load finances"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val meetingsState: StateFlow<UiState<List<ClubMeeting>>> =
        repository.observeMeetings(currentUserId).toUiState("meetings")

    val agendasState: StateFlow<UiState<List<MeetingAgenda>>> =
        repository.observeAgendas(currentUserId).toUiState("agendas")

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        repository.observeAttendance(currentUserId).toUiState("attendance")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements(currentUserId).toUiState("announcements")

    val activityLogsState: StateFlow<UiState<List<ActivityLog>>> =
        repository.observeActivityLogs(currentUserId).toUiState("activity logs")

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        membersState,
        transactionsState,
        meetingsState
    ) { mState, tState, mtgState ->
        val members = (mState as? UiState.Success)?.data.orEmpty()
        val txns = (tState as? UiState.Success)?.data.orEmpty()
        val meetings = (mtgState as? UiState.Success)?.data.orEmpty()

        val activeCount = members.count { it.memberStatus == MemberStatus.ACTIVE }
        val totalFees = txns.filter { it.typeEnum == TransactionType.MEMBERSHIP_FEE }.sumOf { it.amount }
        val totalIncome = txns.filter {
            it.typeEnum == TransactionType.INCOME || it.typeEnum == TransactionType.MEMBERSHIP_FEE
        }.sumOf { it.amount }
        val totalExpenses = txns.filter { it.typeEnum == TransactionType.EXPENSE }.sumOf { it.amount }
        val upcoming = meetings.count {
            it.statusEnum == MeetingStatus.SCHEDULED || it.statusEnum == MeetingStatus.ONGOING
        }

        DashboardSummary(
            totalMembers = members.size,
            activeMembers = activeCount,
            inactiveMembers = members.size - activeCount,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            totalMembershipFees = totalFees,
            netBalance = totalIncome - totalExpenses,
            upcomingMeetingsCount = upcoming
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardSummary())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(firebaseUser).onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to sync user profile")
            }
        }
    }

    private fun actorName(): String {
        val profile = (currentUserProfile.value as? UiState.Success)?.data
        return profile?.displayName?.takeIf { it.isNotBlank() }
            ?: firebaseUser.displayName?.takeIf { it.isNotBlank() }
            ?: "KRRS Officer"
    }

    private fun allClubUids(): List<String> {
        val users = (allUsers.value as? UiState.Success)?.data.orEmpty()
        return (users.filter { it.activeStatus }.map { it.uid } + currentUserId).distinct().take(50)
    }

    private fun financeClubUids(): List<String> {
        val users = (allUsers.value as? UiState.Success)?.data.orEmpty()
        val financeUsers = users.filter {
            it.activeStatus && RolePermissions.canAccessFinances(it.userRole)
        }.map { it.uid }
        return (financeUsers + currentUserId).distinct().take(50)
    }

    // --- MEMBER ACTIONS ---

    fun saveMember(
        memberId: String?,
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
        photoBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveMember(
                memberId = memberId,
                membershipNumber = membershipNumber,
                fullName = fullName,
                icNumber = icNumber,
                dateOfBirth = dateOfBirth,
                gender = gender,
                address = address,
                phoneNumber = phoneNumber,
                email = email,
                membershipDate = membershipDate,
                status = status,
                position = position,
                photoBase64 = photoBase64,
                actorName = actorName(),
                authorizedUids = allClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (memberId == null) "Member registered successfully" else "Member updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Unable to save member")
            }
        }
    }

    fun toggleMemberStatus(member: ClubMember) {
        viewModelScope.launch {
            _isBusy.value = true
            val nextStatus = if (member.memberStatus == MemberStatus.ACTIVE) {
                MemberStatus.INACTIVE
            } else {
                MemberStatus.ACTIVE
            }
            val res = repository.toggleMemberStatus(member, nextStatus, actorName(), allClubUids())
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("${member.fullName} is now ${nextStatus.label}")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update status")
            }
        }
    }

    fun deleteMember(member: ClubMember, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteMember(member, actorName(), allClubUids())
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Member deleted")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete member")
            }
        }
    }

    // --- FINANCIAL ACTIONS ---

    fun saveTransaction(
        transactionId: String?,
        transactionDate: String,
        transactionType: TransactionType,
        description: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        memberId: String?,
        remarks: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTransaction(
                transactionId = transactionId,
                transactionDate = transactionDate,
                transactionType = transactionType,
                description = description,
                amount = amount,
                paymentMethod = paymentMethod,
                memberId = memberId,
                remarks = remarks,
                actorName = actorName(),
                financeAuthorizedUids = financeClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (transactionId == null) "Transaction recorded" else "Transaction updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save transaction")
            }
        }
    }

    fun deleteTransaction(transaction: FinancialTransaction) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteTransaction(transaction, actorName(), financeClubUids())
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Transaction deleted")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete transaction")
            }
        }
    }

    // --- MEETING & AGENDA ACTIONS ---

    fun saveMeeting(
        meetingId: String?,
        title: String,
        meetingDate: String,
        meetingTime: String,
        venue: String,
        agendaSummary: String,
        minutes: String,
        status: MeetingStatus,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveMeeting(
                meetingId = meetingId,
                title = title,
                meetingDate = meetingDate,
                meetingTime = meetingTime,
                venue = venue,
                agendaSummary = agendaSummary,
                minutes = minutes,
                status = status,
                actorName = actorName(),
                authorizedUids = allClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit(if (meetingId == null) "Meeting scheduled" else "Meeting updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save meeting")
            }
        }
    }

    fun deleteMeeting(meeting: ClubMeeting, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deleteMeeting(meeting, actorName(), allClubUids())
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Meeting deleted")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete meeting")
            }
        }
    }

    fun saveAgenda(
        agendaId: String?,
        meetingId: String,
        orderIndex: Long,
        title: String,
        presenter: String,
        notes: String,
        completedStatus: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAgenda(
                agendaId = agendaId,
                meetingId = meetingId,
                orderIndex = orderIndex,
                title = title,
                presenter = presenter,
                notes = notes,
                completedStatus = completedStatus,
                authorizedUids = allClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Agenda item saved")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save agenda")
            }
        }
    }

    fun toggleAgendaCompleted(agenda: MeetingAgenda) {
        saveAgenda(
            agendaId = agenda.id,
            meetingId = agenda.meetingId,
            orderIndex = agenda.orderIndex,
            title = agenda.title,
            presenter = agenda.presenter,
            notes = agenda.notes,
            completedStatus = !agenda.completedStatus
        )
    }

    fun deleteAgenda(agendaId: String) {
        viewModelScope.launch {
            repository.deleteAgenda(agendaId).onSuccess {
                _events.tryEmit("Agenda removed")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete agenda")
            }
        }
    }

    // --- ATTENDANCE ACTIONS ---

    fun saveBatchAttendance(
        meeting: ClubMeeting,
        entries: List<Pair<ClubMember, AttendanceStatus>>,
        existingByCompositeId: Map<String, AttendanceRecord>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.markBatchAttendance(
                meeting = meeting,
                entries = entries,
                existingByCompositeId = existingByCompositeId,
                actorName = actorName(),
                authorizedUids = allClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Attendance saved for ${meeting.title}")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to save attendance")
            }
        }
    }

    // --- ANNOUNCEMENTS & SETTINGS ---

    fun postAnnouncement(
        title: String,
        message: String,
        priority: AnnouncementPriority,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.postAnnouncement(title, message, priority, actorName(), allClubUids())
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Announcement published")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to publish announcement")
            }
        }
    }

    fun deleteAnnouncement(id: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(id).onSuccess {
                _events.tryEmit("Announcement deleted")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to delete announcement")
            }
        }
    }

    fun updateOwnProfile(
        displayName: String,
        phoneNumber: String,
        notificationsEnabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateOwnProfile(
                uid = currentUserId,
                displayName = displayName,
                phoneNumber = phoneNumber,
                notificationsEnabled = notificationsEnabled
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Profile updated")
                onSuccess()
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update profile")
            }
        }
    }

    fun updateUserRoleAndStatus(
        targetUser: UserProfile,
        newRole: UserRole,
        activeStatus: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateUserRoleAndStatus(
                targetUserId = targetUser.uid,
                newRole = newRole,
                activeStatus = activeStatus,
                adminUids = targetUser.adminUids,
                actorName = actorName(),
                authorizedUids = allClubUids()
            )
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Updated ${targetUser.displayName} to ${newRole.displayName}")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to update user role")
            }
        }
    }

    fun setNotificationPrefs(meetingReminders: Boolean, financeAlerts: Boolean, announcementAlerts: Boolean) {
        viewModelScope.launch {
            preferencesManager.setMeetingReminders(meetingReminders)
            preferencesManager.setFinanceAlerts(financeAlerts)
            preferencesManager.setAnnouncementAlerts(announcementAlerts)
            _events.tryEmit("Notification preferences saved")
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    private companion object {
        const val TAG = "KrrsViewModel"
    }
}
