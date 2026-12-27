package dev.local.packlist

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

abstract class GuardedActivity : Activity() {
    protected val ink = Color.rgb(24, 48, 51)
    protected val green = Color.rgb(0, 100, 83)
    protected val red = Color.rgb(167, 39, 47)
    protected val paper = Color.rgb(244, 247, 241)
    protected val handler = Handler(Looper.getMainLooper())
    protected lateinit var status: TextView
    protected lateinit var stop: Button
    protected lateinit var approve: Button
    protected lateinit var scroll: ScrollView
    protected val backStop by lazy { BackStop(onBackInvokedDispatcher, ::cancel) }
    private var foreground = false
    private var swallowingGesture = false
    private var setupGrants: RunGrants? = null

    protected fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    protected fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    protected fun label(value: String, size: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(6), 0, dp(6))
    }

    protected fun action(value: String, tint: Int, run: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(tint)
        minHeight = dp(54)
        setOnClickListener { run() }
    }

    protected fun option(value: String) = CheckBox(this).apply {
        text = value
        textSize = 16f
        setTextColor(ink)
        minHeight = dp(48)
        buttonTintList = ColorStateList.valueOf(green)
        isSaveEnabled = false
    }

    protected abstract fun cancel()
    protected abstract fun running(): Boolean
    protected open fun allowedControl(): View? = approve

    protected fun clearSetup() {
        setupGrants?.clear()
        setupGrants = null
    }

    protected inner class RunGrants(
        consentLabel: String,
        appLabel: String,
        private val additionalCheck: (CheckBox) -> Boolean = { true }
    ) {
        val consent = option(consentLabel)
        val allow = option(appLabel)
        private val labels = mapOf(consent to consentLabel, allow to appLabel)
        private val window = GrantWindow(SystemClock::elapsedRealtime)
        private val monitor = object : Runnable {
            override fun run() {
                if (setupGrants !== this@RunGrants || !window.active) return
                if (!window.live() || !intact()) return revoke()
                handler.postDelayed(this, 500)
            }
        }

        init {
            clearSetup()
            setupGrants = this
            bind(consent, GrantWindow.Grant.CONSENT)
            bind(allow, GrantWindow.Grant.APP)
        }

        private fun bind(box: CheckBox, grant: GrantWindow.Grant) {
            box.setOnCheckedChangeListener { _, checked ->
                if (!checked) window.uncheck(grant)
            }
            box.setOnClickListener {
                if (setupGrants !== this) return@setOnClickListener
                if (!intact() || !fullyVisible(box)) return@setOnClickListener revoke()
                if (!box.isChecked) return@setOnClickListener
                if (!window.select(grant)) return@setOnClickListener revoke()
                handler.removeCallbacks(monitor)
                handler.postDelayed(monitor, 500)
            }
        }

        // Users on compact screens may scroll between the two selections.
        // Require the whole label at selection, then the same attached controls.
        private fun intact() = runCatching {
            labels.keys.all { safeHierarchy(it) && environmentFor(it).allowsAgent() } &&
                labels.keys.all(additionalCheck) &&
                labels.all { (box, expected) ->
                    box.isEnabled && box.isClickable && box.hasOnClickListeners() && box.text == expected
                }
        }.getOrDefault(false)

        fun clear() {
            handler.removeCallbacks(monitor)
            window.clear()
            consent.isChecked = false
            allow.isChecked = false
        }

        private fun revoke() {
            clear()
            status.text = "Setup expired or unsafe. Choose both grants again."
        }

        fun consume(): Boolean {
            val accepted = setupGrants === this && intact() && consent.isChecked && allow.isChecked &&
                window.consume()
            clear()
            return accepted
        }
    }

    protected fun safeHierarchy(view: View): Boolean {
        // isShown and getGlobalVisibleRect ignore alpha. Require an opaque
        // view hierarchy for Stop, approval controls and reviewed data.
        var current: View? = view
        while (current != null) {
            if (current.alpha != 1f || current.isAccessibilityDataSensitive ||
                current.clipBounds != null || !current.matrix.isIdentity) return false
            current = current.parent as? View
        }
        return true
    }

    protected fun fullyVisible(view: View, requireEnabled: Boolean = true): Boolean {
        if (!safeHierarchy(view)) return false
        val bounds = Rect()
        if (view is TextView) {
            // A visible TextView can still hide an ellipsized or truncated payload.
            val layout = view.layout ?: return false
            val lines = layout.lineCount
            if (lines < 1 || view.scrollX != 0 || view.scrollY != 0 ||
                layout.text.toString() != view.text.toString() ||
                layout.getLineEnd(lines - 1) != view.text.length ||
                layout.height > view.height - view.compoundPaddingTop - view.compoundPaddingBottom ||
                (0 until lines).any { layout.getEllipsisCount(it) > 0 }) return false
        }
        return view.isShown && (!requireEnabled || view.isEnabled) && view.width > 0 && view.height > 0 &&
            view.getGlobalVisibleRect(bounds) &&
            bounds.width() == view.width && bounds.height() == view.height
    }

    protected fun visibleApproval(expected: String) =
        fullyVisible(approve, requireEnabled = false) && approve.text == expected

    protected fun installPage(title: String): LinearLayout {
        if (Build.VERSION.SDK_INT < 35) {
            @Suppress("DEPRECATION")
            window.setDecorFitsSystemWindows(false)
        }
        val root = column().apply {
            setBackgroundColor(paper)
            setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(safe.left + dp(20), safe.top + dp(8), safe.right + dp(20), safe.bottom)
                insets
            }
        }
        val bar = LinearLayout(this).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        bar.addView(label(title, 23, true), LinearLayout.LayoutParams(0, -2, 1f))
        stop = action("Stop", red) { cancel() }
        bar.addView(stop)
        root.addView(bar)
        status = label("Ready", 16, true).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(status)
        approve = action("Approve", green) {}
        root.addView(approve)
        scroll = ScrollView(this)
        val page = column()
        scroll.addView(page)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        approve.visibility = View.GONE
        setContentView(root)
        return page
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) swallowingGesture = false
        val obscured = event.flags and (MotionEvent.FLAG_WINDOW_IS_OBSCURED or
            MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0
        // A system gesture may take ownership before the Back animation
        // callback. Discard pre-approval grants on a cancelled stream too.
        if (obscured || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN ||
            event.actionMasked == MotionEvent.ACTION_CANCEL) {
            if (::stop.isInitialized) cancel()
            swallowingGesture = true
        } else if (event.actionMasked == MotionEvent.ACTION_DOWN && running()) {
            val bounds = Rect()
            val control = allowedControl()
            val reviewing = control != null && fullyVisible(control) && control.getGlobalVisibleRect(bounds) &&
                bounds.contains(event.x.toInt(), event.y.toInt())
            if (!reviewing) {
                cancel()
                // Don't let the same tap activate a newly revealed control.
                swallowingGesture = true
            }
        }
        return swallowingGesture || super.dispatchTouchEvent(event)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && running()) {
            cancel()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL && running()) cancel()
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
    }

    override fun onPause() {
        foreground = false
        backStop.release()
        cancel()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && ::stop.isInitialized) cancel()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        cancel()
    }

    protected fun environmentFor(panel: View): Environment {
        val lock = getSystemService(KeyguardManager::class.java)
        val power = getSystemService(PowerManager::class.java)
        val flags = window.attributes.flags
        return Environment(
            owner = packageName,
            foreground = foreground && hasWindowFocus() && !isFinishing && !isDestroyed &&
                !isInMultiWindowMode && !isInPictureInPictureMode,
            unlocked = power?.isInteractive == true && lock != null &&
                !lock.isKeyguardLocked && !lock.isDeviceLocked,
            protectedWindow = flags and WindowManager.LayoutParams.FLAG_SECURE != 0,
            safePanel = panel.isShown && panel.isAttachedToWindow && !panel.isAccessibilityDataSensitive &&
                panel.rootView === window.decorView && fullyVisible(stop) &&
                stop.isClickable && stop.hasOnClickListeners() && stop.text == "Stop"
        )
    }

}
