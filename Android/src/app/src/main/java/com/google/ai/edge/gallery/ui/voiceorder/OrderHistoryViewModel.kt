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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.gallery.data.SupabaseRepository
import com.google.ai.edge.gallery.data.Order
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.data.Task
import com.google.ai.edge.gallery.data.TASK_LLM_CHAT
import com.google.ai.edge.gallery.ui.llmchat.LlmChatModelHelper
import com.google.ai.edge.gallery.ui.llmchat.ResultListener
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import kotlin.coroutines.resume

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

enum class ResponseLanguage(val displayName: String, val code: String) {
    ENGLISH("English", "en"),
    HINDI("हिंदी", "hi"),
    MARATHI("मराठी", "mr")
}

data class OrderHistoryUiState(
    val orders: List<Order> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiThinking: Boolean = false,
    val currentUserInput: String = "",
    val selectedLanguage: ResponseLanguage = ResponseLanguage.ENGLISH
)

@HiltViewModel
class OrderHistoryViewModel @Inject constructor(
    private val supabaseRepository: SupabaseRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrderHistoryUiState())
    val uiState: StateFlow<OrderHistoryUiState> = _uiState.asStateFlow()

    // AI Model for data analysis - will be set by the UI
    private var aiModel: Model? = null
    private var task: Task = TASK_LLM_CHAT

    init {
        // Initialize with a welcome message from AI
        _uiState.value = _uiState.value.copy(
            chatMessages = listOf(
                ChatMessage(
                    text = "Hi! I'm your AI Data Analyst. Ask me specific questions like:\n• \"What are my most popular items?\"\n• \"Show me sales trends\"\n• \"When are my peak hours?\"",
                    isUser = false
                )
            )
        )
    }

    fun setAiModel(model: Model) {
        // Clean up previous model if it exists
        aiModel?.let { oldModel ->
            LlmChatModelHelper.cleanUp(oldModel)
        }
        
        this.aiModel = model
    }

    fun clearModelSelectionMessages() {
        // Remove any messages asking to select a model
        val filteredMessages = _uiState.value.chatMessages.filter { message ->
            !(!message.isUser && (message.text.contains("Before we start, please select") || 
                                 message.text.contains("AI Model not selected")))
        }
        _uiState.value = _uiState.value.copy(chatMessages = filteredMessages)
    }

    fun addModelSelectionMessage() {
        // Add message to prompt user to select a model
        val hasModelMessage = _uiState.value.chatMessages.any { message ->
            !message.isUser && (message.text.contains("Before we start, please select") || 
                               message.text.contains("AI Model not selected"))
        }
        
        if (!hasModelMessage) {
            _uiState.value = _uiState.value.copy(
                chatMessages = _uiState.value.chatMessages + ChatMessage(
                    text = "Before we start, please select an AI model from the Model Manager.",
                    isUser = false
                )
            )
        }
    }

    fun loadOrders() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoading = true,
                error = null
            )

            try {
                val result = supabaseRepository.fetchOrders()
                result.fold(
                    onSuccess = { orders ->
                        // Combine real orders with dummy data
                        val allOrders = (orders + generateDummyOrders()).sortedByDescending { it.createdAt }
                        _uiState.value = _uiState.value.copy(
                            orders = allOrders,
                            isLoading = false
                        )
                    },
                    onFailure = { exception ->
                        // If fetching fails, show dummy data only
                        val dummyOrders = generateDummyOrders().sortedByDescending { it.createdAt }
                        _uiState.value = _uiState.value.copy(
                            orders = dummyOrders,
                            isLoading = false
                        )
                    }
                )
            } catch (e: Exception) {
                // If fetching fails, show dummy data only
                val dummyOrders = generateDummyOrders().sortedByDescending { it.createdAt }
                _uiState.value = _uiState.value.copy(
                    orders = dummyOrders,
                    isLoading = false
                )
            }
        }
    }

    fun refreshOrders() {
        loadOrders()
    }

    fun updateUserInput(input: String) {
        _uiState.value = _uiState.value.copy(currentUserInput = input)
    }

    fun setResponseLanguage(language: ResponseLanguage) {
        _uiState.value = _uiState.value.copy(selectedLanguage = language)
    }

    fun sendMessage(message: String) {
        if (message.isBlank()) return

        if (aiModel == null) {
            val errorMessage = ChatMessage(
                text = "AI Model not selected. Please go to the Model Manager in settings and select a model for LLM Chat.",
                isUser = false
            )
            _uiState.value = _uiState.value.copy(
                chatMessages = _uiState.value.chatMessages + errorMessage,
                currentUserInput = ""
            )
            return
        }

        // Add user message
        val userMessage = ChatMessage(text = message, isUser = true)
        _uiState.value = _uiState.value.copy(
            chatMessages = _uiState.value.chatMessages + userMessage,
            currentUserInput = "",
            isAiThinking = true
        )

        // Process with AI
        viewModelScope.launch {
            try {
                val aiResponse = getAiAnalysis(message, _uiState.value.orders)
                val aiMessage = ChatMessage(text = aiResponse, isUser = false)
                
                _uiState.value = _uiState.value.copy(
                    chatMessages = _uiState.value.chatMessages + aiMessage,
                    isAiThinking = false
                )
            } catch (e: Exception) {
                val errorMessage = ChatMessage(
                    text = "Sorry, I encountered an error while analyzing your data. Please try again.",
                    isUser = false
                )
                _uiState.value = _uiState.value.copy(
                    chatMessages = _uiState.value.chatMessages + errorMessage,
                    isAiThinking = false
                )
            }
        }
    }

    fun resetAiSession() {
        aiModel?.let { model ->
            viewModelScope.launch(Dispatchers.Default) {
                try {
                    // Add a system message about resetting
                    val resetMessage = ChatMessage(
                        text = "Resetting AI session...",
                        isUser = false
                    )
                    _uiState.value = _uiState.value.copy(
                        chatMessages = _uiState.value.chatMessages + resetMessage
                    )
                    
                    LlmChatModelHelper.resetSession(model)
                    
                    // Update the message to show completion
                    val updatedMessages = _uiState.value.chatMessages.toMutableList()
                    val lastIndex = updatedMessages.size - 1
                    if (lastIndex >= 0 && updatedMessages[lastIndex].text == "Resetting AI session...") {
                        updatedMessages[lastIndex] = ChatMessage(
                            text = "AI session reset successfully. You can continue chatting!",
                            isUser = false
                        )
                    }
                    _uiState.value = _uiState.value.copy(chatMessages = updatedMessages)
                } catch (e: Exception) {
                    val errorMessage = ChatMessage(
                        text = "Failed to reset AI session: ${e.message}",
                        isUser = false
                    )
                    _uiState.value = _uiState.value.copy(
                        chatMessages = _uiState.value.chatMessages + errorMessage
                    )
                }
            }
        }
    }

    private suspend fun getAiAnalysis(userQuestion: String, orders: List<Order>): String {
        val currentModel = aiModel ?: return "AI model is not ready. Please select a model from the settings."

        // Wait for the ModelManager to initialize model properly
        // Don't manually initialize - let ModelManagerViewModel handle it
        while (currentModel.instance == null) {
            kotlinx.coroutines.delay(100)
        }

        return performInference(userQuestion, orders, currentModel)
    }

    private suspend fun performInference(userQuestion: String, orders: List<Order>, model: Model): String {
        val dataContext = generateConciseDataContext(orders)
        val prompt = buildContextualPrompt(userQuestion, dataContext)
        
        return suspendCancellableCoroutine { continuation ->
            val resultBuffer = StringBuilder()
            try {
                LlmChatModelHelper.runInference(
                    model = model,
                    input = prompt,
                    resultListener = { partialResult, done ->
                        resultBuffer.append(partialResult)
                        if (done) {
                            if (continuation.isActive) {
                                continuation.resume(resultBuffer.toString())
                            }
                        }
                    },
                    cleanUpListener = {
                        // Optional cleanup after inference
                    }
                )
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resume("Error during AI inference: ${e.message}")
                }
            }
        }
    }

    private fun buildContextualPrompt(userQuestion: String, dataContext: String): String {
        val currentState = _uiState.value
        val languageInstruction = when (currentState.selectedLanguage) {
            ResponseLanguage.ENGLISH -> "Answer in English."
            ResponseLanguage.HINDI -> "Answer in Hindi (हिंदी में जवाब दें)."
            ResponseLanguage.MARATHI -> "Answer in Marathi (मराठीत उत्तर द्या)."
        }
        
        return when {
            userQuestion.lowercase().contains("popular") || userQuestion.lowercase().contains("most") -> {
                "Based on this order data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Provide a brief, specific answer focusing only on what the user asked. Keep it under 3 sentences."
            }
            userQuestion.lowercase().contains("trend") || userQuestion.lowercase().contains("pattern") -> {
                "Based on this order data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Analyze the trend briefly in 2-3 sentences. Be specific with numbers if available."
            }
            userQuestion.lowercase().contains("when") || userQuestion.lowercase().contains("time") || userQuestion.lowercase().contains("hour") -> {
                "Based on this order data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Answer briefly about timing patterns. Keep it under 2 sentences."
            }
            userQuestion.lowercase().contains("revenue") || userQuestion.lowercase().contains("money") || userQuestion.lowercase().contains("sales") -> {
                "Based on this order data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Provide a brief financial summary. Use exact numbers from the data. Keep it under 3 sentences."
            }
            else -> {
                "Based on this order data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Answer the specific question briefly and directly. Be concise and factual."
            }
        }
    }

    private fun generateConciseDataContext(orders: List<Order>): String {
        if (orders.isEmpty()) {
            return "No orders available."
        }

        // Get only essential stats
        val totalOrders = orders.size
        val totalRevenue = orders.mapNotNull { it.price }.sum()
        
        // Top 3 products by frequency
        val topProducts = orders.groupBy { it.productName }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }
            .take(3)
        
        // Peak hour analysis
        val hourStats = orders.groupBy { 
            SimpleDateFormat("HH", Locale.getDefault()).format(Date(it.createdAt)).toInt()
        }.mapValues { it.value.size }
        
        val peakHour = hourStats.maxByOrNull { it.value }?.key
        
        // Recent order
        val latestOrder = orders.maxByOrNull { it.createdAt }
        
        return "Total: $totalOrders orders, ${"%.0f".format(totalRevenue)} revenue. Top items: ${topProducts.joinToString(", ") { "${it.first} (${it.second}x)" }}. ${peakHour?.let { "Peak hour: ${it}:00" } ?: ""}. Latest: ${latestOrder?.productName ?: "None"}."
    }

    private fun generateDummyOrders(): List<Order> {
        // Simplified menu with only 3 items
        val products = listOf(
            "Masala Chai" to (15.0 to 25.0),
            "Samosa" to (12.0 to 18.0),
            "Burger" to (45.0 to 65.0)
        )

        val orders = mutableListOf<Order>()
        val calendar = Calendar.getInstance()
        
        // Generate orders for May 2024
        calendar.set(2024, Calendar.MAY, 1)
        val mayDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        
        for (day in 1..mayDays) {
            calendar.set(2024, Calendar.MAY, day)
            val ordersPerDay = (15..25).random() // Reduced for 3 items
            
            for (i in 1..ordersPerDay) {
                val hour = when ((0..100).random()) {
                    in 0..15 -> (7..9).random() // Morning peak
                    in 16..35 -> (12..14).random() // Lunch peak  
                    in 36..50 -> (16..18).random() // Evening peak
                    else -> (10..21).random() // Random other hours
                }
                val minute = (0..59).random()
                
                calendar.set(Calendar.HOUR_OF_DAY, hour)
                calendar.set(Calendar.MINUTE, minute)
                calendar.set(Calendar.SECOND, (0..59).random())
                
                val product = products.random()
                val priceRange = product.second
                val price = (priceRange.first + Math.random() * (priceRange.second - priceRange.first))
                
                orders.add(
                    Order(
                        id = UUID.randomUUID().toString(),
                        productName = product.first,
                        quantity = (1..3).random(),
                        price = price,
                        createdAt = calendar.timeInMillis
                    )
                )
            }
        }
        
        // Generate orders for June 2024
        calendar.set(2024, Calendar.JUNE, 1)
        val juneDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        
        for (day in 1..juneDays) {
            calendar.set(2024, Calendar.JUNE, day)
            val ordersPerDay = (18..28).random() // Slightly higher for June
            
            for (i in 1..ordersPerDay) {
                val hour = when ((0..100).random()) {
                    in 0..18 -> (7..9).random() // Morning peak (increased)
                    in 19..40 -> (12..14).random() // Lunch peak
                    in 41..55 -> (16..18).random() // Evening peak
                    else -> (10..21).random() // Random other hours
                }
                val minute = (0..59).random()
                
                calendar.set(Calendar.HOUR_OF_DAY, hour)
                calendar.set(Calendar.MINUTE, minute)
                calendar.set(Calendar.SECOND, (0..59).random())
                
                val product = products.random()
                val priceRange = product.second
                val price = (priceRange.first + Math.random() * (priceRange.second - priceRange.first))
                
                orders.add(
                    Order(
                        id = UUID.randomUUID().toString(),
                        productName = product.first,
                        quantity = (1..3).random(),
                        price = price,
                        createdAt = calendar.timeInMillis
                    )
                )
            }
        }
        
        return orders
    }

    private fun generateDataSummary(orders: List<Order>): String {
        if (orders.isEmpty()) {
            return "No orders available for analysis."
        }

        val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        
        // Basic statistics
        val totalOrders = orders.size
        val totalRevenue = orders.mapNotNull { it.price }.sum()
        val avgOrderValue = if (totalRevenue > 0) totalRevenue / orders.count { it.price != null } else 0.0
        
        // Product analysis
        val productStats = orders.groupBy { it.productName }
            .mapValues { (_, orders) -> 
                val count = orders.size
                val totalQty = orders.sumOf { it.quantity }
                val revenue = orders.mapNotNull { it.price }.sum()
                Triple(count, totalQty, revenue)
            }
        
        // Time analysis
        val dates = orders.map { Date(it.createdAt) }
        val oldestOrder = dates.minOrNull()
        val newestOrder = dates.maxOrNull()
        
        // Hour analysis
        val hourStats = orders.groupBy { 
            SimpleDateFormat("HH", Locale.getDefault()).format(Date(it.createdAt)).toInt()
        }.mapValues { it.value.size }
        
        val peakHour = hourStats.maxByOrNull { it.value }
        
        return """
Total Orders: $totalOrders
Total Revenue: ${"%.2f".format(totalRevenue)}
Average Order Value: ${"%.2f".format(avgOrderValue)}
Date Range: ${oldestOrder?.let { dateFormat.format(it) } ?: "N/A"} to ${newestOrder?.let { dateFormat.format(it) } ?: "N/A"}

PRODUCT BREAKDOWN:
${productStats.entries.joinToString("\n") { (product, stats) ->
    "- $product: ${stats.first} orders, ${stats.second} total items, ${"%.2f".format(stats.third)} revenue"
}}

TIME INSIGHTS:
${if (peakHour != null) "Peak Hour: ${peakHour.key}:00 (${peakHour.value} orders)" else "No clear peak time"}

RECENT ORDERS (Last 5):
${orders.take(5).joinToString("\n") { order ->
    "- ${order.productName} (${order.quantity}x) at ${timeFormat.format(Date(order.createdAt))} on ${dateFormat.format(Date(order.createdAt))}"
}}
        """.trimIndent()
    }

    override fun onCleared() {
        super.onCleared()
        // Clean up AI model resources when ViewModel is destroyed
        aiModel?.let { model ->
            LlmChatModelHelper.cleanUp(model)
        }
    }
}
