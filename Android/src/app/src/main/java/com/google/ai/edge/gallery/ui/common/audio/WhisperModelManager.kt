package com.google.ai.edge.gallery.ui.common.audio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Utility to download and manage Whisper models
 */
object WhisperModelManager {
    private const val TAG = "WhisperModelManager"
    
    // Pre-converted Whisper tiny models (you'd host these or use the ones from vilassn/whisper_android)
    private const val MODEL_URL = "https://github.com/vilassn/whisper_android/raw/master/models_and_scripts/generated_model/whisper-tiny.tflite"
    private const val VOCAB_URL = "https://github.com/vilassn/whisper_android/raw/master/models_and_scripts/generated_model/filters_vocab_multilingual.bin"
    
    private const val MODEL_FILENAME = "whisper-tiny.tflite"
    private const val VOCAB_FILENAME = "filters_vocab_multilingual.bin"
    
    /**
     * Check if Whisper models are available
     */
    fun areModelsAvailable(context: Context): Boolean {
        return try {
            context.assets.open(MODEL_FILENAME).use { true }
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Download Whisper models to assets (for demonstration)
     * In production, you'd bundle the models with the app or download to internal storage
     */
    suspend fun downloadModels(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        return@withContext try {
            Log.d(TAG, "Downloading Whisper models...")
            
            // Create models directory in internal storage
            val modelsDir = File(context.filesDir, "whisper_models")
            if (!modelsDir.exists()) {
                modelsDir.mkdirs()
            }
            
            // Download model file
            val modelFile = File(modelsDir, MODEL_FILENAME)
            if (!modelFile.exists()) {
                downloadFile(MODEL_URL, modelFile)
                Log.d(TAG, "Downloaded Whisper model")
            }
            
            // Download vocabulary file
            val vocabFile = File(modelsDir, VOCAB_FILENAME)
            if (!vocabFile.exists()) {
                downloadFile(VOCAB_URL, vocabFile)
                Log.d(TAG, "Downloaded Whisper vocabulary")
            }
            
            Log.d(TAG, "Whisper models ready")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download Whisper models", e)
            Result.failure(e)
        }
    }
    
    private fun downloadFile(urlString: String, outputFile: File) {
        val url = URL(urlString)
        val connection = url.openConnection() as HttpURLConnection
        
        try {
            connection.connectTimeout = 30000
            connection.readTimeout = 30000
            connection.connect()
            
            val inputStream: InputStream = connection.inputStream
            val outputStream = FileOutputStream(outputFile)
            
            val buffer = ByteArray(4096)
            var bytesRead: Int
            
            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                outputStream.write(buffer, 0, bytesRead)
            }
            
            outputStream.close()
            inputStream.close()
        } finally {
            connection.disconnect()
        }
    }
    
    /**
     * Get model file path
     */
    fun getModelPath(context: Context): String {
        return File(context.filesDir, "whisper_models/$MODEL_FILENAME").absolutePath
    }
    
    /**
     * Get vocabulary file path  
     */
    fun getVocabPath(context: Context): String {
        return File(context.filesDir, "whisper_models/$VOCAB_FILENAME").absolutePath
    }
}
