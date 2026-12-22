
// app/src/main/java/com/uwasu/agent/UwasuVoiceRecorder.kt

package com.uwasu.agent

import android.content.Context
import android.media.MediaRecorder
import java.io.File

class UwasuVoiceRecorder(context: Context) {

    private val appContext = context.applicationContext

    private var recorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingStartedAt = 0L

    val isRecording: Boolean
        get() = recorder != null

    @Synchronized
    fun startRecording(): Boolean {
        if (isRecording) return false

        val directory = File(
            appContext.cacheDir,
            "uwasu_voice_recordings"
        )

        if (!directory.exists() && !directory.mkdirs()) {
            return false
        }

        val file = try {
            File.createTempFile(
                "uwasu_voice_",
                ".m4a",
                directory
            )
        } catch (_: Exception) {
            return false
        }

        var newRecorder: MediaRecorder? = null

        return try {
            newRecorder = MediaRecorder()

            newRecorder.setAudioSource(
                MediaRecorder.AudioSource.MIC
            )
            newRecorder.setOutputFormat(
                MediaRecorder.OutputFormat.MPEG_4
            )
            newRecorder.setAudioEncoder(
                MediaRecorder.AudioEncoder.AAC
            )
            newRecorder.setAudioEncodingBitRate(128000)
            newRecorder.setAudioSamplingRate(44100)
            newRecorder.setOutputFile(file.absolutePath)

            newRecorder.prepare()
            newRecorder.start()

            recorder = newRecorder
            recordingFile = file
            recordingStartedAt = System.currentTimeMillis()

            true
        } catch (_: Exception) {
            try {
                newRecorder?.release()
            } catch (_: Exception) {
            }

            file.delete()
            false
        }
    }

    @Synchronized
    fun stopRecording(): File? {
        val activeRecorder = recorder ?: return null
        val file = recordingFile

        val durationSeconds = (
            System.currentTimeMillis() - recordingStartedAt
        ) / 1000

        return try {
            activeRecorder.stop()

            if (
                file != null &&
                file.exists() &&
                file.length() > 0 &&
                durationSeconds >= 2
            ) {
                file
            } else {
                file?.delete()
                null
            }
        } catch (_: Exception) {
            file?.delete()
            null
        } finally {
            activeRecorder.release()
            recorder = null
            recordingFile = null
            recordingStartedAt = 0L
        }
    }

    @Synchronized
    fun cancelRecording() {
        val activeRecorder = recorder

        try {
            activeRecorder?.stop()
        } catch (_: Exception) {
        } finally {
            activeRecorder?.release()
            recordingFile?.delete()

            recorder = null
            recordingFile = null
            recordingStartedAt = 0L
        }
    }

    /**
     * Stops recording and saves the sample to the local voice profile.
     */
    @Synchronized
    fun saveToVoiceProfile(
        profile: UwasuVoiceProfile
    ): VoiceSample? {
        val startedAt = recordingStartedAt
        val file = stopRecording() ?: return null

        val duration = (
            (System.currentTimeMillis() - startedAt) / 1000
        ).toInt()

        return try {
            profile.addSample(
                sourceFile = file,
                durationSeconds = duration.coerceAtLeast(2)
            )
        } finally {
            file.delete()
        }
    }
}
