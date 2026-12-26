package dev.local.packlist

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

// The ordinary and voice builds compile only this resolver. No runtime switch.
internal fun resolveApproved(pm: PackageManager, request: Request, intent: Intent): ActivityInfo? {
    val pkg = request.app.pkg
    val match = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
    val activity = pm.resolveActivity(intent, match)?.activityInfo ?: return null
    if (activity.packageName != pkg || activity.permission != null) return null
    return activity
}

internal fun trustedSource(pm: PackageManager, app: ApplicationInfo): Boolean {
    // Restrict provenance as well as the package name. This is not publisher attestation.
    val factory = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
    return app.flags and factory != 0 ||
        pm.getInstallSourceInfo(app.packageName).installingPackageName == "com.android.vending"
}
