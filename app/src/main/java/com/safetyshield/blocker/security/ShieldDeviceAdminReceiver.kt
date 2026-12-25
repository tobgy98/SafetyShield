package com.safetyshield.blocker.security

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

/**
 * Minimal Device Admin receiver that prevents casual uninstallation of the app
 * while Device Admin protection is active.
 */
class ShieldDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "إلغاء حماية المسؤول سيسمح بحذف تطبيق درع الأمان وإيقاف حجب المواقع الإباحية والإعلانات."
    }

    companion object {
        fun componentName(context: Context): ComponentName =
            ComponentName(context.applicationContext, ShieldDeviceAdminReceiver::class.java)

        fun isActive(context: Context): Boolean {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            return dpm.isAdminActive(componentName(context))
        }

        fun createEnableIntent(context: Context): Intent {
            return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName(context))
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "تفعيل حماية منع الحذف يضمن عدم إزالة تطبيق درع الأمان بدون إذنك."
                )
            }
        }

        fun disable(context: Context) {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val cn = componentName(context)
            if (dpm.isAdminActive(cn)) {
                dpm.removeActiveAdmin(cn)
            }
        }
    }
}
