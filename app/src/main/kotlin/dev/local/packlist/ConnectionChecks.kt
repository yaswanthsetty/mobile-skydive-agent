package dev.local.packlist

// Use the public service name so a legacy SDK 35 build does not link API 36
// classes. The SDK 36 host test checks both constants against android.jar.
object ConnectionChecks {
    const val SERVICE = "app_function"
    const val EXECUTE = "android.permission.EXECUTE_APP_FUNCTIONS"

    enum class Availability(val explanation: String) {
        OLDER_OS("This check requires Android 16 or later."),
        ABSENT("Android did not provide the AppFunctions service."),
        NO_PERMISSION("Service present. Dayplan has no permission to call app functions."),
        UNVERIFIED("Service and permission present. Caller eligibility and providers remain unverified."),
        UNKNOWN("Could not establish AppFunctions availability.")
    }

    // Nothing here authorizes invocation. Android enforces additional allowlists.
    fun inspect(
        sdk: Int,
        servicePresent: () -> Boolean,
        hasPermission: () -> Boolean
    ): Availability {
        if (sdk < 36) return Availability.OLDER_OS
        return try {
            when {
                !servicePresent() -> Availability.ABSENT
                !hasPermission() -> Availability.NO_PERMISSION
                else -> Availability.UNVERIFIED
            }
        } catch (_: Exception) {
            Availability.UNKNOWN
        } catch (_: LinkageError) {
            Availability.UNKNOWN
        }
    }
}
