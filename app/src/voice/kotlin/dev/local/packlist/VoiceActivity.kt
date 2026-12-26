package dev.local.packlist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.CheckBox
import android.widget.LinearLayout

// Compiled only for the optional, non-exported voice preview.
class VoiceActivity : GuardedActivity() {
    private lateinit var page: LinearLayout
    private lateinit var consent: CheckBox
    private lateinit var local: CheckBox
    private var recognizer: SpeechRecognizer? = null
    private val cleanup = RecognitionCleanup()
    private val gate = VoiceGate(SystemClock::elapsedRealtime) {
        runCatching { permitted() && environmentFor(page).allowsAgent() }.getOrDefault(false)
    }

    private fun permitted() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

    override fun running() = gate.current != null
    override fun allowedControl() = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        page = installPage("Voice preview")
        page.addView(label("Suggest an outing", 21, true))
        page.addView(label("One US English phrase, up to 12 seconds. Your phone’s on-device speech " +
            "service processes microphone audio. Dayplan keeps only matching stop names. " +
            "Do not say personal details or passwords. Tap anywhere to cancel.", 16))
        page.addView(label("Try “coffee then study then walk”. Choose up to five.", 16, true))
        page.addView(label(Errand.entries.joinToString(" · ") { it.title }, 15))
        page.addView(action("Request microphone permission", ink) {
            if (!permitted()) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_REQUEST)
            else if (!cleanup.failed) status.text = "Permission granted. Ready for consent."
        })
        consent = option("I consent to one microphone session")
        local = option("Allow Dayplan and on-device speech only")
        page.addView(consent)
        page.addView(local)
        page.addView(action("Check support and listen once", green) { begin() })
        page.addView(action("Back to plan", ink) { finish() })
        status.text = "Listening has not started."
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>,
                                            grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != MIC_REQUEST) return
        // Permission is never consent to start. Discard any pre-dialog grants.
        val granted = permissions.singleOrNull() == Manifest.permission.RECORD_AUDIO &&
            grantResults.singleOrNull() == PackageManager.PERMISSION_GRANTED && permitted()
        end(if (granted) "Permission granted. Choose both grants to continue."
            else "Microphone permission not granted. No listening started.")
    }

    override fun cancel() {
        backStop.watch(false)
        gate.stop()
        handler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        consent.isChecked = false
        local.isChecked = false
        status.text = if (cleanup.failed)
            "Could not confirm speech shutdown. Check Android’s microphone indicator. Close this preview."
        else "Voice session ended."
    }

    private fun releaseRecognizer(): Boolean {
        val old = recognizer ?: return false
        recognizer = null
        cleanup.close(old::cancel, old::destroy)
        return !cleanup.failed
    }

    private fun end(message: String) {
        cancel()
        if (!cleanup.failed) status.text = message
    }

    private fun begin() {
        if (running() || cleanup.failed) return cancel()
        val run = gate.begin(consent.isChecked, local.isChecked)
            ?: return end("Check microphone access, both grants and screen safety.")
        backStop.watch(true)
        status.text = "Checking local support · Tap to stop"
        monitor(run)
        try {
            check(SpeechRecognizer.isOnDeviceRecognitionAvailable(this))
            check(gate.live(run))
            val service = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            recognizer = service
            check(gate.live(run))
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            service.setRecognitionListener(Listener(run))
            check(gate.live(run))
            service.checkRecognitionSupport(request, mainExecutor, object : RecognitionSupportCallback {
                override fun onSupportResult(support: RecognitionSupport) {
                    if (gate.current !== run) return
                    try {
                        check(gate.installed(run, support.installedOnDeviceLanguages, support.onlineLanguages))
                        status.text = "Listening once · Tap to stop"
                        service.startListening(request)
                    } catch (_: Exception) {
                        end("Stopped. Installed US English support required.")
                    }
                }

                override fun onError(error: Int) {
                    if (gate.current === run) end("Could not verify offline support.")
                }
            })
        } catch (_: Exception) {
            end("On-device recognition unavailable.")
        }
    }

    private fun monitor(run: VoiceGate.Run) {
        handler.postDelayed({
            if (gate.current === run) {
                if (gate.live(run)) monitor(run) else cancel()
            }
        }, 200)
    }

    private inner class Listener(val run: VoiceGate.Run) : RecognitionListener {
        override fun onResults(results: Bundle?) {
            if (gate.current !== run) return
            val tasks = try {
                gate.finish(run, results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty(),
                    ::releaseRecognizer)
            } catch (_: Exception) { null }
            cancel()
            if (cleanup.failed) return
            if (tasks == null) {
                status.text = "No matching plan. Voice session ended."
                return
            }
            // Return only closed vocabulary identifiers. No transcript leaves this activity.
            setResult(RESULT_OK, Intent().putExtra("stops", tasks.map { it.ordinal }.toIntArray()))
            finish()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (gate.current !== run) return
            val stopRequested = runCatching {
                LocalCommands.interrupt(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION))
            }.getOrDefault(true)
            if (stopRequested || !gate.live(run)) cancel()
        }

        override fun onError(error: Int) {
            if (gate.current === run) end("Recognition stopped. No changes.")
        }

        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private companion object {
        const val MIC_REQUEST = 11
    }
}
