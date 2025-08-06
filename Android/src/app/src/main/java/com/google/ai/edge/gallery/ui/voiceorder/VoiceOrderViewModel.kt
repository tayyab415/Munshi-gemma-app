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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.util.Log
import com.google.ai.edge.gallery.data.SupabaseRepository
import com.google.ai.edge.gallery.data.Order
import com.google.ai.edge.gallery.data.OrderRecognitionResult
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.ui.common.audio.transcribeAudioToText
import com.google.ai.edge.gallery.ui.llmchat.LlmChatModelHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

private const val TAG = "AGVoiceOrderViewModel"

data class VoiceOrderUiState(
    val isListening: Boolean = false,
    val isProcessing: Boolean = false,
    val lastOrderResult: OrderRecognitionResult? = null,
    val showSuccessMessage: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class VoiceOrderViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val supabaseRepository: SupabaseRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(VoiceOrderUiState())
    val uiState: StateFlow<VoiceOrderUiState> = _uiState.asStateFlow()

    fun processVoiceOrder(audioData: ByteArray, model: Model) {
        viewModelScope.launch {
            try {
                _uiState.value = _uiState.value.copy(
                    isListening = false,
                    isProcessing = true,
                    error = null
                )

                // Process voice order inline (temporary simplified implementation)
                val result = processVoiceOrderInline(audioData, model)
                
                if (result.success && result.productName != null && result.quantity != null) {
                    // Save order to backend
                    val order = Order(
                        productName = result.productName,
                        quantity = result.quantity,
                        price = result.price
                    )
                    
                    val saveResult = supabaseRepository.insertOrder(order)
                    
                    if (saveResult.isSuccess) {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            lastOrderResult = result,
                            showSuccessMessage = true
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(
                            isProcessing = false,
                            error = "Failed to save order: ${saveResult.exceptionOrNull()?.message}"
                        )
                    }
                } else {
                    _uiState.value = _uiState.value.copy(
                        isProcessing = false,
                        error = result.error ?: "Failed to process voice input"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isProcessing = false,
                    error = "Error processing voice order: ${e.message}"
                )
            }
        }
    }

    private suspend fun processVoiceOrderInline(audioData: ByteArray, model: Model): OrderRecognitionResult = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Processing voice order with ${audioData.size} audio bytes using model ${model.name}")
            
            // Step 1: Use Whisper TensorFlow Lite for actual audio transcription
            val transcriptionResult = transcribeAudioToText(context, audioData, "en-US")
            
            val transcription = if (transcriptionResult.isSuccess) {
                transcriptionResult.getOrNull() ?: ""
            } else {
                Log.w(TAG, "Whisper transcription failed, using fallback simulation", transcriptionResult.exceptionOrNull())
                // Fallback to simulation if Whisper fails
                simulateAudioTranscription(audioData)
            }
            
            Log.d(TAG, "Transcribed text: $transcription")
            
            // Step 2: Use actual AI model to interpret and structure the order
            if (model.instance != null) {
                Log.d(TAG, "Using AI model ${model.name} for order interpretation")
                return@withContext processOrderWithAI(model, transcription)
            } else {
                Log.w(TAG, "Model not initialized, using direct parsing")
                return@withContext parseOrderFromTranscription(transcription)
            }
            
        } catch (e: Exception) {
            Log.e(TAG, "Error processing voice order", e)
            return@withContext OrderRecognitionResult(
                success = false,
                error = "Voice processing failed: ${e.message}"
            )
        }
    }

    fun startListening() {
        _uiState.value = _uiState.value.copy(
            isListening = true,
            isProcessing = false,
            error = null
        )
    }

    fun stopListening() {
        _uiState.value = _uiState.value.copy(isListening = false)
    }

    fun clearSuccessMessage() {
        _uiState.value = _uiState.value.copy(
            showSuccessMessage = false,
            lastOrderResult = null
        )
    }
    
    /**
     * Simulates audio transcription. This will be replaced when actual audio models are available.
     */
    private fun simulateAudioTranscription(audioData: ByteArray): String {
        // Create variety in transcription using randomization and time-based variation
        val currentTime = System.currentTimeMillis()
        val audioHash = audioData.contentHashCode()
        
        val englishOrders = listOf(
            "one tea",
            "two samosa", 
            "three burger",
            "one samosa",
            "two tea",
            "one burger",
            "four tea",
            "two burger",
            "three samosa",
            "five tea",
            "one tea please",
            "I want two samosa",
            "give me three burger",
            "I need one tea",
            "two burger please"
        )
        
        // Use combination of audio data characteristics and time for variation
        val index = ((audioHash + currentTime / 10000) % englishOrders.size).toInt().let { 
            if (it < 0) it + englishOrders.size else it 
        }
        
        return englishOrders[index]
    }
    
    /**
     * Uses the actual AI model to interpret and structure the order from transcribed text.
     * First determines if input is a question or order, then responds appropriately.
     */
    private suspend fun processOrderWithAI(model: Model, transcription: String): OrderRecognitionResult {
        return withContext(Dispatchers.IO) {
            try {
                // Wait for model to be fully initialized
                while (model.instance == null) {
                    delay(100)
                }
                
                // Step 1: Analyze if this is a question or an order
                val intentAnalysisPrompt = """
                    You are a restaurant assistant. Analyze if the customer input is asking a QUESTION or placing an ORDER.
                    
                    Input: "$transcription"
                    
                    Questions typically ask for:
                    - Prices: "What's the price of samosa?", "How much is tea?", "Cost of burger?"
                    - Menu items: "What do you have?", "What's available?", "Show me the menu"
                    - Information: "Do you have tea?", "Is burger available?"
                    
                    Orders typically state:
                    - Quantities and items: "I want 2 samosas", "Give me 1 tea", "3 burgers please"
                    - Direct requests: "One tea", "Two samosa", "I need burger"
                    
                    Respond with ONLY one word:
                    "QUESTION" if asking for information
                    "ORDER" if placing an order
                """.trimIndent()
                
                // Get intent analysis
                val intentResult = runAIInference(model, intentAnalysisPrompt)
                val isQuestion = intentResult.trim().uppercase().contains("QUESTION")
                
                Log.d(TAG, "Intent analysis result: '$intentResult', isQuestion: $isQuestion")
                
                if (isQuestion) {
                    // Handle as question - provide quick, targeted response
                    return@withContext handleQuestionWithAI(model, transcription)
                } else {
                    // Handle as order - use existing order processing logic
                    return@withContext handleOrderWithAI(model, transcription)
                }
                
            } catch (e: Exception) {
                Log.e(TAG, "Error in AI processing", e)
                // Fallback to direct parsing
                return@withContext parseOrderFromTranscription(transcription)
            }
        }
    }
    
    /**
     * Handles customer questions with fast, targeted responses.
     */
    private suspend fun handleQuestionWithAI(model: Model, transcription: String): OrderRecognitionResult {
        val questionPrompt = """
            You are a helpful restaurant assistant. Answer the customer's question briefly and clearly.
            
            Available menu items and prices:
            - Tea/Chai = ₹12.50
            - Samosa = ₹20
            - Burger = ₹50
            - Pakora = ₹10 each
            - Roti = ₹12 each
            - Dosa = ₹45
            - Idli = ₹15 each
            - Vada = ₹16 each
            - Chole Bhature = ₹70
            - Paratha = ₹25 each
            - Biryani = ₹120
            - Gulab Jamun = ₹13 each
            - Coffee = ₹10
            - Rajma Chawal = ₹90
            - Vada Pav = ₹20
            - Poha = ₹15
            - Misal Pav = ₹33 each
            - Upma = ₹25
            - Bhel Puri = ₹20 each
            - Dabeli = ₹20
            - Dhokla = ₹20 each
            - Sev Puri = ₹15 each
            
            Customer question: "$transcription"
            
            Provide a direct, helpful answer in 1-2 sentences. If asking about prices, mention the exact price. If asking about menu, list 3-5 popular items.
        """.trimIndent()
        
        val questionResponse = runAIInference(model, questionPrompt)
        
        // Return as failed order with the answer as error message (which will be displayed to user)
        return OrderRecognitionResult(
            success = false,
            error = questionResponse.trim()
        )
    }
    
    /**
     * Handles order processing with the original order extraction logic.
     */
    private suspend fun handleOrderWithAI(model: Model, transcription: String): OrderRecognitionResult {
        val orderPrompt = """
                    You are a restaurant order processing assistant for an Indian restaurant. I will give you a transcribed voice order in Hindi/Marathi and you need to extract the order details.
                    
                    Input text: "$transcription"
                    
                    Please extract and translate the order details:
                    1. Product name (translate to English)
                    2. Quantity (as a number)
                    3. Price (if mentioned, otherwise use these standard prices):
                       - Tea/Chai/चाय = ₹12.5
                       - Samosa/समोसा = ₹20
                       - Burger/बर्गर = ₹50
                       - Pakora/पकोड़े = ₹10 each
                       - Roti/रोटी = ₹12 each
                       - Dosa/दोसा = ₹45
                       - Idli/इडली = ₹15 each
                       - Vada/वड़ा = ₹16 each
                       - Chole Bhature/छोले भटूरे = ₹70
                       - Paratha/पराठा = ₹25 each
                       - Biryani/बिरयानी = ₹120
                       - Gulab Jamun/गुलाब जामुन = ₹13 each
                       - Coffee/कॉफी = ₹10
                       - Rajma Chawal/राजमा चावल = ₹90
                       - Vada Pav/वडा पाव = ₹20
                       - Poha/पोहा = ₹15
                       - Misal Pav/मिसल पाव = ₹33 each
                       - Upma/उपमा = ₹25
                       - Bhel Puri/भेल पुरी = ₹20 each
                       - Dabeli/दाबेली = ₹20
                       - Dhokla/ढोकला = ₹20 each
                       - Sev Puri/सेव पुरी = ₹15 each
                    
                    Respond in this exact JSON format:
                    {"product": "english_product_name", "quantity": number, "price": total_price, "success": true}
                    
                    If you can't understand the order, respond with:
                    {"success": false, "error": "Could not understand the order"}
                """.trimIndent()
        
        val orderResponse = runAIInference(model, orderPrompt)
        return parseAIResponse(orderResponse, transcription)
    }
    
    /**
     * Helper method to run AI inference and get response.
     */
    private suspend fun runAIInference(model: Model, prompt: String): String {
        var aiResponse = ""
        var processingComplete = false
        var processingError: String? = null
        
        Log.d(TAG, "Sending to AI model: ${prompt.take(100)}...")
        
        // Use the AI model to process the prompt
        LlmChatModelHelper.runInference(
            model = model,
            input = prompt,
            resultListener = { partialResult, done ->
                aiResponse += partialResult
                if (done) {
                    processingComplete = true
                    Log.d(TAG, "AI model response: $aiResponse")
                }
            },
            cleanUpListener = {
                if (!processingComplete && processingError == null) {
                    processingError = "AI processing interrupted"
                }
            }
        )
        
        // Wait for AI processing to complete with timeout
        var waitTime = 0
        while (!processingComplete && processingError == null && waitTime < 5000) { // Reduced timeout for questions
            delay(100)
            waitTime += 100
        }
        
        if (waitTime >= 5000) {
            processingError = "AI processing timeout"
        }
        
        if (processingError != null) {
            throw Exception(processingError)
        }
        
        return aiResponse
    }
    
    /**
     * Parses the AI model's JSON response to extract order details.
     */
    private fun parseAIResponse(aiResponse: String, originalTranscription: String): OrderRecognitionResult {
        try {
            // Try to extract JSON from the AI response
            val jsonStart = aiResponse.indexOf("{")
            val jsonEnd = aiResponse.lastIndexOf("}") + 1
            
            if (jsonStart >= 0 && jsonEnd > jsonStart) {
                val jsonString = aiResponse.substring(jsonStart, jsonEnd)
                Log.d(TAG, "Extracted JSON: $jsonString")
                
                // Parse JSON manually (avoiding Gson dependency)
                if (jsonString.contains("\"success\"") && jsonString.contains("true")) {
                    val product = extractJsonValue(jsonString, "product")
                    val quantityStr = extractJsonValue(jsonString, "quantity")
                    val priceStr = extractJsonValue(jsonString, "price")
                    
                    if (product != null && quantityStr != null && priceStr != null) {
                        val quantity = quantityStr.toIntOrNull() ?: 1
                        val price = priceStr.toDoubleOrNull() ?: 0.0
                        
                        return OrderRecognitionResult(
                            success = true,
                            productName = product,
                            quantity = quantity,
                            price = price
                        )
                    }
                }
                
                // Check for error response
                if (jsonString.contains("\"success\"") && jsonString.contains("false")) {
                    val error = extractJsonValue(jsonString, "error") ?: "AI could not process the order"
                    return OrderRecognitionResult(
                        success = false,
                        error = error
                    )
                }
            }
            
            Log.w(TAG, "Could not parse AI response, falling back to direct parsing")
            return parseOrderFromTranscription(originalTranscription)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing AI response", e)
            return parseOrderFromTranscription(originalTranscription)
        }
    }
    
    /**
     * Simple JSON value extractor to avoid Gson dependency.
     */
    private fun extractJsonValue(json: String, key: String): String? {
        try {
            val pattern = "\"$key\"\\s*:\\s*\"?([^,}\"]+)\"?".toRegex()
            val match = pattern.find(json)
            return match?.groupValues?.get(1)?.trim()
        } catch (e: Exception) {
            return null
        }
    }
    
    private fun parseOrderFromTranscription(transcription: String): OrderRecognitionResult {
        Log.d(TAG, "Parsing transcription: '$transcription'")
        
        val cleanTranscription = transcription.lowercase().trim()
        
        // Enhanced parsing optimized for quantity-product patterns like "2 samosa", "4 burger"
        // Try quantity-product pattern first (most concise format from enhanced Whisper)
        val quantityProductPattern = """(\d+)\s*(\w+)""".toRegex()
        val match = quantityProductPattern.find(cleanTranscription)
        
        if (match != null) {
            val quantity = match.groupValues[1].toIntOrNull() ?: 1
            val product = match.groupValues[2]
            
            Log.d(TAG, "Found quantity-product pattern: $quantity $product")
            
            return when {
                product.contains("tea") -> OrderRecognitionResult(
                    success = true,
                    productName = "Tea",
                    quantity = quantity,
                    price = quantity * 25.0
                )
                product.contains("samosa") -> OrderRecognitionResult(
                    success = true,
                    productName = "Samosa",
                    quantity = quantity,
                    price = quantity * 30.0
                )
                product.contains("burger") -> OrderRecognitionResult(
                    success = true,
                    productName = "Burger",
                    quantity = quantity,
                    price = quantity * 50.0
                )
                else -> OrderRecognitionResult(
                    success = false,
                    error = "Unknown product: $product"
                )
            }
        }
        
        // Fallback to word-based parsing for verbose transcriptions
        when {
            cleanTranscription.contains("tea") -> {
                val quantity = extractQuantityFromEnglishText(cleanTranscription)
                return OrderRecognitionResult(
                    success = true,
                    productName = "Tea",
                    quantity = quantity,
                    price = quantity * 25.0
                )
            }
            
            cleanTranscription.contains("samosa") -> {
                val quantity = extractQuantityFromEnglishText(cleanTranscription)
                return OrderRecognitionResult(
                    success = true,
                    productName = "Samosa",
                    quantity = quantity,
                    price = quantity * 30.0
                )
            }
            
            cleanTranscription.contains("burger") -> {
                val quantity = extractQuantityFromEnglishText(cleanTranscription)
                return OrderRecognitionResult(
                    success = true,
                    productName = "Burger",
                    quantity = quantity,
                    price = quantity * 50.0
                )
            }
            
            else -> {
                Log.w(TAG, "Could not parse order from: '$transcription'")
                return OrderRecognitionResult(
                    success = false,
                    error = "Could not understand the order. Please mention tea, samosa, or burger."
                )
            }
        }
    }
    
    /**
     * Enhanced quantity extraction optimized for both concise and verbose patterns
     */
    private fun extractQuantityFromEnglishText(text: String): Int {
        // First try to find standalone numbers (most common in concise patterns)
        val digitRegex = "\\b(\\d+)\\b".toRegex()
        val digitMatch = digitRegex.find(text)
        if (digitMatch != null) {
            val number = digitMatch.value.toIntOrNull()
            if (number != null && number > 0) {
                return number
            }
        }
        
        // Fallback to word-based matching for verbose patterns
        return when {
            text.contains("one") || text.contains("1") -> 1
            text.contains("two") || text.contains("2") -> 2
            text.contains("three") || text.contains("3") -> 3
            text.contains("four") || text.contains("4") -> 4
            text.contains("five") || text.contains("5") -> 5
            text.contains("six") || text.contains("6") -> 6
            text.contains("seven") || text.contains("7") -> 7
            text.contains("eight") || text.contains("8") -> 8
            text.contains("nine") || text.contains("9") -> 9
            text.contains("ten") || text.contains("10") -> 10
            else -> {
                // Try to extract any number from the text as final fallback
                val numberRegex = "\\b(\\d+)\\b".toRegex()
                val match = numberRegex.find(text)
                match?.value?.toIntOrNull() ?: 1
            }
        }
    }
    
    private fun extractNumberFromText(text: String): Int? {
        // Extract numbers from Hindi/English mixed text
        val hindiNumbers = mapOf(
            "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5,
            "छह" to 6, "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10
        )
        
        val englishNumbers = mapOf(
            "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10
        )
        
        // Check Hindi numbers
        for ((word, number) in hindiNumbers) {
            if (text.contains(word)) return number
        }
        
        // Check English numbers
        for ((word, number) in englishNumbers) {
            if (text.contains(word)) return number
        }
        
        // Extract digit numbers
        val numberRegex = "\\d+".toRegex()
        val match = numberRegex.find(text)
        return match?.value?.toIntOrNull()
    }
    
    private fun extractPriceFromText(text: String): Double? {
        // Look for price patterns like "रुपये", "rupees", currency symbols
        val priceRegex = "(\\d+(?:\\.\\d+)?)\\s*(?:रुपये|rupees|₹|rs)".toRegex(RegexOption.IGNORE_CASE)
        val match = priceRegex.find(text)
        return match?.groupValues?.get(1)?.toDoubleOrNull()
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
