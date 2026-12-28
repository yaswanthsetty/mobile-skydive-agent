package dev.local.mobileagent.ui

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import java.lang.reflect.Modifier

fun main() {
    val activity = Activity::class.java
    for (name in listOf("isInMultiWindowMode", "isInPictureInPictureMode", "isDestroyed", "isFinishing",
        "hasWindowFocus")) check(activity.getMethod(name).returnType == Boolean::class.javaPrimitiveType)
    for (name in listOf("onPause", "onResume"))
        check(Modifier.isProtected(activity.getDeclaredMethod(name).modifiers))
    check(activity.getMethod("onWindowFocusChanged", Boolean::class.javaPrimitiveType).returnType == Void.TYPE)
    check(WindowManager.LayoutParams.FLAG_SECURE == 0x2000)
    check(KeyguardManager::class.java.getMethod("isDeviceLocked").returnType == Boolean::class.javaPrimitiveType)
    check(SystemClock::class.java.getMethod("elapsedRealtime").returnType == Long::class.javaPrimitiveType)
    check(View::class.java.getMethod("isAccessibilityDataSensitive").returnType == Boolean::class.javaPrimitiveType)
    check(View::class.java.getMethod("getGlobalVisibleRect", android.graphics.Rect::class.java).returnType ==
        Boolean::class.javaPrimitiveType)
    check(Context::class.java.getMethod("checkSelfPermission", String::class.java).returnType == Integer.TYPE)
    check(PackageManager.PERMISSION_GRANTED == 0 && PackageManager.PERMISSION_DENIED == -1)
    println("PASS SDK signatures for window, lifecycle, visibility, clock and permission state")
}
