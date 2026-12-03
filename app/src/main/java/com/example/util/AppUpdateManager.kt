package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

private const val TAG = "AppUpdateManager"

@JsonClass(generateAdapter = true)
data class AppVersionManifest(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String = "",
    val updateUrl: String = "",
    val isMandatory: Boolean = false
)

data class AppUpdateUiState(
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val packageName: String = BuildConfig.APPLICATION_ID,
    val upgradedFromVersionCode: Int? = null,
    val availableUpdate: AppVersionManifest? = null,
    val updateNotificationsEnabled: Boolean = true,
    val hasNotificationPermission: Boolean = true,
    val isCheckingForUpdate: Boolean = false,
    val isFeedConfigured: Boolean = false,
    val lastCheckedMillis: Long? = null,
    val statusMessage: String? = null,
    val isBannerDismissed: Boolean = false
)

interface AppUpdateFeedApi {
    @GET
    suspend fun fetchManifest(@Url url: String): AppVersionManifest
}

/**
 * Pure JVM evaluator for version upgrade detection, notification eligibility,
 * and Play-Policy-compliant install URI resolution.
 */
object AppUpdateEvaluator {

    fun detectUpgradeTransition(
        previousVersionCode: Int,
        currentVersionCode: Int
    ): Int? {
        return if (previousVersionCode in 1 until currentVersionCode) {
            previousVersionCode
        } else {
            null
        }
    }

    fun isNewerVersionAvailable(
        manifest: AppVersionManifest,
        currentVersionCode: Int
    ): Boolean {
        return manifest.versionCode > currentVersionCode
    }

    /**
     * Notifications are strictly gated so only devices that already have this app installed
     * and opted into notifications receive an update alert once per new release version.
     */
    fun shouldSendUpdateNotification(
        isTargetPackageInstalled: Boolean,
        notificationsEnabled: Boolean,
        manifestVersionCode: Int,
        currentVersionCode: Int,
        lastNotifiedVersionCode: Int
    ): Boolean {
        return isTargetPackageInstalled &&
            notificationsEnabled &&
            manifestVersionCode > currentVersionCode &&
            manifestVersionCode > lastNotifiedVersionCode
    }

    fun resolvePlayStoreMarketUri(packageName: String): String =
        "market://details?id=$packageName"

    fun resolvePlayStoreWebUri(packageName: String): String =
        "https://play.google.com/store/apps/details?id=$packageName"

    fun resolveInstallUriString(
        packageName: String,
        customUpdateUrl: String?
    ): String {
        val candidate = customUpdateUrl?.trim().orEmpty()
        return if (candidate.startsWith("https://") || candidate.startsWith("market://")) {
            candidate
        } else {
            resolvePlayStoreWebUri(packageName)
        }
    }
}

class AppUpdatePreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

    fun setLastSeenVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode).apply()
    }

    fun areUpdateNotificationsEnabled(): Boolean =
        prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)

    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled).apply()
    }

    fun getLastNotifiedVersionCode(): Int = prefs.getInt(KEY_LAST_NOTIFIED_VERSION_CODE, 0)

    fun setLastNotifiedVersionCode(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_NOTIFIED_VERSION_CODE, versionCode).apply()
    }

    fun getLastCheckedMillis(): Long? {
        val raw = prefs.getLong(KEY_LAST_CHECKED_MILLIS, 0L)
        return if (raw > 0L) raw else null
    }

    fun setLastCheckedMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_CHECKED_MILLIS, millis).apply()
    }

    companion object {
        private const val PREFS_NAME = "weather_diorama_app_update_prefs"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_NOTIFICATIONS_ENABLED = "update_notifications_enabled"
        private const val KEY_LAST_NOTIFIED_VERSION_CODE = "last_notified_version_code"
        private const val KEY_LAST_CHECKED_MILLIS = "last_checked_millis"
    }
}

object AppUpdateNotifier {
    const val CHANNEL_ID = "weather_diorama_app_updates"
    const val NOTIFICATION_ID = 4201

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.update_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.update_channel_description)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED && systemEnabled
        } else {
            systemEnabled
        }
    }

    fun isTargetAppInstalled(
        context: Context,
        packageName: String = BuildConfig.APPLICATION_ID
    ): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: Exception) {
            context.packageName == packageName
        }
    }

    fun showUpdateNotification(
        context: Context,
        manifest: AppVersionManifest
    ): Boolean {
        if (!isTargetAppInstalled(context, BuildConfig.APPLICATION_ID)) return false
        if (!hasNotificationPermission(context)) return false

        ensureChannel(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_BANNER, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            1001,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val installUri = Uri.parse(
            AppUpdateEvaluator.resolveInstallUriString(
                packageName = BuildConfig.APPLICATION_ID,
                customUpdateUrl = manifest.updateUrl
            )
        )
        val installIntent = Intent(Intent.ACTION_VIEW, installUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val installPendingIntent = PendingIntent.getActivity(
            context,
            1002,
            installIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = buildString {
            append("Version ${manifest.versionName} (build ${manifest.versionCode}) is ready to install over your current version.")
            if (manifest.releaseNotes.isNotBlank()) {
                append(" ${manifest.releaseNotes}")
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Weather Diorama Update Available")
            .setContentText("New version ${manifest.versionName} ready for your installed app.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                context.getString(R.string.update_install_action),
                installPendingIntent
            )
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission when dispatching update notification", se)
            false
        }
    }

    const val EXTRA_OPEN_UPDATE_BANNER = "extra_open_update_banner"
}

class AppUpdateCoordinator(context: Context) {

    private val appContext = context.applicationContext
    private val preferences = AppUpdatePreferences(appContext)

    private val feedApi: AppUpdateFeedApi by lazy {
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        val ipv4Dns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                return Dns.SYSTEM.lookup(hostname).sortedBy { it !is Inet4Address }
            }
        }

        val client = OkHttpClient.Builder()
            .dns(ipv4Dns)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        Retrofit.Builder()
            .baseUrl("https://play.google.com/")
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(AppUpdateFeedApi::class.java)
    }

    fun getConfiguredFeedUrl(): String {
        return try {
            BuildConfig.APP_UPDATE_FEED_URL.trim()
        } catch (_: Throwable) {
            ""
        }
    }

    fun buildInitialUiState(): AppUpdateUiState {
        AppUpdateNotifier.ensureChannel(appContext)
        val previousCode = preferences.getLastSeenVersionCode()
        val currentCode = BuildConfig.VERSION_CODE
        val upgradedFrom = AppUpdateEvaluator.detectUpgradeTransition(previousCode, currentCode)
        preferences.setLastSeenVersionCode(currentCode)

        val feedUrl = getConfiguredFeedUrl()
        return AppUpdateUiState(
            currentVersionCode = currentCode,
            currentVersionName = BuildConfig.VERSION_NAME,
            packageName = BuildConfig.APPLICATION_ID,
            upgradedFromVersionCode = upgradedFrom,
            updateNotificationsEnabled = preferences.areUpdateNotificationsEnabled(),
            hasNotificationPermission = AppUpdateNotifier.hasNotificationPermission(appContext),
            isFeedConfigured = feedUrl.startsWith("https://"),
            lastCheckedMillis = preferences.getLastCheckedMillis()
        )
    }

    fun setUpdateNotificationsEnabled(enabled: Boolean): AppUpdateUiState {
        preferences.setUpdateNotificationsEnabled(enabled)
        return AppUpdateUiState(
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            packageName = BuildConfig.APPLICATION_ID,
            updateNotificationsEnabled = enabled,
            hasNotificationPermission = AppUpdateNotifier.hasNotificationPermission(appContext),
            isFeedConfigured = getConfiguredFeedUrl().startsWith("https://"),
            lastCheckedMillis = preferences.getLastCheckedMillis()
        )
    }

    fun hasNotificationPermission(): Boolean = AppUpdateNotifier.hasNotificationPermission(appContext)

    suspend fun checkForUpdates(
        offlineMode: Boolean,
        feedUrlOverride: String? = null
    ): Result<AppVersionManifest?> = withContext(Dispatchers.IO) {
        if (offlineMode) {
            return@withContext Result.failure(IllegalStateException("Update check paused in Offline Mode."))
        }

        val feedUrl = (feedUrlOverride ?: getConfiguredFeedUrl()).trim()
        if (!feedUrl.startsWith("https://")) {
            val now = System.currentTimeMillis()
            preferences.setLastCheckedMillis(now)
            return@withContext Result.success(null)
        }

        return@withContext try {
            val manifest = feedApi.fetchManifest(feedUrl)
            val now = System.currentTimeMillis()
            preferences.setLastCheckedMillis(now)

            if (AppUpdateEvaluator.isNewerVersionAvailable(manifest, BuildConfig.VERSION_CODE)) {
                val installed = AppUpdateNotifier.isTargetAppInstalled(appContext, BuildConfig.APPLICATION_ID)
                val enabled = preferences.areUpdateNotificationsEnabled()
                val lastNotified = preferences.getLastNotifiedVersionCode()

                if (AppUpdateEvaluator.shouldSendUpdateNotification(
                        isTargetPackageInstalled = installed,
                        notificationsEnabled = enabled,
                        manifestVersionCode = manifest.versionCode,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        lastNotifiedVersionCode = lastNotified
                    )
                ) {
                    val sent = AppUpdateNotifier.showUpdateNotification(appContext, manifest)
                    if (sent) {
                        preferences.setLastNotifiedVersionCode(manifest.versionCode)
                    }
                }
                Result.success(manifest)
            } else {
                Result.success(null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to check remote app update feed", e)
            Result.failure(e)
        }
    }

    companion object {
        fun openInstallDestination(
            context: Context,
            customUpdateUrl: String? = null
        ) {
            val packageName = BuildConfig.APPLICATION_ID
            val targetUrl = customUpdateUrl?.trim().orEmpty()
            val primaryUri = if (targetUrl.startsWith("https://") || targetUrl.startsWith("market://")) {
                Uri.parse(targetUrl)
            } else {
                Uri.parse(AppUpdateEvaluator.resolvePlayStoreMarketUri(packageName))
            }

            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, primaryUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            } catch (_: Exception) {
                val fallbackUri = Uri.parse(AppUpdateEvaluator.resolvePlayStoreWebUri(packageName))
                try {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                } catch (ex: Exception) {
                    Log.w(TAG, "No activity available to open update link", ex)
                }
            }
        }
    }
}
