package com.autoclicker.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.autoclicker.app.R
import com.autoclicker.app.data.AppDatabase
import com.autoclicker.app.data.MacroRepository
import com.autoclicker.app.engine.AccessibilityGestureDispatcher
import com.autoclicker.app.engine.GestureDispatcher
import com.autoclicker.app.engine.MacroEngine
import com.autoclicker.app.engine.RootGestureDispatcher
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.overlay.OverlayManager
import com.autoclicker.app.overlay.PickerBus
import com.autoclicker.app.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Foreground service that hosts the [MacroEngine], the floating control bubble, and the
 * coordinate picker. Started when the user arms a macro or requests a coordinate pick.
 */
class MacroForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val repository by lazy { MacroRepository(AppDatabase.get(this).macroDao()) }
    private val overlay by lazy { OverlayManager(this) }

    private val accessibilityDispatcher =
        AccessibilityGestureDispatcher { ClickAccessibilityService.instance }
    private val rootDispatcher = RootGestureDispatcher()

    private val engine = MacroEngine(::resolveDispatcher)

    private var armedMacro: Macro? = null
    private var runJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        // Reflect engine state onto the bubble + notification.
        engine.state
            .onEach { state ->
                val label = when {
                    !state.running -> "Ready"
                    state.totalLoops <= 0 -> "Loop ${state.currentLoop} · step ${state.currentStep}/${state.totalSteps}"
                    else -> "Loop ${state.currentLoop}/${state.totalLoops} · step ${state.currentStep}/${state.totalSteps}"
                }
                overlay.updateBubble(running = state.running, label = label)
                updateNotification(if (state.running) label else "Tap ▶ on the bubble to run")
            }
            .launchIn(serviceScope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        when (intent?.action) {
            ACTION_ARM -> serviceScope.launch { arm(intent.getLongExtra(EXTRA_MACRO_ID, -1L)) }
            ACTION_TOGGLE -> toggle()
            ACTION_PICK -> showPicker(intent.getBooleanExtra(EXTRA_SWIPE, false))
            ACTION_STOP -> stopEverything()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        runJob?.cancel()
        overlay.teardown()
        serviceScope.cancel()
        super.onDestroy()
    }

    // --- Actions ----------------------------------------------------------------------

    private suspend fun arm(macroId: Long) {
        val macro = repository.getMacro(macroId)
        if (macro == null) {
            stopEverything()
            return
        }
        armedMacro = macro
        overlay.showBubble(onToggle = { toggle() }, onClose = { stopEverything() })
        updateNotification("Armed: ${macro.name}")
    }

    private fun toggle() {
        if (runJob?.isActive == true) {
            runJob?.cancel()
            runJob = null
            return
        }
        val macro = armedMacro ?: return
        runJob = serviceScope.launch {
            runCatching { engine.execute(macro) }
                .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
        }
    }

    private fun showPicker(swipeMode: Boolean) {
        overlay.showPicker(
            swipeMode = swipeMode,
            onConfirm = { result ->
                PickerBus.publish(result)
                bringAppToFront()
            },
            onCancel = { bringAppToFront() }
        )
    }

    private fun stopEverything() {
        runJob?.cancel()
        runJob = null
        overlay.teardown()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun bringAppToFront() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        startActivity(intent)
    }

    private fun resolveDispatcher(mode: EngineMode): GestureDispatcher = when (mode) {
        EngineMode.ROOT -> if (rootDispatcher.isReady()) rootDispatcher else accessibilityDispatcher
        EngineMode.ACCESSIBILITY, EngineMode.DEFAULT -> accessibilityDispatcher
    }

    // --- Notification -----------------------------------------------------------------

    private fun startAsForeground() {
        createChannel()
        val notification = buildNotification("Tap ▶ on the bubble to run")
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, MacroForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("AutoClicker")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_play)
            .setOngoing(true)
            .addAction(R.drawable.ic_stop, "Stop", stopIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AutoClicker service",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Shows while a macro is armed or running." }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        private const val CHANNEL_ID = "autoclicker_macro"
        private const val NOTIFICATION_ID = 42

        const val ACTION_ARM = "com.autoclicker.app.ARM"
        const val ACTION_TOGGLE = "com.autoclicker.app.TOGGLE"
        const val ACTION_PICK = "com.autoclicker.app.PICK"
        const val ACTION_STOP = "com.autoclicker.app.STOP"
        const val EXTRA_MACRO_ID = "macro_id"
        const val EXTRA_SWIPE = "swipe"

        /** Arm [macroId]: show the control bubble so the user can run it over other apps. */
        fun arm(context: Context, macroId: Long) {
            val intent = Intent(context, MacroForegroundService::class.java).apply {
                action = ACTION_ARM
                putExtra(EXTRA_MACRO_ID, macroId)
            }
            context.startService(intent)
        }

        /** Launch the coordinate picker; result is delivered via [PickerBus]. */
        fun pick(context: Context, swipe: Boolean) {
            val intent = Intent(context, MacroForegroundService::class.java).apply {
                action = ACTION_PICK
                putExtra(EXTRA_SWIPE, swipe)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MacroForegroundService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
