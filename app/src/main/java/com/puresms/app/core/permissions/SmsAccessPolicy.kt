package com.puresms.app.core.permissions

enum class SmsReadRequirement {
    ROLE,
    PERMISSION,
    ALLOWED
}

object SmsAccessPolicy {
    fun readRequirement(roleHeld: Boolean, readPermissionGranted: Boolean): SmsReadRequirement = when {
        !roleHeld -> SmsReadRequirement.ROLE
        !readPermissionGranted -> SmsReadRequirement.PERMISSION
        else -> SmsReadRequirement.ALLOWED
    }

    fun canSend(roleHeld: Boolean, sendPermissionGranted: Boolean): Boolean =
        roleHeld && sendPermissionGranted
}
