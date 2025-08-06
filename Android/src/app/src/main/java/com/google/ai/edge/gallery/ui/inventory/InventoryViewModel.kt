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

package com.google.ai.edge.gallery.ui.inventory

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.data.Task
import com.google.ai.edge.gallery.data.TASK_LLM_CHAT
import com.google.ai.edge.gallery.ui.llmchat.LlmChatModelHelper
import com.google.ai.edge.gallery.ui.voiceorder.ChatMessage
import com.google.ai.edge.gallery.ui.voiceorder.ResponseLanguage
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
import kotlin.random.Random

data class InventoryItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val currentStock: Double,
    val unit: String, // kg, liters, pieces, etc.
    val minThreshold: Double,
    val maxCapacity: Double,
    val costPerUnit: Double,
    val supplier: String,
    val lastRestocked: Long,
    val category: InventoryCategory
)

enum class InventoryCategory(val displayName: String, val icon: String) {
    BEVERAGE_INGREDIENTS("Beverage Ingredients", "☕"),
    SNACK_INGREDIENTS("Snack Ingredients", "🥟"),
    MAIN_INGREDIENTS("Main Ingredients", "🍔"),
    PACKAGING("Packaging", "📦"),
    CONSUMABLES("Consumables", "🥤")
}

data class InventoryTransaction(
    val id: String = UUID.randomUUID().toString(),
    val itemId: String,
    val itemName: String,
    val type: TransactionType,
    val quantity: Double,
    val reason: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class TransactionType(val displayName: String, val icon: String) {
    RESTOCK("Restock", "📈"),
    CONSUMPTION("Used for Order", "📉"),
    WASTE("Waste/Expired", "🗑️"),
    ADJUSTMENT("Manual Adjustment", "⚖️")
}

// Recipe definitions - how much raw material needed per item
data class Recipe(
    val itemName: String,
    val ingredients: Map<String, Double> // ingredient name to quantity needed
)

data class InventoryUiState(
    val inventoryItems: List<InventoryItem> = emptyList(),
    val transactions: List<InventoryTransaction> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isAiThinking: Boolean = false,
    val currentUserInput: String = "",
    val selectedLanguage: ResponseLanguage = ResponseLanguage.ENGLISH,
    val lowStockItems: List<InventoryItem> = emptyList(),
    val excessStockItems: List<InventoryItem> = emptyList()
)

@HiltViewModel
class InventoryViewModel @Inject constructor(
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(InventoryUiState())
    val uiState: StateFlow<InventoryUiState> = _uiState.asStateFlow()

    // AI Model for inventory analysis
    private var aiModel: Model? = null
    private var task: Task = TASK_LLM_CHAT

    // Recipe definitions for our 3 menu items
    private val recipes = listOf(
        Recipe("Masala Chai", mapOf(
            "Tea Leaves" to 0.005, // 5g per cup
            "Milk" to 0.15,        // 150ml per cup  
            "Sugar" to 0.01,       // 10g per cup
            "Spices" to 0.002      // 2g per cup
        )),
        Recipe("Samosa", mapOf(
            "Flour" to 0.05,       // 50g per samosa
            "Potatoes" to 0.08,    // 80g per samosa
            "Oil" to 0.02,         // 20ml for frying
            "Spices" to 0.003      // 3g per samosa
        )),
        Recipe("Burger", mapOf(
            "Burger Buns" to 1.0,  // 1 bun per burger
            "Patty" to 0.12,       // 120g patty
            "Cheese" to 0.02,      // 20g cheese
            "Vegetables" to 0.05,  // 50g vegetables
            "Oil" to 0.01          // 10ml for cooking
        ))
    )

    init {
        loadInventory()
        // Initialize with a welcome message from AI
        _uiState.value = _uiState.value.copy(
            chatMessages = listOf(
                ChatMessage(
                    text = "Hi! I'm your Inventory AI Assistant. Ask me about:\n• \"What items are running low?\"\n• \"Show me waste trends\"\n• \"Which ingredients are most consumed?\"",
                    isUser = false
                )
            )
        )
    }

    fun setAiModel(model: Model) {
        aiModel?.let { oldModel ->
            LlmChatModelHelper.cleanUp(oldModel)
        }
        this.aiModel = model
    }

    fun clearModelSelectionMessages() {
        val filteredMessages = _uiState.value.chatMessages.filter { message ->
            !(!message.isUser && (message.text.contains("Before we start, please select") || 
                                 message.text.contains("AI Model not selected")))
        }
        _uiState.value = _uiState.value.copy(chatMessages = filteredMessages)
    }

    fun addModelSelectionMessage() {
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

    private fun loadInventory() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                val inventoryItems = generateInventoryData()
                val transactions = generateTransactionHistory(inventoryItems)
                val lowStock = inventoryItems.filter { it.currentStock <= it.minThreshold }
                val excessStock = inventoryItems.filter { it.currentStock >= it.maxCapacity * 0.9 }
                
                _uiState.value = _uiState.value.copy(
                    inventoryItems = inventoryItems,
                    transactions = transactions,
                    lowStockItems = lowStock,
                    excessStockItems = excessStock,
                    isLoading = false
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to load inventory: ${e.message}"
                )
            }
        }
    }

    fun processOrder(itemName: String, quantity: Int) {
        viewModelScope.launch {
            val recipe = recipes.find { it.itemName == itemName }
            if (recipe == null) return@launch

            val updatedItems = _uiState.value.inventoryItems.toMutableList()
            val newTransactions = mutableListOf<InventoryTransaction>()

            recipe.ingredients.forEach { (ingredientName, amountPerItem) ->
                val totalNeeded = amountPerItem * quantity
                val itemIndex = updatedItems.indexOfFirst { it.name == ingredientName }
                
                if (itemIndex != -1) {
                    val item = updatedItems[itemIndex]
                    val newStock = maxOf(0.0, item.currentStock - totalNeeded)
                    updatedItems[itemIndex] = item.copy(currentStock = newStock)
                    
                    // Record transaction
                    newTransactions.add(
                        InventoryTransaction(
                            itemId = item.id,
                            itemName = item.name,
                            type = TransactionType.CONSUMPTION,
                            quantity = totalNeeded,
                            reason = "Order: $quantity x $itemName"
                        )
                    )
                }
            }

            // Update UI state
            val allTransactions = (_uiState.value.transactions + newTransactions).sortedByDescending { it.timestamp }
            val lowStock = updatedItems.filter { it.currentStock <= it.minThreshold }
            val excessStock = updatedItems.filter { it.currentStock >= it.maxCapacity * 0.9 }
            
            _uiState.value = _uiState.value.copy(
                inventoryItems = updatedItems,
                transactions = allTransactions,
                lowStockItems = lowStock,
                excessStockItems = excessStock
            )
        }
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

        val userMessage = ChatMessage(text = message, isUser = true)
        _uiState.value = _uiState.value.copy(
            chatMessages = _uiState.value.chatMessages + userMessage,
            currentUserInput = "",
            isAiThinking = true
        )

        viewModelScope.launch {
            try {
                val aiResponse = getInventoryAnalysis(message)
                val aiMessage = ChatMessage(text = aiResponse, isUser = false)
                
                _uiState.value = _uiState.value.copy(
                    chatMessages = _uiState.value.chatMessages + aiMessage,
                    isAiThinking = false
                )
            } catch (e: Exception) {
                val errorMessage = ChatMessage(
                    text = "Sorry, I encountered an error while analyzing your inventory data. Please try again.",
                    isUser = false
                )
                _uiState.value = _uiState.value.copy(
                    chatMessages = _uiState.value.chatMessages + errorMessage,
                    isAiThinking = false
                )
            }
        }
    }

    private suspend fun getInventoryAnalysis(userQuestion: String): String {
        val currentModel = aiModel ?: return "AI model is not ready. Please select a model from the settings."

        while (currentModel.instance == null) {
            kotlinx.coroutines.delay(100)
        }

        return performInventoryInference(userQuestion, currentModel)
    }

    private suspend fun performInventoryInference(userQuestion: String, model: Model): String {
        val dataContext = generateInventoryDataContext()
        val prompt = buildInventoryPrompt(userQuestion, dataContext)
        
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
                    cleanUpListener = {}
                )
            } catch (e: Exception) {
                if (continuation.isActive) {
                    continuation.resume("Error during inventory analysis: ${e.message}")
                }
            }
        }
    }

    private fun buildInventoryPrompt(userQuestion: String, dataContext: String): String {
        val currentState = _uiState.value
        val languageInstruction = when (currentState.selectedLanguage) {
            ResponseLanguage.ENGLISH -> "Answer in English."
            ResponseLanguage.HINDI -> "Answer in Hindi (हिंदी में जवाब दें)."
            ResponseLanguage.MARATHI -> "Answer in Marathi (मराठीत उत्तर द्या)."
        }
        
        return when {
            userQuestion.lowercase().contains("low") || userQuestion.lowercase().contains("depleted") -> {
                "Based on this inventory data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Focus on items with low stock levels. Be specific and brief."
            }
            userQuestion.lowercase().contains("surplus") || userQuestion.lowercase().contains("excess") -> {
                "Based on this inventory data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Focus on items with high stock levels. Be specific and brief."
            }
            userQuestion.lowercase().contains("waste") || userQuestion.lowercase().contains("expired") -> {
                "Based on this inventory data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Analyze waste patterns and expired items. Keep it under 3 sentences."
            }
            userQuestion.lowercase().contains("consumed") || userQuestion.lowercase().contains("usage") -> {
                "Based on this inventory data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Analyze consumption patterns. Be specific with numbers."
            }
            else -> {
                "Based on this inventory data: $dataContext\n\nQuestion: $userQuestion\n\n$languageInstruction Answer the inventory question briefly and directly."
            }
        }
    }

    private fun generateInventoryDataContext(): String {
        val items = _uiState.value.inventoryItems
        val transactions = _uiState.value.transactions.take(50) // Last 50 transactions
        
        val lowStockItems = items.filter { it.currentStock <= it.minThreshold }
        val highStockItems = items.filter { it.currentStock >= it.maxCapacity * 0.8 }
        val totalValue = items.sumOf { it.currentStock * it.costPerUnit }
        
        val consumptionData = transactions
            .filter { it.type == TransactionType.CONSUMPTION }
            .groupBy { it.itemName }
            .mapValues { it.value.sumOf { transaction -> transaction.quantity } }
            .toList()
            .sortedByDescending { it.second }
            .take(3)

        return "Total inventory value: ₹${String.format("%.0f", totalValue)}. " +
                "Low stock (${lowStockItems.size} items): ${lowStockItems.joinToString(", ") { "${it.name} (${String.format("%.1f", it.currentStock)} ${it.unit})" }}. " +
                "High stock items: ${highStockItems.joinToString(", ") { "${it.name} (${String.format("%.1f", it.currentStock)} ${it.unit})" }}. " +
                "Most consumed: ${consumptionData.joinToString(", ") { "${it.first} (${String.format("%.1f", it.second)} units)" }}."
    }

    private fun generateInventoryData(): List<InventoryItem> {
        val calendar = Calendar.getInstance()
        
        return listOf(
            // Beverage ingredients for Tea
            InventoryItem(
                name = "Tea Leaves",
                currentStock = 2.5,
                unit = "kg",
                minThreshold = 1.0,
                maxCapacity = 10.0,
                costPerUnit = 400.0,
                supplier = "Tata Tea",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, -15) }.timeInMillis,
                category = InventoryCategory.BEVERAGE_INGREDIENTS
            ),
            InventoryItem(
                name = "Milk",
                currentStock = 8.2,
                unit = "liters",
                minThreshold = 5.0,
                maxCapacity = 25.0,
                costPerUnit = 55.0,
                supplier = "Amul Dairy",
                lastRestocked = calendar.apply { set(Calendar.DAY_OF_YEAR, calendar.get(Calendar.DAY_OF_YEAR) + 15 - 2) }.timeInMillis,
                category = InventoryCategory.BEVERAGE_INGREDIENTS
            ),
            InventoryItem(
                name = "Sugar",
                currentStock = 12.0,
                unit = "kg",
                minThreshold = 3.0,
                maxCapacity = 20.0,
                costPerUnit = 45.0,
                supplier = "Local Supplier",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 2 - 10) }.timeInMillis,
                category = InventoryCategory.BEVERAGE_INGREDIENTS
            ),
            InventoryItem(
                name = "Spices",
                currentStock = 0.8,
                unit = "kg",
                minThreshold = 0.5,
                maxCapacity = 3.0,
                costPerUnit = 200.0,
                supplier = "MDH Spices",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 10 - 20) }.timeInMillis,
                category = InventoryCategory.BEVERAGE_INGREDIENTS
            ),
            
            // Snack ingredients for Samosa
            InventoryItem(
                name = "Flour",
                currentStock = 15.5,
                unit = "kg",
                minThreshold = 5.0,
                maxCapacity = 25.0,
                costPerUnit = 35.0,
                supplier = "Aashirvaad",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 20 - 12) }.timeInMillis,
                category = InventoryCategory.SNACK_INGREDIENTS
            ),
            InventoryItem(
                name = "Potatoes",
                currentStock = 3.2,
                unit = "kg",
                minThreshold = 5.0,
                maxCapacity = 20.0,
                costPerUnit = 25.0,
                supplier = "Local Vendor",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 12 - 4) }.timeInMillis,
                category = InventoryCategory.SNACK_INGREDIENTS
            ),
            
            // Main ingredients for Burger
            InventoryItem(
                name = "Burger Buns",
                currentStock = 45.0,
                unit = "pieces",
                minThreshold = 20.0,
                maxCapacity = 100.0,
                costPerUnit = 8.0,
                supplier = "Britannia",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 4 - 3) }.timeInMillis,
                category = InventoryCategory.MAIN_INGREDIENTS
            ),
            InventoryItem(
                name = "Patty",
                currentStock = 2.8,
                unit = "kg",
                minThreshold = 2.0,
                maxCapacity = 8.0,
                costPerUnit = 250.0,
                supplier = "Fresh Foods",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 3 - 2) }.timeInMillis,
                category = InventoryCategory.MAIN_INGREDIENTS
            ),
            InventoryItem(
                name = "Cheese",
                currentStock = 1.2,
                unit = "kg",
                minThreshold = 0.5,
                maxCapacity = 3.0,
                costPerUnit = 400.0,
                supplier = "Amul",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 2 - 5) }.timeInMillis,
                category = InventoryCategory.MAIN_INGREDIENTS
            ),
            InventoryItem(
                name = "Vegetables",
                currentStock = 4.8,
                unit = "kg",
                minThreshold = 3.0,
                maxCapacity = 10.0,
                costPerUnit = 30.0,
                supplier = "Local Market",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 5 - 1) }.timeInMillis,
                category = InventoryCategory.MAIN_INGREDIENTS
            ),
            
            // Common ingredient
            InventoryItem(
                name = "Oil",
                currentStock = 8.5,
                unit = "liters",
                minThreshold = 3.0,
                maxCapacity = 15.0,
                costPerUnit = 120.0,
                supplier = "Fortune",
                lastRestocked = calendar.apply { add(Calendar.DAY_OF_YEAR, 1 - 8) }.timeInMillis,
                category = InventoryCategory.MAIN_INGREDIENTS
            )
        )
    }

    private fun generateTransactionHistory(items: List<InventoryItem>): List<InventoryTransaction> {
        val transactions = mutableListOf<InventoryTransaction>()
        val calendar = Calendar.getInstance()
        
        // Generate realistic transaction history for last 2 months
        for (daysAgo in 1..60) {
            calendar.add(Calendar.DAY_OF_YEAR, -1)
            val dailyTransactions = (2..8).random()
            
            repeat(dailyTransactions) {
                val item = items.random()
                val transactionType = when ((1..100).random()) {
                    in 1..70 -> TransactionType.CONSUMPTION
                    in 71..85 -> TransactionType.RESTOCK
                    in 86..95 -> TransactionType.ADJUSTMENT
                    else -> TransactionType.WASTE
                }
                
                val quantity = when (transactionType) {
                    TransactionType.CONSUMPTION -> Random.nextDouble(0.1, 2.0)
                    TransactionType.RESTOCK -> Random.nextDouble(5.0, 20.0)
                    TransactionType.WASTE -> Random.nextDouble(0.1, 1.0)
                    TransactionType.ADJUSTMENT -> Random.nextDouble(-2.0, 2.0)
                }
                
                transactions.add(
                    InventoryTransaction(
                        itemId = item.id,
                        itemName = item.name,
                        type = transactionType,
                        quantity = quantity,
                        reason = when (transactionType) {
                            TransactionType.CONSUMPTION -> "Daily operations"
                            TransactionType.RESTOCK -> "Weekly restock"
                            TransactionType.WASTE -> "Expiry/damage"
                            TransactionType.ADJUSTMENT -> "Stock correction"
                        },
                        timestamp = calendar.timeInMillis
                    )
                )
            }
        }
        
        return transactions.sortedByDescending { it.timestamp }
    }

    override fun onCleared() {
        super.onCleared()
        aiModel?.let { model ->
            LlmChatModelHelper.cleanUp(model)
        }
    }
}
