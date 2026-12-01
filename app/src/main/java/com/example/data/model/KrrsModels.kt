package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class UserRole(val displayName: String, val shortDesc: String) {
    ADMINISTRATOR("Administrator", "Full system access & user management"),
    CHAIRMAN("Chairman", "Dashboard, members, meetings, reports & announcements"),
    SECRETARY("Secretary", "Members, meetings, agendas, minutes & attendance"),
    TREASURER("Treasurer", "Financial ledger, membership fees & financial reports"),
    COMMITTEE_MEMBER("Committee Member", "View dashboard, meetings & announcements");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: COMMITTEE_MEMBER
    }
}

object RolePermissions {
    fun canAccessMembers(role: UserRole): Boolean = true
    fun canEditMembers(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.SECRETARY)

    fun canAccessFinances(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.TREASURER)

    fun canEditFinances(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.TREASURER)

    fun canAccessMeetings(role: UserRole): Boolean = true
    fun canEditMeetings(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.SECRETARY)

    fun canAccessAttendance(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.SECRETARY, UserRole.COMMITTEE_MEMBER)

    fun canMarkAttendance(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.SECRETARY)

    fun canAccessReports(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.SECRETARY, UserRole.TREASURER)

    fun canAccessUserManagement(role: UserRole): Boolean =
        role == UserRole.ADMINISTRATOR

    fun canPostAnnouncements(role: UserRole): Boolean =
        role in setOf(UserRole.ADMINISTRATOR, UserRole.CHAIRMAN, UserRole.SECRETARY)
}

enum class MemberStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive");

    companion object {
        fun fromRaw(raw: String?): MemberStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class Gender(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): Gender =
            entries.firstOrNull { it.name == raw } ?: MALE
    }
}

enum class TransactionType(val label: String) {
    INCOME("Income"),
    EXPENSE("Expense"),
    MEMBERSHIP_FEE("Membership Fee");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: INCOME
    }
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    ONLINE_FPX("Online FPX"),
    DUITNOW_QR("DuitNow QR"),
    CHEQUE("Cheque");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: BANK_TRANSFER
    }
}

enum class MeetingStatus(val label: String) {
    SCHEDULED("Scheduled"),
    ONGOING("Ongoing"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): MeetingStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AttendanceStatus(val label: String) {
    PRESENT("Present"),
    ABSENT("Absent"),
    EXCUSED("Excused");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: PRESENT
    }
}

enum class AnnouncementPriority(val label: String) {
    NORMAL("Normal"),
    IMPORTANT("Important"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String?): AnnouncementPriority =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

enum class ActivityModule(val label: String) {
    MEMBERS("Members"),
    FINANCE("Finance"),
    MEETINGS("Meetings"),
    ATTENDANCE("Attendance"),
    USERS("Users"),
    ANNOUNCEMENTS("Announcements"),
    AUTH("Auth");

    companion object {
        fun fromRaw(raw: String?): ActivityModule =
            entries.firstOrNull { it.name == raw } ?: AUTH
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.COMMITTEE_MEMBER.name,
    val activeStatus: Boolean = true,
    val phoneNumber: String = "",
    val notificationsEnabled: Boolean = true,
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val userRole: UserRole get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class ClubMember(
    @DocumentId val id: String = "",
    val membershipNumber: String = "",
    val fullName: String = "",
    val icNumber: String = "",
    val dateOfBirth: String = "",
    val gender: String = Gender.MALE.name,
    val address: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val membershipDate: String = "",
    val status: String = MemberStatus.ACTIVE.name,
    val position: String = "Ordinary Member",
    val photoBase64: String? = null,
    val createdByUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val memberStatus: MemberStatus get() = MemberStatus.fromRaw(status)
    val memberGender: Gender get() = Gender.fromRaw(gender)
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val transactionCode: String = "",
    val transactionDate: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    val transactionType: String = TransactionType.INCOME.name,
    val description: String = "",
    val amount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.BANK_TRANSFER.name,
    val recordedByName: String = "",
    val recordedByUid: String = "",
    val memberId: String? = null,
    val remarks: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val typeEnum: TransactionType get() = TransactionType.fromRaw(transactionType)
    val paymentEnum: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class ClubMeeting(
    @DocumentId val id: String = "",
    val meetingCode: String = "",
    val title: String = "",
    val meetingDate: String = "",
    val meetingTime: String = "",
    val venue: String = "",
    val agendaSummary: String = "",
    val minutes: String = "",
    val status: String = MeetingStatus.SCHEDULED.name,
    val createdByUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: MeetingStatus get() = MeetingStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class MeetingAgenda(
    @DocumentId val id: String = "",
    val meetingId: String = "",
    val orderIndex: Long = 0L,
    val title: String = "",
    val presenter: String = "",
    val notes: String = "",
    val completedStatus: Boolean = false,
    val createdByUid: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val meetingId: String = "",
    val meetingTitle: String = "",
    val meetingDate: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val membershipNumber: String = "",
    val status: String = AttendanceStatus.PRESENT.name,
    val markedByUid: String = "",
    val markedByName: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: AttendanceStatus get() = AttendanceStatus.fromRaw(status)

    companion object {
        fun compositeId(meetingId: String, memberId: String): String = "${meetingId}_${memberId}"
    }
}

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val priority: String = AnnouncementPriority.NORMAL.name,
    val authorUid: String = "",
    val authorName: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: AnnouncementPriority get() = AnnouncementPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class ActivityLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val module: String = ActivityModule.AUTH.name,
    val description: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val authorizedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val moduleEnum: ActivityModule get() = ActivityModule.fromRaw(module)
}
