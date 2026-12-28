package app.flowtype.bubble

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import app.flowtype.DictationController
import app.flowtype.DictationState
import app.flowtype.FlowApp
import app.flowtype.R
import app.flowtype.TextSink
import app.flowtype.insert.FlowAccessibilityService
import app.flowtype.insert.InsertResult
import app.flowtype.ui.MainActivity
import app.flowtype.util.toast
import kotlin.math.abs

/**
 * The floating microphone. It runs as a microphone foreground service, which Android only lets
 * an app start while it is on screen, so it is started from [MainActivity].
 *
 * The bubble is an ordinary overlay owned by this service, not an accessibility overlay, so
 * that the accessibility permission is used for typing and nothing else.
 */
class BubbleService : Service() {

    private lateinit var windows: WindowManager
    private lateinit var controller: DictationController
    private var bubble: ImageView? = null
    private var label: TextView? = null
    private lateinit var params: WindowManager.LayoutParams

    private val settings get() = (application as FlowApp).settings

    private val sink = object : TextSink {
        private val service get() = FlowAccessibilityService.instance
        override fun targetPackage() = service?.targetPackage()
        override fun isPasswordField() = service?.isPasswordFocused() == true
        override fun insert(text: String) = service?.insert(text) ?: InsertResult.FAILED
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windows = getSystemService(WindowManager::class.java)
        controller = DictationController(this, sink, ::showState, ::showPartial)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification())
            }
        }.isSuccess
        if (!started || !Settings.canDrawOverlays(this)) {
            toast("Open FlowType and finish setup to start the bubble.")
            stopSelf()
        } else {
            showBubble()
        }
        // Restarting from the background is not allowed for a microphone service.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        controller.cancel()
        FlowAccessibilityService.onTypingChanged = null
        bubble?.let { windows.removeView(it) }
        label?.let { windows.removeView(it) }
        bubble = null
        label = null
        running = false
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bubble?.let {
            clamp()
            windows.updateViewLayout(it, params)
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun showBubble() {
        if (bubble != null) return
        val view = ImageView(this).apply {
            setImageResource(R.drawable.ic_flowtype)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(IDLE_COLOR)
            }
            elevation = dp(6).toFloat()
            contentDescription = "Dictate with FlowType"
        }
        params = overlayParams(dp(56), dp(56), touchable = true).apply {
            x = settings.bubbleX
            y = settings.bubbleY
        }
        clamp()
        view.setOnTouchListener(DragOrTap())
        view.setOnClickListener { controller.toggle() }
        view.setOnLongClickListener {
            controller.cancel()
            true
        }
        windows.addView(view, params)
        bubble = view
        running = true
        FlowAccessibilityService.onTypingChanged = ::updateVisibility
        updateVisibility()
    }

    private fun overlayParams(width: Int, height: Int, touchable: Boolean) = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        // Not focusable, so that the text field underneath keeps its cursor.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            (if (touchable) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE),
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun clamp() {
        val (width, height) = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windows.currentWindowMetrics.bounds.let { it.width() to it.height() }
        } else {
            resources.displayMetrics.let { it.widthPixels to it.heightPixels }
        }
        params.x = params.x.coerceIn(0, (width - dp(56)).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (height - dp(56)).coerceAtLeast(0))
    }

    private fun updateVisibility() {
        val hide = settings.bubbleOnlyWhileTyping &&
            FlowAccessibilityService.instance?.knowsWhenTyping == true &&
            !FlowAccessibilityService.typing &&
            controller.state == DictationState.IDLE
        bubble?.visibility = if (hide) View.GONE else View.VISIBLE
    }

    private fun showState(state: DictationState) {
        (bubble?.background as? GradientDrawable)?.setColor(
            when (state) {
                DictationState.IDLE -> IDLE_COLOR
                DictationState.LISTENING -> LISTENING_COLOR
                DictationState.PROCESSING -> BUSY_COLOR
            },
        )
        if (state == DictationState.IDLE) {
            label?.let { windows.removeView(it) }
            label = null
        } else if (state == DictationState.LISTENING) {
            showPartial("Listening…")
        }
        updateVisibility()
    }

    private fun showPartial(text: String) {
        val view = label ?: TextView(this).apply {
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            maxLines = 3
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(Color.argb(220, 20, 20, 30))
            }
        }.also {
            val layout = overlayParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                touchable = false,
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(48)
                // Android 12 blocks touches through anything more opaque than this.
                alpha = 0.8f
            }
            windows.addView(it, layout)
            label = it
        }
        view.text = text.takeLast(PARTIAL_CHARS)
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Floating microphone", NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_flowtype)
            .setContentTitle("FlowType is ready")
            .setContentText("Tap the bubble to dictate. Hold it to discard.")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_flowtype), "Stop", stop).build())
            .build()
    }

    /** Moves the bubble when dragged, and passes taps and long presses through. */
    private inner class DragOrTap : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var held = false
        private var pending: Runnable? = null

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    held = false
                    pending = Runnable {
                        held = true
                        view.performLongClick()
                    }.also { view.postDelayed(it, ViewConfiguration.getLongPressTimeout().toLong()) }
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val slop = ViewConfiguration.get(view.context).scaledTouchSlop
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        pending?.let { view.removeCallbacks(it) }
                    }
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        clamp()
                        windows.updateViewLayout(view, params)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    pending?.let { view.removeCallbacks(it) }
                    if (dragging) {
                        settings.bubbleX = params.x
                        settings.bubbleY = params.y
                    } else if (!held) {
                        view.performClick()
                    }
                }
                MotionEvent.ACTION_CANCEL -> pending?.let { view.removeCallbacks(it) }
            }
            return true
        }
    }

    companion object {
        private const val CHANNEL = "bubble"
        private const val NOTIFICATION_ID = 1
        private const val PARTIAL_CHARS = 140
        private const val ACTION_STOP = "app.flowtype.STOP"
        private val IDLE_COLOR = Color.rgb(74, 58, 255)
        private val LISTENING_COLOR = Color.rgb(220, 40, 70)
        private val BUSY_COLOR = Color.rgb(230, 150, 20)

        var running = false
            private set

        fun start(context: Context) {
            running = true // So that the setup screen updates at once. Cleared if starting fails.
            context.startForegroundService(Intent(context, BubbleService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
            running = false
        }
    }
}
