package dev.local.packlist

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract

class IntentGateway(
    private val packages: () -> PackageManager,
    private val screen: () -> Environment,
    private val open: (Intent, Destination) -> Unit
) : Gateway {
    override fun environment() = screen()

    private fun intent(request: Request): Intent {
        val message = when (request) {
            is Request.Search -> Intent(Intent.ACTION_VIEW,
                Uri.parse("geo:0,0?q=" + Uri.encode(request.task.search)))
            is Request.Draft -> Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
                putExtra(CalendarContract.Events.TITLE, request.title)
                putExtra(CalendarContract.Events.DESCRIPTION, request.description)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, request.begin.toEpochMilli())
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, request.end.toEpochMilli())
            }
        }
        return message.setPackage(request.app.pkg)
    }

    override fun resolve(request: Request): HandlerId? {
        val pm = packages()
        val pkg = request.app.pkg
        val activity = resolveApproved(pm, request, intent(request)) ?: return null
        if (activity.packageName != pkg || !activity.exported || !activity.enabled) return null
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val info = pm.getPackageInfo(pkg, flags)
        val app = info.applicationInfo ?: return null
        if (!app.enabled || app.uid != activity.applicationInfo.uid || app.packageName != pkg ||
            app.flags and ApplicationInfo.FLAG_SUSPENDED != 0 || pm.isInstantApp(pkg)) return null

        if (!trustedSource(pm, app)) return null
        val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: return null
        return HandlerId(pkg, activity.name, app.uid, info.lastUpdateTime, signer.toCharsString())
    }

    override fun stage(request: Request, target: HandlerId): () -> Unit {
        check(target.pkg == request.app.pkg)
        val destination = ComponentName(target.pkg, target.activity)
        val message = intent(request).setComponent(destination)
        // Read back the actual Android object at the last boundary before dispatch.
        check(message.component == destination && message.`package` == request.app.pkg &&
            message.flags == 0 && message.clipData == null && message.selector == null &&
            message.categories == null && message.type == null)
        when (request) {
            is Request.Search -> {
                check(message.action == Intent.ACTION_VIEW && message.extras == null)
                check(message.dataString == "geo:0,0?q=" + Uri.encode(request.task.search))
            }
            is Request.Draft -> {
                check(message.action == Intent.ACTION_INSERT && message.data == CalendarContract.Events.CONTENT_URI)
                check(message.extras?.keySet() == setOf(CalendarContract.Events.TITLE,
                    CalendarContract.Events.DESCRIPTION, CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                    CalendarContract.EXTRA_EVENT_END_TIME))
                check(message.getStringExtra(CalendarContract.Events.TITLE) == request.title)
                check(message.getStringExtra(CalendarContract.Events.DESCRIPTION) == request.description)
                check(message.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, -1) == request.begin.toEpochMilli())
                check(message.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, -1) == request.end.toEpochMilli())
            }
        }
        return { open(message, request.app) }
    }
}
