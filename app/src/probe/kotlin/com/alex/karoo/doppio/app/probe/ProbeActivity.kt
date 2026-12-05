package com.alex.karoo.doppio.app.probe

import android.app.Activity
import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Button
import android.widget.TextView
import com.alex.karoo.doppio.app.R

/**
 * The probe's launcher. It sets the switches of the tiles ([ProbeSwitches]), runs the glyph
 * check in the activity's process (S1) and logs the clock forms (S15). It logs its own `uiMode`,
 * locale and clock at create and at each configuration change, for the activity and for the
 * application (S4, S10), and the key code and scan code of every key down and up (S9). Its
 * screen shows the switches and the newest lines of the log.
 */
class ProbeActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var frames: Button
    private lateinit var filled: Button
    private lateinit var keys: Button

    private val appCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            ProbeLog.i(
                "cfg",
                "app ${DeviceFacts.uiMode(newConfig)} ${DeviceFacts.locale(newConfig)}",
            )
        }

        @Deprecated("Superseded by onTrimMemory; nothing to free here.")
        override fun onLowMemory() = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProbeLog.init(this)
        ProbeLog.i("act", "create recreated=${savedInstanceState != null} ${DeviceFacts.all(this)}")
        application.registerComponentCallbacks(appCallbacks)
        setContentView(R.layout.probe_activity)
        status = findViewById(R.id.probe_status)
        frames = findViewById(R.id.probe_frames)
        filled = findViewById(R.id.probe_filled)
        keys = findViewById(R.id.probe_keys)
        frames.setOnClickListener {
            ProbeSwitches.setFrameMode(this, !ProbeSwitches.frameMode(this))
            show()
        }
        filled.setOnClickListener {
            ProbeSwitches.setFilled(this, !ProbeSwitches.filled(this))
            show()
        }
        keys.setOnClickListener {
            ProbeSwitches.setHoldKeys(this, !ProbeSwitches.holdKeys(this))
            show()
        }
        findViewById<Button>(R.id.probe_glyphs).apply {
            text = "Glyph check"
            setOnClickListener {
                GlyphCheck.run(GlyphCheck.faces(findViewById(R.id.probe_faces)), "act")
                show()
            }
        }
        findViewById<Button>(R.id.probe_clock).apply {
            text = "Clock forms"
            setOnClickListener {
                ProbeLog.i("clock", "act ${DeviceFacts.clock(this@ProbeActivity)}")
                DeviceFacts.logClockForms("act")
                show()
            }
        }
        findViewById<TextView>(R.id.probe_relative).text = SAMPLE
        findViewById<TextView>(R.id.probe_condensed).text = SAMPLE
        show()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        ProbeLog.i("cfg", "act ${DeviceFacts.uiMode(newConfig)} ${DeviceFacts.locale(newConfig)}")
        show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = when (event.action) {
            KeyEvent.ACTION_DOWN -> "down"
            KeyEvent.ACTION_UP -> "up"
            else -> "action${event.action}"
        }
        ProbeLog.i(
            "key",
            "$action code=${event.keyCode} name=${KeyEvent.keyCodeToString(event.keyCode)} " +
                "scan=${event.scanCode} repeat=${event.repeatCount} " +
                "source=0x${Integer.toHexString(event.source)} " +
                "flags=0x${Integer.toHexString(event.flags)}",
        )
        val held = ProbeSwitches.holdKeys(this)
        val handled = held || super.dispatchKeyEvent(event)
        show()
        return handled
    }

    override fun onDestroy() {
        application.unregisterComponentCallbacks(appCallbacks)
        ProbeLog.i("act", "destroy finishing=$isFinishing")
        super.onDestroy()
    }

    private fun show() {
        frames.text = "Frame mode: ${onOff(ProbeSwitches.frameMode(this))}"
        filled.text = "Filled: ${onOff(ProbeSwitches.filled(this))}"
        keys.text = "Hold keys: ${onOff(ProbeSwitches.holdKeys(this))}"
        status.text = ProbeLog.recent().asReversed().joinToString("\n") { it.substringAfter(' ') }
    }

    private fun onOff(on: Boolean) = if (on) "on" else "off"

    private companion object {
        /** Shown in the two face views: digits and the value format characters. */
        const val SAMPLE = "0123456789 %/h-"
    }
}
