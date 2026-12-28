package dev.local.mobileagent.voice

import dev.local.mobileagent.core.ReviewDeadline
import dev.local.mobileagent.reasoning.UserRequest

enum class VoiceMode { PUSH_TO_TALK, CONVERSATION_TURN }
enum class Permission { DENIED, GRANTED, UNKNOWN }
enum class Prompt { READY, STOPPED, CLARIFY }
sealed interface VoiceResult {
    data class Request(val request: UserRequest) : VoiceResult
    object Interrupt : VoiceResult
    object Refused : VoiceResult
}
interface VoiceProvider {
    fun permission(): Permission
    fun offline(mode: VoiceMode): Boolean
    fun recognize(mode: VoiceMode, deliver: (() -> VoiceResult) -> Unit)
    fun speak(prompt: Prompt)
    fun interrupt()
    fun release()
}

// A new conversation turn always needs another explicit start.
class VoiceSession(private val provider: VoiceProvider, private val safe: () -> Boolean,
                   private val now: () -> Long) {
    private var active: ReviewDeadline? = null
    private var closing = false
    private var failed = false
    private fun eligible(mode: VoiceMode) = safe() && provider.permission() == Permission.GRANTED &&
        provider.offline(mode)
    fun stop() {
        if (active == null || closing) return
        active = null
        closing = true
        try { provider.interrupt() } catch (_: Exception) { failed = true }
        try { provider.release() } catch (_: Exception) { failed = true }
        closing = false
    }
    fun poll() {
        val current = active ?: return
        if (!runCatching { current.live() && safe() && provider.permission() == Permission.GRANTED }
                .getOrDefault(false)) stop()
    }
    fun start(mode: VoiceMode, consent: Boolean, receive: (VoiceResult) -> Unit) {
        if (active != null || failed || closing || !consent) return stop()
        val turn = ReviewDeadline.open(12_000, now) ?: return
        active = turn
        fun valid() = active === turn && turn.live() && eligible(mode) && turn.live() && active === turn
        try {
            if (!valid()) return stop()
            var consumed = false
            provider.recognize(mode) { read ->
                if (active !== turn || consumed) return@recognize
                consumed = true
                try {
                    if (!valid()) return@recognize
                    val result = read()
                    if (!valid()) return@recognize
                    stop()
                    if (!failed && turn.live() && safe() && active == null) receive(result)
                } catch (_: Exception) {
                    if (active === turn) stop()
                } finally {
                    if (active === turn) stop()
                }
            }
        } catch (_: Exception) { if (active === turn) stop() }
    }
}
