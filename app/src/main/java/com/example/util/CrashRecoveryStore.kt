package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.example.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight local crash logger and safe recovery guard.
 *
 * Writes the most recent uncaught exception to app-private storage (`filesDir/last_crash.txt`)
 * with device/OS details so crashes on phones without USB/ADB (such as Android 17 devices)
 * can be inspected, copied, or emailed instead of locking the user out of the app.
 */
object CrashRecoveryStore {
    private const val PREFS_NAME = "zephyr_crash_guard_prefs"
    private const val KEY_HAS_PENDING_CRASH = "has_pending_crash"
    private const val KEY_CONSECUTIVE_CRASHES = "consecutive_crashes"
    private const val KEY_LAST_CRASH_EPOCH_MS = "last_crash_epoch_ms"
    private const val CRASH_LOG_FILENAME = "last_crash.txt"
    private const val MAX_LOG_CHARS = 8_000
    private const val CRASH_WINDOW_MS = 60_000L
    private const val DEVELOPER_EMAIL = "kapsalesdemetres11@gmail.com"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            installed = true
            val appCtx = context.applicationContext ?: context
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    recordCrash(appCtx, thread.name, throwable)
                }
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    internal fun recordCrash(
        context: Context,
        threadName: String,
        throwable: Throwable,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext ?: context
        val report = formatCrashReport(threadName, throwable, nowMs)
        val file = File(appCtx.filesDir, CRASH_LOG_FILENAME)
        runCatching {
            file.writeText(report.take(MAX_LOG_CHARS), Charsets.UTF_8)
        }
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong(KEY_LAST_CRASH_EPOCH_MS, 0L)
        val prevCount = prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0)
        val nextCount = if (lastMs > 0L && (nowMs - lastMs) < CRASH_WINDOW_MS) {
            prevCount + 1
        } else {
            1
        }
        prefs.edit(commit = true) {
            putBoolean(KEY_HAS_PENDING_CRASH, true)
            putInt(KEY_CONSECUTIVE_CRASHES, nextCount)
            putLong(KEY_LAST_CRASH_EPOCH_MS, nowMs)
        }
    }

    fun formatCrashReport(
        threadName: String,
        throwable: Throwable,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date(nowMs))
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stack = sw.toString().take(MAX_LOG_CHARS - 600)
        return buildString {
            appendLine("Zephyr Weather Crash Report")
            appendLine("Time: $timestamp")
            appendLine("App: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
            appendLine("Thread: $threadName")
            appendLine("Exception: ${throwable::class.java.name}: ${throwable.message.orEmpty()}")
            appendLine()
            append(stack)
        }
    }

    fun getPendingCrashReport(context: Context): String? {
        val appCtx = context.applicationContext ?: context
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_HAS_PENDING_CRASH, false)) return null
        val file = File(appCtx.filesDir, CRASH_LOG_FILENAME)
        return runCatching {
            if (file.exists()) file.readText(Charsets.UTF_8).takeIf { it.isNotBlank() } else null
        }.getOrNull() ?: "Unexpected crash recorded on v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})."
    }

    fun getConsecutiveCrashCount(context: Context): Int {
        val appCtx = context.applicationContext ?: context
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CONSECUTIVE_CRASHES, 0)
    }

    fun dismissPendingCrash(context: Context) {
        val appCtx = context.applicationContext ?: context
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            putBoolean(KEY_HAS_PENDING_CRASH, false)
        }
    }

    fun markHealthyLaunch(context: Context) {
        val appCtx = context.applicationContext ?: context
        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit(commit = true) {
            putBoolean(KEY_HAS_PENDING_CRASH, false)
            putInt(KEY_CONSECUTIVE_CRASHES, 0)
        }
    }

    fun clearSavedAppState(context: Context) {
        val appCtx = context.applicationContext ?: context
        runCatching {
            appCtx.getSharedPreferences("zephyr_weather_prefs", Context.MODE_PRIVATE)
                .edit(commit = true) { clear() }
        }
        runCatching {
            appCtx.getSharedPreferences("zephyr_alert_cooldown_prefs", Context.MODE_PRIVATE)
                .edit(commit = true) { clear() }
        }
        runCatching {
            File(appCtx.filesDir, "zephyr_bundle_cache").deleteRecursively()
        }
        runCatching {
            appCtx.deleteDatabase("zephyr_weather_v8.db")
        }
        markHealthyLaunch(appCtx)
    }

    fun copyReportToClipboard(context: Context, report: String): Boolean {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return@runCatching false
            clipboard.setPrimaryClip(ClipData.newPlainText("Zephyr Crash Report", report))
            true
        }.getOrDefault(false)
    }

    fun sendReportByEmail(context: Context, report: String): Boolean {
        val subject = "Zephyr Weather v${BuildConfig.VERSION_NAME} Crash (${Build.MODEL}, Android ${Build.VERSION.RELEASE})"
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(DEVELOPER_EMAIL))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, report)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(Intent.createChooser(intent, "Send Crash Report"))
            true
        }.getOrDefault(false)
    }
}

/**
 * Minimal, dependency-free recovery UI shown before initializing Room/ViewModel/custom fonts
 * whenever the previous run terminated with an uncaught exception.
 */
@Composable
fun CrashRecoveryScreen(
    report: String,
    consecutiveCrashes: Int,
    onContinue: () -> Unit,
    onResetAndContinue: () -> Unit
) {
    val context = LocalContext.current
    val isGreek = remember { Locale.getDefault().language.startsWith("el") }
    var copiedNotice by remember { mutableStateOf(false) }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF07111F))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .testTag("crash_recovery_screen"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isGreek) "Ανάκτηση Σφάλματος" else "Safe Recovery Mode",
                color = Color(0xFFFBBF24),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = if (isGreek) {
                    "Η εφαρμογή έκλεισε απροσδόκητα στην προηγούμενη εκτέλεση" +
                        (if (consecutiveCrashes > 1) " ($consecutiveCrashes συνεχόμενες φορές)" else "") +
                        ". Μπορείτε να αντιγράψετε ή να στείλετε την αναφορά σφάλματος, να συνεχίσετε κανονικά ή να κάνετε επαναφορά δεδομένων."
                } else {
                    "Zephyr Weather closed unexpectedly on the previous run" +
                        (if (consecutiveCrashes > 1) " ($consecutiveCrashes times in a row)" else "") +
                        ". You can copy or email the crash log below, continue normally, or reset saved data to recover."
                },
                color = Color(0xFFE2E8F0),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Surface(
                color = Color(0xFF0D1B2E),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFF284261)),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = report,
                        color = Color(0xFFBAE6FD),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.testTag("crash_recovery_log_text")
                    )
                }
            }

            if (copiedNotice) {
                Text(
                    text = if (isGreek) "Η αναφορά αντιγράφηκε στο πρόχειρο." else "Crash report copied to clipboard.",
                    color = Color(0xFF34D399),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        copiedNotice = CrashRecoveryStore.copyReportToClipboard(context, report)
                    },
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("crash_recovery_copy_button")
                ) {
                    Text(
                        text = if (isGreek) "Αντιγραφή" else "Copy Log",
                        color = Color(0xFFBAE6FD)
                    )
                }

                OutlinedButton(
                    onClick = {
                        if (!CrashRecoveryStore.sendReportByEmail(context, report)) {
                            copiedNotice = CrashRecoveryStore.copyReportToClipboard(context, report)
                        }
                    },
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("crash_recovery_email_button")
                ) {
                    Text(
                        text = if (isGreek) "Αποστολή Email" else "Email Log",
                        color = Color(0xFF6EE7B7)
                    )
                }
            }

            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("crash_recovery_continue_button")
            ) {
                Text(
                    text = if (isGreek) "Άνοιγμα Εφαρμογής" else "Open App Normally",
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onResetAndContinue,
                border = BorderStroke(1.dp, Color(0xFFFB7185)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("crash_recovery_reset_button")
            ) {
                Text(
                    text = if (isGreek) "Επαναφορά Δεδομένων & Άνοιγμα" else "Reset Saved Data & Reopen",
                    color = Color(0xFFFDA4AF),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}
