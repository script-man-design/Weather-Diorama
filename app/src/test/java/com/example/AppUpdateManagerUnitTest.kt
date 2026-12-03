package com.example

import com.example.util.AppUpdateEvaluator
import com.example.util.AppVersionManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerUnitTest {

    @Test
    fun detectUpgradeTransition_detectsInPlaceUpgradeFromOlderVersionOnly() {
        // Fresh install (previous == 0) is not an upgrade
        assertNull(AppUpdateEvaluator.detectUpgradeTransition(previousVersionCode = 0, currentVersionCode = 3))

        // Same version launch is not an upgrade
        assertNull(AppUpdateEvaluator.detectUpgradeTransition(previousVersionCode = 3, currentVersionCode = 3))

        // Upgrade from version 2 to version 3 returns previous version 2
        assertEquals(
            2,
            AppUpdateEvaluator.detectUpgradeTransition(previousVersionCode = 2, currentVersionCode = 3)
        )
    }

    @Test
    fun shouldSendUpdateNotification_onlyTriggersWhenAppIsInstalledAndNewerVersionNotYetNotified() {
        val manifest = AppVersionManifest(
            versionCode = 4,
            versionName = "noclio_userdelta 4.0",
            releaseNotes = "Includes 3D snow shader improvements.",
            updateUrl = "https://play.google.com/store/apps/details?id=com.aistudio.weathervisualizer.kxvypt"
        )

        assertTrue(AppUpdateEvaluator.isNewerVersionAvailable(manifest, currentVersionCode = 3))

        // Installed app + notifications enabled + newer version not notified -> send notification
        assertTrue(
            AppUpdateEvaluator.shouldSendUpdateNotification(
                isTargetPackageInstalled = true,
                notificationsEnabled = true,
                manifestVersionCode = manifest.versionCode,
                currentVersionCode = 3,
                lastNotifiedVersionCode = 2
            )
        )

        // Not installed -> never notify
        assertFalse(
            AppUpdateEvaluator.shouldSendUpdateNotification(
                isTargetPackageInstalled = false,
                notificationsEnabled = true,
                manifestVersionCode = manifest.versionCode,
                currentVersionCode = 3,
                lastNotifiedVersionCode = 0
            )
        )

        // Notifications disabled by user -> do not notify
        assertFalse(
            AppUpdateEvaluator.shouldSendUpdateNotification(
                isTargetPackageInstalled = true,
                notificationsEnabled = false,
                manifestVersionCode = manifest.versionCode,
                currentVersionCode = 3,
                lastNotifiedVersionCode = 0
            )
        )

        // Already notified for versionCode 4 -> do not spam
        assertFalse(
            AppUpdateEvaluator.shouldSendUpdateNotification(
                isTargetPackageInstalled = true,
                notificationsEnabled = true,
                manifestVersionCode = manifest.versionCode,
                currentVersionCode = 3,
                lastNotifiedVersionCode = 4
            )
        )

        // Manifest is older or equal to installed build -> do not notify
        assertFalse(
            AppUpdateEvaluator.shouldSendUpdateNotification(
                isTargetPackageInstalled = true,
                notificationsEnabled = true,
                manifestVersionCode = 3,
                currentVersionCode = 3,
                lastNotifiedVersionCode = 0
            )
        )
    }

    @Test
    fun resolveInstallUriString_validatesSchemeAndFallsBackToPlayStore() {
        val pkg = "com.aistudio.weathervisualizer.kxvypt"
        assertEquals(
            "https://example.com/releases/weather-diorama-v4",
            AppUpdateEvaluator.resolveInstallUriString(pkg, "https://example.com/releases/weather-diorama-v4")
        )
        assertEquals(
            "market://details?id=$pkg",
            AppUpdateEvaluator.resolveInstallUriString(pkg, "market://details?id=$pkg")
        )
        // Unsafe or blank scheme falls back cleanly to HTTPS Play Store listing
        assertEquals(
            "https://play.google.com/store/apps/details?id=$pkg",
            AppUpdateEvaluator.resolveInstallUriString(pkg, "http://insecure.example.com/app.apk")
        )
        assertEquals(
            "https://play.google.com/store/apps/details?id=$pkg",
            AppUpdateEvaluator.resolveInstallUriString(pkg, "")
        )
    }
}
