package dev.local.packlist

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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

class MainActivity : Activity() {
    private val ink = Color.rgb(24, 48, 51)
    private val green = Color.rgb(0, 100, 83)
    private val red = Color.rgb(167, 39, 47)
    private val paper = Color.rgb(244, 247, 241)
    private val handler = Handler(Looper.getMainLooper())
    private val session = Session(OwnedPanel(), SystemClock::elapsedRealtime)
    private val rows = mutableMapOf<Item, CheckBox>()
    private lateinit var list: LinearLayout
    private lateinit var setup: LinearLayout
    private lateinit var consent: CheckBox
    private lateinit var allow: CheckBox
    private lateinit var status: TextView
    private lateinit var stop: Button
    private lateinit var approve: Button
    private lateinit var scroll: ScrollView
    private var foreground = false
    private var automatedClick = false
    private var swallowingGesture = false

    private fun dp(n: Int) = (n * resources.displayMetrics.density + 0.5f).toInt()
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun label(value: String, size: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(ink)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun action(value: String, tint: Int, run: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        setTextColor(Color.WHITE)
        backgroundTintList = ColorStateList.valueOf(tint)
        minHeight = dp(54)
        setOnClickListener { run() }
    }

    private fun option(value: String) = CheckBox(this).apply {
        text = value
        textSize = 16f
        setTextColor(ink)
        minHeight = dp(48)
        buttonTintList = ColorStateList.valueOf(green)
        isSaveEnabled = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
        bar.addView(label("Packlist Lab", 23, true), LinearLayout.LayoutParams(0, -2, 1f))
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
        page.addView(label("Day hike", 21, true))
        list = column().apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
            }
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        for (item in Item.entries) {
            val box = option(item.label).apply {
                // CompoundButton toggles before reporting whether a listener handled the click.
                setOnClickListener { if (!automatedClick) interruptRun() }
            }
            rows[item] = box
            list.addView(box)
        }
        page.addView(list)
        setup = column()
        page.addView(setup)
        setup.addView(label("Run a local task", 19, true))
        setup.addView(label("The agent reads and clicks only these three checkboxes for up to " +
            "one minute. Pack checks missing items. Clear asks before each removal. " +
            "Nothing is saved or sent. Stop or touch the list to take over.", 15))
        consent = option("I consent to one run")
        allow = option("Allow only Packlist Lab ($DEMO_PACKAGE)")
        setup.addView(consent)
        setup.addView(allow)
        setup.addView(action("Pack missing items", green) { start(Goal.PACK) })
        setup.addView(action("Review and clear", ink) { start(Goal.CLEAR) })
        setContentView(root)
        render()
    }

    private fun start(goal: Goal) {
        val apps = if (allow.isChecked) setOf(DEMO_PACKAGE) else emptySet()
        session.start(goal, consent.isChecked, apps)
        consent.isChecked = false
        allow.isChecked = false
        scroll.scrollTo(0, 0)
        render()
    }

    private fun render() {
        handler.removeCallbacksAndMessages(null)
        val current = session.status
        setup.visibility = if (current is Status.Done) View.VISIBLE else View.GONE
        approve.visibility = View.GONE
        approve.setOnClickListener(null)
        status.text = when (current) {
            is Status.Done -> current.message
            is Status.Pending -> {
                val item = current.item.label
                if (current.goal == Goal.CLEAR) {
                    approve.visibility = View.VISIBLE
                    approve.isEnabled = false
                    // Require a distinct, deliberate press for each new item.
                    handler.postDelayed({
                        if (session.status === current) {
                            approve.isEnabled = true
                            approve.setOnClickListener {
                                session.approveClear(current)
                                render()
                            }
                        }
                    }, 700)
                    approve.text = "Uncheck $item"
                    "Paused · Clear the checkmark for $item? Stop cancels."
                } else {
                    "Running · Checking $item next. Touch to stop."
                }
            }
        }
        if (current is Status.Pending) schedule(current)
    }

    private fun schedule(ticket: Status.Pending) {
        handler.postDelayed({
            if (session.status === ticket) {
                session.tick(ticket)
                if (session.status === ticket) schedule(ticket) else render()
            }
        }, 1_500)
    }

    private fun cancel() {
        session.stop()
        consent.isChecked = false
        allow.isChecked = false
        render()
    }

    private fun interruptRun() {
        if (session.status is Status.Pending) cancel()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) swallowingGesture = false
        val obscured = event.flags and (MotionEvent.FLAG_WINDOW_IS_OBSCURED or
            MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0
        if (obscured || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            if (::setup.isInitialized) cancel()
            swallowingGesture = true
        } else if (event.actionMasked == MotionEvent.ACTION_DOWN && session.status is Status.Pending) {
            val bounds = Rect()
            val reviewing = approve.isEnabled && approve.isShown && approve.getGlobalVisibleRect(bounds) &&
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
        if (event.action == KeyEvent.ACTION_DOWN && session.status is Status.Pending) {
            cancel()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_SCROLL) interruptRun()
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onResume() {
        super.onResume()
        foreground = true
    }

    override fun onPause() {
        foreground = false
        cancel()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus && ::setup.isInitialized) cancel()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        cancel()
    }

    private inner class OwnedPanel : Panel {
        override fun environment(): Environment {
            val lock = getSystemService(KeyguardManager::class.java)
            val power = getSystemService(PowerManager::class.java)
            val flags = window.attributes.flags
            val bounds = Rect()
            return Environment(
                owner = packageName,
                foreground = foreground && hasWindowFocus() && !isFinishing && !isDestroyed &&
                    !isInMultiWindowMode && !isInPictureInPictureMode,
                unlocked = power?.isInteractive == true && lock != null &&
                    !lock.isKeyguardLocked && !lock.isDeviceLocked,
                protectedWindow = flags and WindowManager.LayoutParams.FLAG_SECURE != 0,
                safePanel = list.isShown && list.isAttachedToWindow && !list.isAccessibilityDataSensitive &&
                    list.rootView === window.decorView && stop.isShown && stop.isEnabled &&
                    stop.getGlobalVisibleRect(bounds) && bounds.height() == stop.height &&
                    bounds.width() == stop.width
            )
        }

        private fun target(index: Int, item: Item): CheckBox {
            val box = list.getChildAt(index)
            check(box is CheckBox && box === rows[item] && box.isShown && box.isEnabled &&
                box.isClickable && !box.isAccessibilityDataSensitive && !box.onCheckIsTextEditor())
            return box
        }

        override fun read(): List<Row> {
            check(list.childCount == Item.entries.size)
            return Item.entries.mapIndexed { index, item -> Row(item, target(index, item).isChecked) }
        }

        override fun click(item: Item): Boolean {
            automatedClick = true
            try {
                return target(item.ordinal, item).performClick()
            } finally {
                automatedClick = false
            }
        }
    }
}
