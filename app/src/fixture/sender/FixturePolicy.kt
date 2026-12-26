package dev.local.packlist

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

private const val PERMISSION = "dev.local.dayplan.receiver.permission.DRAFT"

internal fun resolveApproved(pm: PackageManager, request: Request, intent: Intent): ActivityInfo? {
    if (!fixtureDraft(request)) return null
    val pkg = Destination.FIXTURE.pkg
    val name = "$pkg.DraftActivity"
    if (intent.`package` != pkg) return null
    val match = PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
    val activity = pm.resolveActivity(intent.setClassName(pkg, name), match)?.activityInfo ?: return null
    return activity.takeIf { it.packageName == pkg && it.name == name && it.permission == PERMISSION }
}

internal fun trustedSource(pm: PackageManager, app: ApplicationInfo): Boolean =
    app.packageName == Destination.FIXTURE.pkg && app.flags and ApplicationInfo.FLAG_TEST_ONLY != 0 &&
        pm.checkSignatures(AGENT_PACKAGE, app.packageName) == PackageManager.SIGNATURE_MATCH &&
        pm.checkPermission(PERMISSION, AGENT_PACKAGE) == PackageManager.PERMISSION_GRANTED
