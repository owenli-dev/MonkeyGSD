package com.team11.monkeygsd

import android.Manifest
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.rules.ExternalResource

/**
 * MainActivity asks for POST_NOTIFICATIONS on launch (Android 13+). On a fresh
 * emulator that system dialog covers the app, so UI tests would find no Compose
 * hierarchy. Add this rule to every test that launches MainActivity: it grants
 * the permission before the test starts, so the dialog never appears.
 */
class GrantNotificationPermissionRule : ExternalResource() {
    override fun before() {
        if (Build.VERSION.SDK_INT >= 33) {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(
                instrumentation.targetContext.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }
}
