package com.puresms.app.core.permissions

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony

fun isSmsRoleAvailable(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    context.getSystemService(RoleManager::class.java)
        ?.isRoleAvailable(RoleManager.ROLE_SMS) == true
} else {
    true
}

fun isDefaultSmsApp(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    context.getSystemService(RoleManager::class.java)
        ?.isRoleHeld(RoleManager.ROLE_SMS) == true
} else {
    Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
}

fun defaultSmsRoleRequestIntent(context: Context): Intent? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        if (roleManager.isRoleAvailable(RoleManager.ROLE_SMS) &&
            !roleManager.isRoleHeld(RoleManager.ROLE_SMS)
        ) {
            return roleManager.createRequestRoleIntent(RoleManager.ROLE_SMS)
        }
        return null
    } else {
        return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT)
            .putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
    }
}
