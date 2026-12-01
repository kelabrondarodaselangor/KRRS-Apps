package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.ActivityLog
import com.example.data.model.ActivityModule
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
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class KrrsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun isBootstrapEmail(user: FirebaseUser): Boolean =
        user.isEmailVerified && user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)

    private fun <T> safeSnapshotFlow(
        path: String,
        query: Query,
        mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            query.snapshots()
                .map { snapshot -> mapper(snapshot) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- 1. USER PROFILE & RBAC ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<UserProfile> {
        val path = "users/${user.uid}"
        return try {
            val uid = requireUserId()
            check(uid == user.uid) { "User ID mismatch during profile sync." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Failed to deserialize user profile.")
                Result.success(existing)
            } else {
                val role = if (isBootstrapEmail(user)) UserRole.ADMINISTRATOR else UserRole.COMMITTEE_MEMBER
                val adminUids = if (role == UserRole.ADMINISTRATOR) listOf(uid) else emptyList()
                val displayName = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")?.take(40)
                    ?: "KRRS Member"
                val email = user.email?.takeIf { it.isNotBlank() } ?: "member@krrs.org"
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email.take(120),
                    "displayName" to displayName.take(80),
                    "role" to role.name,
                    "activeStatus" to true,
                    "phoneNumber" to "",
                    "notificationsEnabled" to true,
                    "adminUids" to adminUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                logActivityInternal(
                    action = "USER_LOGIN",
                    module = ActivityModule.AUTH,
                    description = "$displayName registered as ${role.displayName}",
                    actorUid = uid,
                    actorName = displayName,
                    authorizedUids = listOf(uid)
                )
                val created = docRef.get().await()
                    .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(
                        id = uid,
                        uid = uid,
                        email = email,
                        displayName = displayName,
                        role = role.name,
                        activeStatus = true,
                        adminUids = adminUids
                    )
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeCurrentUserProfile(uid: String): Flow<UserProfile?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Cannot observe another user's private profile." }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsers(uid: String, isBootstrap: Boolean): Flow<List<UserProfile>> {
        val query = if (isBootstrap) {
            db.collection("users")
        } else {
            db.collection("users").whereArrayContains("adminUids", uid)
        }
        return safeSnapshotFlow("users", query) { snap ->
            snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.displayName.lowercase() }
        }
    }

    suspend fun updateOwnProfile(
        uid: String,
        displayName: String,
        phoneNumber: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Cannot update another user's profile." }
            require(displayName.trim().length in 1..80) { "Display name must be 1–80 characters." }
            require(phoneNumber.trim().length <= 30) { "Phone number is too long." }

            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to displayName.trim(),
                    "phoneNumber" to phoneNumber.trim(),
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserRoleAndStatus(
        targetUserId: String,
        newRole: UserRole,
        activeStatus: Boolean,
        adminUids: List<String>,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val actorUid = requireUserId()
            require(targetUserId.isNotBlank()) { "Target user ID required." }
            val updatedAdminUids = if (newRole == UserRole.ADMINISTRATOR) {
                (adminUids + targetUserId + actorUid).distinct().take(25)
            } else {
                (adminUids - targetUserId + actorUid).distinct().take(25)
            }

            db.collection("users").document(targetUserId).update(
                mapOf(
                    "role" to newRole.name,
                    "activeStatus" to activeStatus,
                    "adminUids" to updatedAdminUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logActivityInternal(
                action = "UPDATE_USER_ROLE",
                module = ActivityModule.USERS,
                description = "Updated user role to ${newRole.displayName} (Active: $activeStatus)",
                actorUid = actorUid,
                actorName = actorName,
                authorizedUids = authorizedUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 2. MEMBERS ---

    fun observeMembers(uid: String): Flow<List<ClubMember>> =
        safeSnapshotFlow(
            "members",
            db.collection("members").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(ClubMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.fullName.lowercase() }
        }

    suspend fun saveMember(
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
        actorName: String,
        authorizedUids: List<String>
    ): Result<String> {
        val targetId = memberId?.takeIf { it.isNotBlank() } ?: generateDocId("mem")
        val path = "members/$targetId"
        return try {
            val uid = requireUserId()
            val cleanNo = membershipNumber.trim().uppercase()
            val cleanName = fullName.trim()
            val cleanIc = icNumber.trim()
            val cleanPhone = phoneNumber.trim()
            val cleanPos = position.trim()

            require(cleanNo.length in 2..32) { "Membership number must be 2–32 characters." }
            require(cleanName.length in 2..100) { "Full name must be 2–100 characters." }
            require(cleanIc.length in 6..25) { "IC number must be 6–25 characters." }
            require(cleanPhone.length in 6..25) { "Phone number must be 6–25 characters." }
            require(membershipDate.trim().length in 4..20) { "Membership date is required." }
            require(cleanPos.length in 2..60) { "Position must be 2–60 characters." }
            if (photoBase64 != null) {
                require(photoBase64.length <= 50000) { "Profile photo is too large. Please pick a smaller image." }
            }

            // Enforce unique Membership Number across club directory
            val existingDocs = db.collection("members")
                .whereArrayContains("authorizedUids", uid)
                .get()
                .await()
            val duplicate = existingDocs.documents.any { doc ->
                doc.id != targetId &&
                    doc.getString("membershipNumber")?.trim()?.equals(cleanNo, ignoreCase = true) == true
            }
            require(!duplicate) { "Membership Number '$cleanNo' is already registered to another member." }

            val scopedUids = (authorizedUids + uid).distinct().take(50)
            val docRef = db.collection("members").document(targetId)

            if (memberId.isNullOrBlank()) {
                val payload = mapOf(
                    "membershipNumber" to cleanNo,
                    "fullName" to cleanName,
                    "icNumber" to cleanIc,
                    "dateOfBirth" to dateOfBirth.trim().take(20),
                    "gender" to gender.name,
                    "address" to address.trim().take(250),
                    "phoneNumber" to cleanPhone,
                    "email" to email.trim().take(120),
                    "membershipDate" to membershipDate.trim().take(20),
                    "status" to status.name,
                    "position" to cleanPos,
                    "photoBase64" to photoBase64?.takeIf { it.isNotBlank() },
                    "createdByUid" to uid,
                    "authorizedUids" to scopedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                logActivityInternal(
                    action = "CREATE_MEMBER",
                    module = ActivityModule.MEMBERS,
                    description = "Registered member $cleanName ($cleanNo)",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "membershipNumber" to cleanNo,
                    "fullName" to cleanName,
                    "icNumber" to cleanIc,
                    "dateOfBirth" to dateOfBirth.trim().take(20),
                    "gender" to gender.name,
                    "address" to address.trim().take(250),
                    "phoneNumber" to cleanPhone,
                    "email" to email.trim().take(120),
                    "membershipDate" to membershipDate.trim().take(20),
                    "status" to status.name,
                    "position" to cleanPos,
                    "authorizedUids" to scopedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photoBase64.isNullOrBlank()) {
                    updatePayload["photoBase64"] = photoBase64
                }
                docRef.update(updatePayload).await()
                logActivityInternal(
                    action = "UPDATE_MEMBER",
                    module = ActivityModule.MEMBERS,
                    description = "Updated profile for $cleanName ($cleanNo)",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (memberId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMemberStatus(
        member: ClubMember,
        newStatus: MemberStatus,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val path = "members/${member.id}"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "Member ID required." }
            val scopedUids = (authorizedUids + uid).distinct().take(50)
            db.collection("members").document(member.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "authorizedUids" to scopedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logActivityInternal(
                action = "STATUS_MEMBER",
                module = ActivityModule.MEMBERS,
                description = "Changed ${member.fullName} status to ${newStatus.label}",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = scopedUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(
        member: ClubMember,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val path = "members/${member.id}"
        return try {
            val uid = requireUserId()
            require(member.id.isNotBlank()) { "Member ID required." }
            db.collection("members").document(member.id).delete().await()
            logActivityInternal(
                action = "DELETE_MEMBER",
                module = ActivityModule.MEMBERS,
                description = "Deleted member ${member.fullName} (${member.membershipNumber})",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = (authorizedUids + uid).distinct().take(50)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 3. FINANCIAL TRANSACTIONS ---

    fun observeTransactions(uid: String): Flow<List<FinancialTransaction>> =
        safeSnapshotFlow(
            "financialTransactions",
            db.collection("financialTransactions").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(FinancialTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.transactionDate }
        }

    suspend fun saveTransaction(
        transactionId: String?,
        transactionDate: String,
        transactionType: TransactionType,
        description: String,
        amount: Double,
        paymentMethod: PaymentMethod,
        memberId: String?,
        remarks: String,
        actorName: String,
        financeAuthorizedUids: List<String>
    ): Result<String> {
        val targetId = transactionId?.takeIf { it.isNotBlank() } ?: generateDocId("txn")
        val path = "financialTransactions/$targetId"
        return try {
            val uid = requireUserId()
            val cleanDate = transactionDate.trim()
            val cleanDesc = description.trim()
            val cleanRemarks = remarks.trim().take(300)

            require(cleanDate.length >= 10) { "Transaction date must be YYYY-MM-DD." }
            require(cleanDesc.length in 2..200) { "Description must be 2–200 characters." }
            require(amount > 0.0 && amount <= 10_000_000.0) { "Amount must be greater than RM 0.00." }

            val monthKey = cleanDate.take(7)
            val yearKey = cleanDate.take(4)
            require(monthKey.length == 7 && yearKey.length == 4) { "Invalid date format (use YYYY-MM-DD)." }

            val scopedUids = (financeAuthorizedUids + uid).distinct().take(50)
            val docRef = db.collection("financialTransactions").document(targetId)

            if (transactionId.isNullOrBlank()) {
                val txnCode = "TXN-${yearKey}${monthKey.takeLast(2)}-${UUID.randomUUID().toString().take(4).uppercase()}"
                val payload = mapOf(
                    "transactionCode" to txnCode,
                    "transactionDate" to cleanDate,
                    "monthKey" to monthKey,
                    "yearKey" to yearKey,
                    "transactionType" to transactionType.name,
                    "description" to cleanDesc,
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.name,
                    "recordedByName" to actorName.take(80),
                    "recordedByUid" to uid,
                    "memberId" to memberId?.takeIf { it.isNotBlank() },
                    "remarks" to cleanRemarks,
                    "authorizedUids" to scopedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                logActivityInternal(
                    action = "CREATE_TRANSACTION",
                    module = ActivityModule.FINANCE,
                    description = "Recorded ${transactionType.label}: RM ${"%.2f".format(amount)} - $cleanDesc",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            } else {
                val payload = mutableMapOf<String, Any>(
                    "transactionDate" to cleanDate,
                    "monthKey" to monthKey,
                    "yearKey" to yearKey,
                    "transactionType" to transactionType.name,
                    "description" to cleanDesc,
                    "amount" to amount,
                    "paymentMethod" to paymentMethod.name,
                    "remarks" to cleanRemarks,
                    "authorizedUids" to scopedUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!memberId.isNullOrBlank()) {
                    payload["memberId"] = memberId
                }
                docRef.update(payload).await()
                logActivityInternal(
                    action = "UPDATE_TRANSACTION",
                    module = ActivityModule.FINANCE,
                    description = "Updated transaction: RM ${"%.2f".format(amount)} - $cleanDesc",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (transactionId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(
        transaction: FinancialTransaction,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val path = "financialTransactions/${transaction.id}"
        return try {
            val uid = requireUserId()
            require(transaction.id.isNotBlank()) { "Transaction ID required." }
            db.collection("financialTransactions").document(transaction.id).delete().await()
            logActivityInternal(
                action = "DELETE_TRANSACTION",
                module = ActivityModule.FINANCE,
                description = "Deleted transaction ${transaction.transactionCode} (RM ${"%.2f".format(transaction.amount)})",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = (authorizedUids + uid).distinct().take(50)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 4. MEETINGS & AGENDAS ---

    fun observeMeetings(uid: String): Flow<List<ClubMeeting>> =
        safeSnapshotFlow(
            "meetings",
            db.collection("meetings").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(ClubMeeting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.meetingDate }
        }

    suspend fun saveMeeting(
        meetingId: String?,
        title: String,
        meetingDate: String,
        meetingTime: String,
        venue: String,
        agendaSummary: String,
        minutes: String,
        status: MeetingStatus,
        actorName: String,
        authorizedUids: List<String>
    ): Result<String> {
        val targetId = meetingId?.takeIf { it.isNotBlank() } ?: generateDocId("mtg")
        val path = "meetings/$targetId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDate = meetingDate.trim()
            val cleanTime = meetingTime.trim()
            val cleanVenue = venue.trim()

            require(cleanTitle.length in 2..120) { "Meeting title must be 2–120 characters." }
            require(cleanDate.length in 8..20) { "Meeting date is required (YYYY-MM-DD)." }
            require(cleanTime.length in 4..20) { "Meeting time is required (HH:mm)." }
            require(cleanVenue.length in 2..150) { "Venue must be 2–150 characters." }

            val scopedUids = (authorizedUids + uid).distinct().take(50)
            val docRef = db.collection("meetings").document(targetId)

            if (meetingId.isNullOrBlank()) {
                val code = "MTG-${cleanDate.take(4)}-${UUID.randomUUID().toString().take(4).uppercase()}"
                val payload = mapOf(
                    "meetingCode" to code,
                    "title" to cleanTitle,
                    "meetingDate" to cleanDate,
                    "meetingTime" to cleanTime,
                    "venue" to cleanVenue,
                    "agendaSummary" to agendaSummary.trim().take(500),
                    "minutes" to minutes.trim().take(5000),
                    "status" to status.name,
                    "createdByUid" to uid,
                    "authorizedUids" to scopedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                logActivityInternal(
                    action = "CREATE_MEETING",
                    module = ActivityModule.MEETINGS,
                    description = "Scheduled meeting: $cleanTitle ($cleanDate)",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            } else {
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "meetingDate" to cleanDate,
                        "meetingTime" to cleanTime,
                        "venue" to cleanVenue,
                        "agendaSummary" to agendaSummary.trim().take(500),
                        "minutes" to minutes.trim().take(5000),
                        "status" to status.name,
                        "authorizedUids" to scopedUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logActivityInternal(
                    action = "UPDATE_MEETING",
                    module = ActivityModule.MEETINGS,
                    description = "Updated meeting: $cleanTitle (${status.label})",
                    actorUid = uid,
                    actorName = actorName,
                    authorizedUids = scopedUids
                )
            }
            Result.success(targetId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (meetingId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMeeting(
        meeting: ClubMeeting,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val path = "meetings/${meeting.id}"
        return try {
            val uid = requireUserId()
            require(meeting.id.isNotBlank()) { "Meeting ID required." }
            db.collection("meetings").document(meeting.id).delete().await()
            logActivityInternal(
                action = "DELETE_MEETING",
                module = ActivityModule.MEETINGS,
                description = "Deleted meeting ${meeting.title}",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = (authorizedUids + uid).distinct().take(50)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAgendas(uid: String): Flow<List<MeetingAgenda>> =
        safeSnapshotFlow(
            "meetingAgendas",
            db.collection("meetingAgendas").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(MeetingAgenda::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedBy { it.orderIndex }
        }

    suspend fun saveAgenda(
        agendaId: String?,
        meetingId: String,
        orderIndex: Long,
        title: String,
        presenter: String,
        notes: String,
        completedStatus: Boolean,
        authorizedUids: List<String>
    ): Result<Unit> {
        val targetId = agendaId?.takeIf { it.isNotBlank() } ?: generateDocId("ag")
        val path = "meetingAgendas/$targetId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            require(meetingId.isNotBlank()) { "Meeting ID required." }
            require(cleanTitle.length in 2..150) { "Agenda title must be 2–150 characters." }

            val scopedUids = (authorizedUids + uid).distinct().take(50)
            val docRef = db.collection("meetingAgendas").document(targetId)
            if (agendaId.isNullOrBlank()) {
                docRef.set(
                    mapOf(
                        "meetingId" to meetingId,
                        "orderIndex" to orderIndex.coerceIn(0L, 500L),
                        "title" to cleanTitle,
                        "presenter" to presenter.trim().take(80),
                        "notes" to notes.trim().take(1000),
                        "completedStatus" to completedStatus,
                        "createdByUid" to uid,
                        "authorizedUids" to scopedUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "orderIndex" to orderIndex.coerceIn(0L, 500L),
                        "title" to cleanTitle,
                        "presenter" to presenter.trim().take(80),
                        "notes" to notes.trim().take(1000),
                        "completedStatus" to completedStatus,
                        "authorizedUids" to scopedUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (agendaId == null) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAgenda(agendaId: String): Result<Unit> {
        val path = "meetingAgendas/$agendaId"
        return try {
            requireUserId()
            require(agendaId.isNotBlank()) { "Agenda ID required." }
            db.collection("meetingAgendas").document(agendaId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 5. ATTENDANCE (Composite Key prevents duplicates) ---

    fun observeAttendance(uid: String): Flow<List<AttendanceRecord>> =
        safeSnapshotFlow(
            "attendance",
            db.collection("attendance").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.meetingDate }
        }

    suspend fun markAttendance(
        meeting: ClubMeeting,
        member: ClubMember,
        status: AttendanceStatus,
        existingRecord: AttendanceRecord?,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val docId = AttendanceRecord.compositeId(meeting.id, member.id)
        val path = "attendance/$docId"
        return try {
            val uid = requireUserId()
            require(meeting.id.isNotBlank() && member.id.isNotBlank()) { "Meeting and Member required." }
            val scopedUids = (authorizedUids + uid).distinct().take(50)
            val docRef = db.collection("attendance").document(docId)

            if (existingRecord == null) {
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    docRef.set(
                        mapOf(
                            "meetingId" to meeting.id,
                            "meetingTitle" to meeting.title.take(120),
                            "meetingDate" to meeting.meetingDate.take(20),
                            "memberId" to member.id,
                            "memberName" to member.fullName.take(100),
                            "membershipNumber" to member.membershipNumber.take(32),
                            "status" to status.name,
                            "markedByUid" to uid,
                            "markedByName" to actorName.take(80),
                            "authorizedUids" to scopedUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "status" to status.name,
                            "markedByUid" to uid,
                            "markedByName" to actorName.take(80),
                            "authorizedUids" to scopedUids,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                docRef.update(
                    mapOf(
                        "status" to status.name,
                        "markedByUid" to uid,
                        "markedByName" to actorName.take(80),
                        "authorizedUids" to scopedUids,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markBatchAttendance(
        meeting: ClubMeeting,
        entries: List<Pair<ClubMember, AttendanceStatus>>,
        existingByCompositeId: Map<String, AttendanceRecord>,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val scopedUids = (authorizedUids + uid).distinct().take(50)
            for ((member, status) in entries) {
                val docId = AttendanceRecord.compositeId(meeting.id, member.id)
                val existing = existingByCompositeId[docId]
                val res = markAttendance(meeting, member, status, existing, actorName, scopedUids)
                if (res.isFailure) return res
            }
            logActivityInternal(
                action = "MARK_ATTENDANCE",
                module = ActivityModule.ATTENDANCE,
                description = "Updated attendance for ${meeting.title} (${entries.size} members)",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = scopedUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "attendance")
            Result.failure(e)
        }
    }

    // --- 6. ANNOUNCEMENTS & ACTIVITY LOGS ---

    fun observeAnnouncements(uid: String): Flow<List<Announcement>> =
        safeSnapshotFlow(
            "announcements",
            db.collection("announcements").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    suspend fun postAnnouncement(
        title: String,
        message: String,
        priority: AnnouncementPriority,
        actorName: String,
        authorizedUids: List<String>
    ): Result<Unit> {
        val docId = generateDocId("ann")
        val path = "announcements/$docId"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanMsg = message.trim()
            require(cleanTitle.length in 2..120) { "Announcement title must be 2–120 characters." }
            require(cleanMsg.length in 2..1000) { "Message must be 2–1000 characters." }

            val scopedUids = (authorizedUids + uid).distinct().take(50)
            db.collection("announcements").document(docId).set(
                mapOf(
                    "title" to cleanTitle,
                    "message" to cleanMsg,
                    "priority" to priority.name,
                    "authorUid" to uid,
                    "authorName" to actorName.take(80),
                    "authorizedUids" to scopedUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logActivityInternal(
                action = "POST_ANNOUNCEMENT",
                module = ActivityModule.ANNOUNCEMENTS,
                description = "Posted announcement: $cleanTitle",
                actorUid = uid,
                actorName = actorName,
                authorizedUids = scopedUids
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeActivityLogs(uid: String): Flow<List<ActivityLog>> =
        safeSnapshotFlow(
            "activityLogs",
            db.collection("activityLogs").whereArrayContains("authorizedUids", uid)
        ) { snap ->
            snap.toObjects(ActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                .take(40)
        }

    private suspend fun logActivityInternal(
        action: String,
        module: ActivityModule,
        description: String,
        actorUid: String,
        actorName: String,
        authorizedUids: List<String>
    ) {
        try {
            val docId = generateDocId("log")
            val scopedUids = (authorizedUids + actorUid).distinct().take(50)
            db.collection("activityLogs").document(docId).set(
                mapOf(
                    "action" to action.take(80),
                    "module" to module.name,
                    "description" to description.take(300),
                    "actorUid" to actorUid,
                    "actorName" to actorName.take(80),
                    "authorizedUids" to scopedUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "activityLogs")
        }
    }

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "kelabrondarodaselangor@gmail.com"

        fun generateDocId(prefix: String): String =
            "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }
}
