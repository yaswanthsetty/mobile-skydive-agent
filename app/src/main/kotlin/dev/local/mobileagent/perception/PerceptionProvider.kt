package dev.local.mobileagent.perception

interface PerceptionProvider {
    // Check non-content metadata before looking at the owned controls.
    fun window(): WindowState
    fun observe(): ScreenSnapshot
}
interface OwnedSurfaceProvider : PerceptionProvider
interface CooperatingSourceProvider : PerceptionProvider {
    fun revoke()
}
