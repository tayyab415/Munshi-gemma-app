/*
 * Copyright 2025 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.ai.edge.gallery.ui.voiceorder

import android.content.Context
import android.util.Log
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.data.OrderRecognitionResult
import com.google.ai.edge.gallery.ui.llmchat.LlmChatModelHelper
import com.google.ai.edge.gallery.ui.llmchat.LlmModelInstance
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val TAG = "AGVoiceOrderHelper"

/**
 * Helper class for processing voice orders using Gemma 3N model.
 */
object VoiceOrderHelper {

    private const val VOICE_ORDER_PROMPT = """
You are a voice order processing assistant for a retail business in India. Your task is to listen to voice commands in Hindi or Marathi and extract structured order information.

Parse the following voice input and extract:
1. Product name (in English)
2. Quantity (as a number)
3. Price (in rupees, if mentioned)

Examples:
- "दो बर्गर पचास रुपये" → Product: "burger", Quantity: 2, Price: 50
- "एक चाय" → Product: "chai", Quantity: 1, Price: null
- "तीन वडा पाव तीस रुपये" → Product: "vada pav", Quantity: 3, Price: 30
- "पाच समोसा" → Product: "samosa", Quantity: 5, Price: null

Respond ONLY in this exact JSON format:
{
  "success": true,
  "product": "product_name_in_english",
  "quantity": number,
  "price": number_or_null
}

If you cannot understand the input or extract the required information, respond with:
{
  "success": false,
  "error": "Could not understand the voice command"
}

Voice input to process: """

    /**
     * Process voice input using the Gemma 3N model to extract order information.
     * 
     * @param context Android context
     * @param model The Gemma 3N model instance
     * @param audioData Raw audio data from voice recording
     * @return OrderRecognitionResult containing extracted order information
     */
    suspend fun processVoiceOrder(
        context: Context,
        model: Model,
        audioData: ByteArray
    ): OrderRecognitionResult {
        return try {
            // First, we need to transcribe the audio to text
            // For now, we'll simulate this with a prompt that includes common Hindi/Marathi phrases
            // In a real implementation, you would use speech-to-text first
            
            val transcribedText = simulateTranscription(audioData)
            Log.d(TAG, "Simulated transcription: $transcribedText")
            
            // Process the transcribed text with Gemma 3N
            val fullPrompt = VOICE_ORDER_PROMPT + transcribedText
            
            val result = suspendCancellableCoroutine<String> { continuation ->
                LlmChatModelHelper.runInference(
                    model = model,
                    input = fullPrompt,
                    resultListener = { partialResult, done ->
                        if (done) {
                            continuation.resume(partialResult)
                        }
                    },
                    cleanUpListener = {
                        // Cleanup handled by the model helper
                    }
                )
            }
            
            Log.d(TAG, "Model response: $result")
            parseModelResponse(result)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error processing voice order", e)
            OrderRecognitionResult(
                success = false,
                error = "Failed to process voice command: ${e.message}"
            )
        }
    }

    /**
     * Simulate transcription for demo purposes.
     * In a real implementation, this would use speech-to-text service.
     */
    private fun simulateTranscription(audioData: ByteArray): String {
        // This is a simulation - in reality you would use speech-to-text
        // For demo purposes, we'll randomly select from common orders
        val sampleOrders = listOf(
            "दो बर्गर पचास रुपये",
            "एक चाय",
            "तीन वडा पाव तीस रुपये",
            "पाच समोसा",
            "एक दोसा बीस रुपये",
            "दो कॉफी",
            "चार रोटी चालीस रुपये",
            "एक बिर्यानी सो रुपये"
        )
        
        // Use audio data length to seed randomness
        val index = (audioData.size % sampleOrders.size)
        return sampleOrders[index]
    }

    /**
     * Parse the model response to extract order information.
     */
    private fun parseModelResponse(response: String): OrderRecognitionResult {
        return try {
            // Remove any markdown formatting
            val cleanResponse = response.trim()
                .removePrefix("```json")
                .removeSuffix("```")
                .trim()
            
            Log.d(TAG, "Parsing response: $cleanResponse")
            
            // Simple JSON parsing (you might want to use a proper JSON library)
            if (cleanResponse.contains("\"success\": true")) {
                val productMatch = Regex("\"product\":\\s*\"([^\"]+)\"").find(cleanResponse)
                val quantityMatch = Regex("\"quantity\":\\s*(\\d+)").find(cleanResponse)
                val priceMatch = Regex("\"price\":\\s*(\\d+(?:\\.\\d+)?|null)").find(cleanResponse)
                
                val productName = productMatch?.groupValues?.get(1)
                val quantity = quantityMatch?.groupValues?.get(1)?.toIntOrNull()
                val priceStr = priceMatch?.groupValues?.get(1)
                val price = if (priceStr == "null") null else priceStr?.toDoubleOrNull()
                
                if (productName != null && quantity != null) {
                    return OrderRecognitionResult(
                        success = true,
                        productName = productName,
                        quantity = quantity,
                        price = price
                    )
                }
            }
            
            // If parsing failed or success was false
            val errorMatch = Regex("\"error\":\\s*\"([^\"]+)\"").find(cleanResponse)
            val errorMessage = errorMatch?.groupValues?.get(1) ?: "Could not parse order"
            
            OrderRecognitionResult(
                success = false,
                error = errorMessage
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing model response", e)
            OrderRecognitionResult(
                success = false,
                error = "Failed to parse response: ${e.message}"
            )
        }
    }
}
