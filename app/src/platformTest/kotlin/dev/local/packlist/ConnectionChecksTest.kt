package dev.local.packlist

import android.content.Context

fun main(args: Array<String>) {
    val sdk = args.single().toInt()
    if (sdk >= 36) {
        check(Context::class.java.getField("APP_FUNCTION_SERVICE").get(null) == ConnectionChecks.SERVICE)
        check(android.Manifest.permission::class.java.getField("EXECUTE_APP_FUNCTIONS").get(null) ==
            ConnectionChecks.EXECUTE)
        Class.forName("android.app.appfunctions.AppFunctionManager", false, Context::class.java.classLoader)
    }
    val unexpected: () -> Boolean = { throw AssertionError("Unexpected probe") }
    check(ConnectionChecks.inspect(34, unexpected, unexpected) == ConnectionChecks.Availability.OLDER_OS)
    check(ConnectionChecks.inspect(35, unexpected, unexpected) == ConnectionChecks.Availability.OLDER_OS)
    check(ConnectionChecks.inspect(36, { false }, unexpected) == ConnectionChecks.Availability.ABSENT)
    check(ConnectionChecks.inspect(36, { true }, { false }) == ConnectionChecks.Availability.NO_PERMISSION)
    check(ConnectionChecks.inspect(36, { true }, { true }) == ConnectionChecks.Availability.UNVERIFIED)
    check(ConnectionChecks.inspect(36, { throw NoClassDefFoundError() }, unexpected) ==
        ConnectionChecks.Availability.UNKNOWN)
    check(ConnectionChecks.inspect(36, { true }, { throw SecurityException() }) ==
        ConnectionChecks.Availability.UNKNOWN)
    println("PASS  AppFunctions SDK $sdk checks, missing service, permissions and uncertain eligibility")
}
