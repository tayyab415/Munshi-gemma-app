package com.google.ai.edge.gallery.ui.llmchat

import android.content.Context
import android.graphics.Bitmap
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.ui.common.audio.transcribeAudioToText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Enhanced LLM helper that supports audio by transcribing it to text first
 * This is a placeholder for future audio capabilities
 * 
 * Currently disabled due to MediaPipe API changes
 */
class AudioCapableLlmHelper(
    private val context: Context
) {
    
    /**
     * Run inference with support for audio, text, and images
     * Currently disabled - use regular LlmChatModelHelper instead
     */
    fun runInferenceWithAudio(
        input: String,
        images: List<Bitmap> = emptyList(),
        audioClips: List<ByteArray> = emptyList(),
        language: String = "en-US",
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        // TODO: Implement when MediaPipe audio support is available
        onError("Audio inference not yet implemented")
    }
}

/**
 * Factory to create audio-capable LLM helper
 */
object AudioCapableLlmFactory {
    fun createHelper(context: Context, model: Model): AudioCapableLlmHelper {
        return AudioCapableLlmHelper(context)
    }
}
