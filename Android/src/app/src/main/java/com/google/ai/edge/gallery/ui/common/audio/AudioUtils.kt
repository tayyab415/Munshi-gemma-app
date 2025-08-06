package com.google.ai.edge.gallery.ui.common.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/**
 * Utility class for audio processing and format conversion
 * Supports conversion between various audio formats for Whisper processing
 */
object AudioUtils {
    
    private const val TAG = "AudioUtils"
    
    // Audio format constants for Whisper
    const val WHISPER_SAMPLE_RATE = 16000
    const val WHISPER_CHANNELS = AudioFormat.CHANNEL_IN_MONO
    const val WHISPER_ENCODING = AudioFormat.ENCODING_PCM_16BIT
    
    /**
     * Convert WAV file to PCM byte array suitable for Whisper processing
     */
    fun convertWavToPcm(wavFile: File): ByteArray? {
        return try {
            val inputStream = FileInputStream(wavFile)
            val wavData = inputStream.readBytes()
            inputStream.close()
            
            // Skip WAV header (typically 44 bytes)
            val headerSize = findWavDataOffset(wavData)
            if (headerSize < 0) {
                Log.e(TAG, "Invalid WAV file format")
                return null
            }
            
            // Extract PCM data
            val pcmData = ByteArray(wavData.size - headerSize)
            System.arraycopy(wavData, headerSize, pcmData, 0, pcmData.size)
            
            Log.d(TAG, "Converted WAV to PCM: ${pcmData.size} bytes")
            pcmData
            
        } catch (e: IOException) {
            Log.e(TAG, "Failed to convert WAV to PCM", e)
            null
        }
    }
    
    /**
     * Find the data section offset in a WAV file
     */
    private fun findWavDataOffset(wavData: ByteArray): Int {
        // Look for "data" chunk marker
        for (i in 0..wavData.size - 4) {
            if (wavData[i] == 'd'.code.toByte() &&
                wavData[i + 1] == 'a'.code.toByte() &&
                wavData[i + 2] == 't'.code.toByte() &&
                wavData[i + 3] == 'a'.code.toByte()) {
                return i + 8 // Skip "data" + 4-byte size field
            }
        }
        return 44 // Default WAV header size
    }
    
    /**
     * Resample audio to target sample rate using linear interpolation
     */
    fun resampleAudio(inputSamples: FloatArray, inputSampleRate: Int, targetSampleRate: Int): FloatArray {
        if (inputSampleRate == targetSampleRate) {
            return inputSamples
        }
        
        val ratio = inputSampleRate.toDouble() / targetSampleRate.toDouble()
        val outputLength = (inputSamples.size / ratio).toInt()
        val outputSamples = FloatArray(outputLength)
        
        for (i in outputSamples.indices) {
            val srcIndex = i * ratio
            val index1 = srcIndex.toInt()
            val index2 = minOf(index1 + 1, inputSamples.size - 1)
            val fraction = srcIndex - index1
            
            // Linear interpolation
            outputSamples[i] = inputSamples[index1] * (1 - fraction).toFloat() + 
                              inputSamples[index2] * fraction.toFloat()
        }
        
        Log.d(TAG, "Resampled audio from ${inputSampleRate}Hz to ${targetSampleRate}Hz: ${inputSamples.size} -> ${outputSamples.size} samples")
        return outputSamples
    }
    
    /**
     * Convert stereo audio to mono by averaging channels
     */
    fun convertStereoToMono(stereoSamples: FloatArray): FloatArray {
        val monoSamples = FloatArray(stereoSamples.size / 2)
        
        for (i in monoSamples.indices) {
            val leftChannel = stereoSamples[i * 2]
            val rightChannel = stereoSamples[i * 2 + 1]
            monoSamples[i] = (leftChannel + rightChannel) / 2.0f
        }
        
        Log.d(TAG, "Converted stereo to mono: ${stereoSamples.size} -> ${monoSamples.size} samples")
        return monoSamples
    }
    
    /**
     * Normalize audio samples to [-1.0, 1.0] range
     */
    fun normalizeAudio(samples: FloatArray): FloatArray {
        val maxAbs = samples.maxOfOrNull { abs(it) } ?: 1.0f
        
        if (maxAbs > 0.0f && maxAbs != 1.0f) {
            val normalizedSamples = FloatArray(samples.size)
            val scaleFactor = 1.0f / maxAbs
            
            for (i in samples.indices) {
                normalizedSamples[i] = samples[i] * scaleFactor
            }
            
            Log.d(TAG, "Normalized audio with scale factor: $scaleFactor")
            return normalizedSamples
        }
        
        return samples
    }
    
    /**
     * Apply high-pass filter to remove low-frequency noise
     */
    fun applyHighPassFilter(samples: FloatArray, cutoffFreq: Float, sampleRate: Int): FloatArray {
        val filteredSamples = FloatArray(samples.size)
        val rc = 1.0f / (2.0f * PI.toFloat() * cutoffFreq)
        val dt = 1.0f / sampleRate
        val alpha = rc / (rc + dt)
        
        filteredSamples[0] = samples[0]
        
        for (i in 1 until samples.size) {
            filteredSamples[i] = alpha * (filteredSamples[i - 1] + samples[i] - samples[i - 1])
        }
        
        Log.d(TAG, "Applied high-pass filter with cutoff: ${cutoffFreq}Hz")
        return filteredSamples
    }
    
    /**
     * Remove silence from audio using energy-based detection
     */
    fun removeSilence(samples: FloatArray, windowSize: Int = 1024, threshold: Float = 0.01f): FloatArray {
        val outputStream = ByteArrayOutputStream()
        val buffer = ByteBuffer.allocate(samples.size * 4).order(ByteOrder.nativeOrder())
        
        var i = 0
        while (i < samples.size) {
            val endIndex = minOf(i + windowSize, samples.size)
            
            // Calculate RMS energy for this window
            var energy = 0.0f
            for (j in i until endIndex) {
                energy += samples[j] * samples[j]
            }
            energy = sqrt(energy / (endIndex - i))
            
            // Keep window if energy is above threshold
            if (energy > threshold) {
                for (j in i until endIndex) {
                    buffer.putFloat(samples[j])
                }
            }
            
            i += windowSize
        }
        
        // Convert buffer back to float array
        buffer.flip()
        val result = FloatArray(buffer.remaining() / 4)
        for (j in result.indices) {
            result[j] = buffer.float
        }
        
        Log.d(TAG, "Removed silence: ${samples.size} -> ${result.size} samples")
        return result
    }
    
    /**
     * Get optimal buffer size for audio recording
     */
    fun getOptimalBufferSize(sampleRate: Int, channelConfig: Int, audioFormat: Int): Int {
        val minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
        
        // Use a buffer that's 2-4 times the minimum size for better performance
        val optimalSize = minBufferSize * 3
        
        Log.d(TAG, "Optimal buffer size: $optimalSize bytes (min: $minBufferSize)")
        return optimalSize
    }
    
    /**
     * Convert audio samples to dB scale for visualization
     */
    fun convertToDecibels(samples: FloatArray, referenceLevel: Float = 1.0f): FloatArray {
        return FloatArray(samples.size) { i ->
            val amplitude = abs(samples[i])
            if (amplitude > 0.0f) {
                20.0f * log10(amplitude / referenceLevel)
            } else {
                -80.0f // Minimum dB level
            }
        }
    }
    
    /**
     * Calculate audio quality metrics
     */
    data class AudioQuality(
        val snr: Float,        // Signal-to-noise ratio in dB
        val rms: Float,        // Root mean square amplitude
        val peakAmplitude: Float,
        val duration: Float    // Duration in seconds
    )
    
    fun analyzeAudioQuality(samples: FloatArray, sampleRate: Int): AudioQuality {
        // Calculate RMS
        val rms = sqrt(samples.map { it * it }.average().toFloat())
        
        // Find peak amplitude
        val peakAmplitude = samples.maxOfOrNull { abs(it) } ?: 0.0f
        
        // Calculate duration
        val duration = samples.size.toFloat() / sampleRate
        
        // Simple SNR estimation (using signal energy vs. noise floor)
        val sortedAmplitudes = samples.map { abs(it) }.sorted()
        val noiseFloor = sortedAmplitudes.take(samples.size / 10).average().toFloat() // Bottom 10%
        val signalLevel = sortedAmplitudes.takeLast(samples.size / 10).average().toFloat() // Top 10%
        
        val snr = if (noiseFloor > 0.0f) {
            20.0f * log10(signalLevel / noiseFloor)
        } else {
            Float.POSITIVE_INFINITY
        }
        
        return AudioQuality(snr, rms, peakAmplitude, duration)
    }
    
    /**
     * Create a simple tone for testing (sine wave)
     */
    fun generateTestTone(frequency: Float, duration: Float, sampleRate: Int, amplitude: Float = 0.5f): FloatArray {
        val numSamples = (duration * sampleRate).toInt()
        val samples = FloatArray(numSamples)
        
        for (i in samples.indices) {
            val time = i.toFloat() / sampleRate
            samples[i] = amplitude * sin(2.0f * PI.toFloat() * frequency * time)
        }
        
        Log.d(TAG, "Generated test tone: ${frequency}Hz for ${duration}s")
        return samples
    }
}
