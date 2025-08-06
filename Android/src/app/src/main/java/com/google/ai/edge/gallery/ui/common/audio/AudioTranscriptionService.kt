package com.google.ai.edge.gallery.ui.common.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.*
import kotlin.coroutines.resume

/**
 * Audio transcription service using Android Speech Recognition API
 */
class AudioTranscriptionService(private val context: Context) {
    
    private var speechRecognizer: SpeechRecognizer? = null
    private var isCurrentlyListening by mutableStateOf(false)
    private var currentCallback: ((Result<String>) -> Unit)? = null
    
    /**
     * Start live speech recognition using Android's SpeechRecognizer
     * This starts listening to the microphone immediately
     */
    fun startLiveSpeechRecognition(
        language: String = "en-US",
        callback: (Result<String>) -> Unit
    ) {
        currentCallback = callback
        
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            callback(Result.failure(Exception("Speech recognition not available")))
            return
        }
        
        try {
            // Clean up any existing recognizer
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    Log.d("SpeechRecognition", "Ready for speech")
                    isCurrentlyListening = true
                }
                
                override fun onBeginningOfSpeech() {
                    Log.d("SpeechRecognition", "Beginning of speech detected")
                }
                
                override fun onRmsChanged(rmsdB: Float) {
                    // Audio level changed - could be used for visual feedback
                }
                
                override fun onBufferReceived(buffer: ByteArray?) {
                    // Raw audio buffer - not typically used
                }
                
                override fun onEndOfSpeech() {
                    Log.d("SpeechRecognition", "End of speech")
                    isCurrentlyListening = false
                }
                
                override fun onError(error: Int) {
                    isCurrentlyListening = false
                    val errorMessage = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech match found"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognition service busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
                        else -> "Unknown recognition error: $error"
                    }
                    Log.e("SpeechRecognition", "Recognition error: $errorMessage")
                    currentCallback?.invoke(Result.failure(Exception(errorMessage)))
                    currentCallback = null
                }
                
                override fun onResults(results: Bundle?) {
                    isCurrentlyListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        val transcription = matches[0]
                        Log.d("SpeechRecognition", "Recognition result: $transcription")
                        currentCallback?.invoke(Result.success(transcription))
                    } else {
                        Log.w("SpeechRecognition", "No recognition results")
                        currentCallback?.invoke(Result.failure(Exception("No speech recognized")))
                    }
                    currentCallback = null
                }
                
                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        Log.d("SpeechRecognition", "Partial result: ${matches[0]}")
                        // Could provide partial results for real-time feedback
                    }
                }
                
                override fun onEvent(eventType: Int, params: Bundle?) {
                    // Not typically used
                }
            })
            
            // Start listening
            Log.d("SpeechRecognition", "Starting speech recognition")
            speechRecognizer?.startListening(intent)
            
        } catch (e: Exception) {
            Log.e("SpeechRecognition", "Failed to start speech recognition", e)
            callback(Result.failure(e))
        }
    }
    
    fun transcribeAudio(
        audioData: ByteArray,
        language: String = "en-US", // Default to English
        callback: (Result<String>) -> Unit
    ) {
        currentCallback = callback
        
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            callback(Result.failure(Exception("Speech recognition not available")))
            return
        }
        
        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
            
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isCurrentlyListening = true
                }
                
                override fun onBeginningOfSpeech() {}
                
                override fun onRmsChanged(rmsdB: Float) {}
                
                override fun onBufferReceived(buffer: ByteArray?) {}
                
                override fun onEndOfSpeech() {
                    isCurrentlyListening = false
                }
                
                override fun onError(error: Int) {
                    isCurrentlyListening = false
                    val errorMessage = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                        SpeechRecognizer.ERROR_CLIENT -> "Client side error"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Insufficient permissions"
                        SpeechRecognizer.ERROR_NETWORK -> "Network error"
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network timeout"
                        SpeechRecognizer.ERROR_NO_MATCH -> "No speech input"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognition service busy"
                        SpeechRecognizer.ERROR_SERVER -> "Server error"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech input"
                        else -> "Unknown error"
                    }
                    currentCallback?.invoke(Result.failure(Exception("Speech recognition error: $errorMessage")))
                }
                
                override fun onResults(results: Bundle?) {
                    isCurrentlyListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    if (!matches.isNullOrEmpty()) {
                        currentCallback?.invoke(Result.success(matches[0]))
                    } else {
                        currentCallback?.invoke(Result.failure(Exception("No speech recognized")))
                    }
                }
                
                override fun onPartialResults(partialResults: Bundle?) {
                    // Can be used for real-time feedback
                }
                
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            
            speechRecognizer?.startListening(intent)
            
        } catch (e: Exception) {
            callback(Result.failure(e))
        }
    }
    
    fun stopListening() {
        speechRecognizer?.stopListening()
        isCurrentlyListening = false
    }
    
    fun destroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        currentCallback = null
    }
    
    fun isListening(): Boolean = isCurrentlyListening
}

/**
 * Enhanced transcription function using Whisper TensorFlow Lite as primary method
 */
suspend fun transcribeAudioToText(
    context: Context,
    audioData: ByteArray,
    language: String = "en-US"
): Result<String> = withContext(Dispatchers.IO) {
    try {
        Log.d("AudioTranscription", "Starting transcription with ${audioData.size} bytes of audio data")
        
        // Primary: Try Whisper TensorFlow Lite for audio data transcription
        val whisper = WhisperTensorFlowLite(context)
        val initSuccess = whisper.initialize()
        
        if (initSuccess) {
            Log.d("AudioTranscription", "Using Whisper TensorFlow Lite for transcription")
            
            val whisperLang = when (language) {
                "en-US" -> "en"
                "hi-IN" -> "hi"
                else -> "en"
            }

            val result = whisper.transcribe(audioData, whisperLang)
            whisper.cleanup()
            
            if (result.isSuccess) {
                val transcribedText = result.getOrThrow()
                Log.d("AudioTranscription", "Whisper transcription successful: $transcribedText")
                return@withContext Result.success(transcribedText)
            } else {
                Log.w("AudioTranscription", "Whisper transcription failed, trying fallback")
            }
        }
    } catch (e: Exception) {
        Log.w("AudioTranscription", "Whisper transcription failed: ${e.message}", e)
    }
    
    try {
        Log.d("AudioTranscription", "Falling back to live speech recognition")
        
        // Fallback: Use Android's SpeechRecognizer for live recognition
        return@withContext suspendCancellableCoroutine { continuation ->
            val audioService = AudioTranscriptionService(context)
            
            // Set up cancellation handling
            continuation.invokeOnCancellation {
                audioService.stopListening()
            }
            
            // Start live speech recognition as fallback
            audioService.startLiveSpeechRecognition(language) { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
        }
    } catch (e: Exception) {
        Log.e("AudioTranscription", "All transcription methods failed", e)
        return@withContext Result.failure(Exception("All transcription methods failed: ${e.message}"))
    }
}
