package com.example

import com.example.data.model.AttendanceRecord
import com.example.data.model.MemberStatus
import com.example.data.model.RolePermissions
import com.example.data.model.TransactionType
import com.example.data.model.UserRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun rbacPermissions_enforcedCorrectlyAcrossAllRoles() {
        // Administrator has full access
        assertTrue(RolePermissions.canAccessUserManagement(UserRole.ADMINISTRATOR))
        assertTrue(RolePermissions.canEditFinances(UserRole.ADMINISTRATOR))
        assertTrue(RolePermissions.canEditMembers(UserRole.ADMINISTRATOR))
        assertTrue(RolePermissions.canMarkAttendance(UserRole.ADMINISTRATOR))

        // Chairman: dashboard, members, meetings, reports, announcements (no financial edit or user mgmt)
        assertTrue(RolePermissions.canEditMembers(UserRole.CHAIRMAN))
        assertTrue(RolePermissions.canAccessFinances(UserRole.CHAIRMAN))
        assertFalse(RolePermissions.canEditFinances(UserRole.CHAIRMAN))
        assertFalse(RolePermissions.canAccessUserManagement(UserRole.CHAIRMAN))

        // Secretary: members, meetings, attendance (no finances)
        assertTrue(RolePermissions.canEditMembers(UserRole.SECRETARY))
        assertTrue(RolePermissions.canEditMeetings(UserRole.SECRETARY))
        assertTrue(RolePermissions.canMarkAttendance(UserRole.SECRETARY))
        assertFalse(RolePermissions.canAccessFinances(UserRole.SECRETARY))

        // Treasurer: finances & reports only
        assertTrue(RolePermissions.canAccessFinances(UserRole.TREASURER))
        assertTrue(RolePermissions.canEditFinances(UserRole.TREASURER))
        assertTrue(RolePermissions.canAccessReports(UserRole.TREASURER))
        assertFalse(RolePermissions.canEditMembers(UserRole.TREASURER))
        assertFalse(RolePermissions.canMarkAttendance(UserRole.TREASURER))

        // Committee Member: limited read-only access
        assertFalse(RolePermissions.canEditMembers(UserRole.COMMITTEE_MEMBER))
        assertFalse(RolePermissions.canAccessFinances(UserRole.COMMITTEE_MEMBER))
        assertFalse(RolePermissions.canAccessReports(UserRole.COMMITTEE_MEMBER))
        assertFalse(RolePermissions.canAccessUserManagement(UserRole.COMMITTEE_MEMBER))
    }

    @Test
    fun attendanceCompositeId_preventsDuplicates() {
        val key1 = AttendanceRecord.compositeId("mtg_101", "mem_202")
        val key2 = AttendanceRecord.compositeId("mtg_101", "mem_202")
        assertEquals("mtg_101_mem_202", key1)
        assertEquals(key1, key2)
    }

    @Test
    fun safeEnumDeserialization_handlesUnknownValuesGracefully() {
        assertEquals(UserRole.COMMITTEE_MEMBER, UserRole.fromRaw("UNKNOWN_ROLE"))
        assertEquals(MemberStatus.ACTIVE, MemberStatus.fromRaw(null))
        assertEquals(TransactionType.INCOME, TransactionType.fromRaw("LEGACY_TYPE"))
    }
}
