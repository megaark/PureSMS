package com.puresms.app.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsAccessPolicyTest {
    @Test
    fun smsReadRequiresRoleBeforePermission() {
        assertEquals(SmsReadRequirement.ROLE, SmsAccessPolicy.readRequirement(false, false))
        assertEquals(SmsReadRequirement.ROLE, SmsAccessPolicy.readRequirement(false, true))
        assertEquals(SmsReadRequirement.PERMISSION, SmsAccessPolicy.readRequirement(true, false))
        assertEquals(SmsReadRequirement.ALLOWED, SmsAccessPolicy.readRequirement(true, true))
    }

    @Test
    fun sendingRequiresBothRoleAndSendPermission() {
        assertFalse(SmsAccessPolicy.canSend(false, false))
        assertFalse(SmsAccessPolicy.canSend(false, true))
        assertFalse(SmsAccessPolicy.canSend(true, false))
        assertTrue(SmsAccessPolicy.canSend(true, true))
    }
}
