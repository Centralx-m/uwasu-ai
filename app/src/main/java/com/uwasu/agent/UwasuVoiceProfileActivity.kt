
// app/src/main/java/com/uwasu/agent/UwasuVoiceProfileActivity.kt

package com.uwasu.agent

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class UwasuVoiceProfileActivity : Activity() {

    private lateinit var profile: UwasuVoiceProfile
    private lateinit var recorder: UwasuVoiceRecorder

    private lateinit var statusText: TextView
    private lateinit var samplesContainer: LinearLayout
    private lateinit var recordButton: Button

    private var recording = false

    companion object {
        private const val MIC_PERMISSION_REQUEST = 701
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        profile = UwasuVoiceProfile(this)
        recorder = UwasuVoiceRecorder(this)

        buildScreen()
        refreshSamples()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(0xFF071225.toInt())
        }

        val heading = TextView(this).apply {
            text = "UWASU VOICE PROFILE"
            textSize = 23f
            setTextColor(0xFF42DDF5.toInt())
            gravity = Gravity.CENTER
        }

        val description = TextView(this).apply {
            text = "Create a voice profile using recordings of your own voice or a voice you have permission to use."
            textSize = 14f
            setTextColor(0xFFE0EAF5.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 18, 8, 18)
        }

        statusText = TextView(this).apply {
            text = "Ready to record"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(8, 20, 8, 20)
        }

        recordButton = Button(this).apply {
            text = "START RECORDING"
            setOnClickListener {
                if (recording) {
                    saveRecording()
                } else {
                    requestMicrophoneAndRecord()
                }
            }
        }

        val samplesHeading = TextView(this).apply {
            text = "SAVED VOICE SAMPLES"
            textSize = 17f
            setTextColor(0xFF42DDF5.toInt())
            setPadding(0, 28, 0, 12)
        }

        samplesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val closeButton = Button(this).apply {
            text = "CLOSE"
            setOnClickListener { finish() }
        }

        root.addView(heading)
        root.addView(description)
        root.addView(statusText)
        root.addView(recordButton)
        root.addView(samplesHeading)
        root.addView(samplesContainer)
        root.addView(closeButton)

        setContentView(root)
    }

    private fun requestMicrophoneAndRecord() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                MIC_PERMISSION_REQUEST
            )
            return
        }

        startRecording()
    }

    private fun startRecording() {
        if (recorder.startRecording()) {
            recording = true
            statusText.text = "Recording your voice..."
            recordButton.text = "STOP AND SAVE"
        } else {
            Toast.makeText(
                this,
                "Unable to start recording. Check microphone access.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun saveRecording() {
        val sample = recorder.saveToVoiceProfile(profile)

        recording = false
        recordButton.text = "START RECORDING"

        if (sample != null) {
            statusText.text = "Voice sample saved successfully."
            Toast.makeText(
                this,
                "Voice sample saved",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            statusText.text = "Recording was too short or could not be saved."
        }

        refreshSamples()
    }

    private fun refreshSamples() {
        samplesContainer.removeAllViews()

        val samples = profile.getSamples()

        if (samples.isEmpty()) {
            val empty = TextView(this).apply {
                text = "No voice samples saved yet."
                setTextColor(0xFFB8C7D9.toInt())
            }
            samplesContainer.addView(empty)
            return
        }

        samples.forEachIndexed { index, sample ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(4, 8, 4, 8)
            }

            val label = TextView(this).apply {
                text = "Sample ${index + 1} • ${sample.durationSeconds}s"
                textSize = 14f
                setTextColor(0xFFFFFFFF.toInt())
            }

            val deleteButton = Button(this).apply {
                text = "DELETE"
                setOnClickListener {
                    profile.deleteSample(sample.id)
                    refreshSamples()
                }
            }

            item.addView(
                label,
                LinearLayout.LayoutParams(0, -2, 1f)
            )
            item.addView(deleteButton)
            samplesContainer.addView(item)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == MIC_PERMISSION_REQUEST) {
            if (
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                startRecording()
            } else {
                statusText.text = "Microphone permission was not granted."
            }
        }
    }

    override fun onDestroy() {
        if (recording) {
            recorder.cancelRecording()
        }
        super.onDestroy()
    }
}
