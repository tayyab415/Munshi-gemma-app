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

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.R
import com.google.ai.edge.gallery.data.EMPTY_MODEL
import com.google.ai.edge.gallery.data.TASK_LLM_CHAT
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.google.ai.edge.gallery.ui.voiceorder.ChatMessage
import com.google.ai.edge.gallery.ui.voiceorder.ResponseLanguage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/** Navigation destination data */
object InventoryDestination {
    val route = "InventoryRoute"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    navigateUp: () -> Unit,
    onOpenModelManager: () -> Unit = {},
    modelManagerViewModel: ModelManagerViewModel,
    modifier: Modifier = Modifier,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modelManagerState by modelManagerViewModel.uiState.collectAsStateWithLifecycle()
    var showAiChat by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Set the AI model in the ViewModel when it's available
    LaunchedEffect(modelManagerState.selectedModel) {
        if (modelManagerState.selectedModel.name != EMPTY_MODEL.name) {
            viewModel.setAiModel(modelManagerState.selectedModel)
            viewModel.clearModelSelectionMessages()
        } else {
            viewModel.addModelSelectionMessage()
        }
    }

    // Initialize model when model/download state changes
    val curDownloadStatus = modelManagerState.modelDownloadStatus[modelManagerState.selectedModel.name]
    LaunchedEffect(curDownloadStatus, modelManagerState.selectedModel.name) {
        if (modelManagerState.selectedModel.name != EMPTY_MODEL.name && 
            curDownloadStatus?.status == com.google.ai.edge.gallery.data.ModelDownloadStatusType.SUCCEEDED) {
            modelManagerViewModel.initializeModel(
                context = context,
                task = TASK_LLM_CHAT,
                model = modelManagerState.selectedModel
            )
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Inventory Manager",
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = navigateUp) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAiChat = !showAiChat }
                    ) {
                        Icon(
                            if (showAiChat) Icons.Rounded.Close else Icons.Rounded.Inventory,
                            contentDescription = if (showAiChat) "Close AI Chat" else "Open Inventory AI Assistant",
                            tint = if (showAiChat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // AI Chat Section (Collapsible)
            AnimatedVisibility(
                visible = showAiChat,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                InventoryAiChatSection(
                    uiState = uiState,
                    onSendMessage = viewModel::sendMessage,
                    onUpdateInput = viewModel::updateUserInput,
                    onLanguageChange = viewModel::setResponseLanguage,
                    modifier = Modifier.weight(1f),
                    onNavigateToSettings = onOpenModelManager
                )
            }

            // Inventory Section
            Box(
                modifier = Modifier.weight(if (showAiChat) 1f else 2f)
            ) {
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    
                    uiState.error != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Text(
                                    text = uiState.error ?: "Unknown error",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Button(onClick = { /* Reload inventory */ }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    
                    uiState.inventoryItems.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Inventory,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "No inventory items found",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    
                    else -> {
                        val groupedItems = uiState.inventoryItems.groupBy { it.category }
                        
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!showAiChat) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Rounded.Inventory,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "Inventory AI Assistant",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "Ask me about stock levels, consumption patterns, and more!",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            TextButton(onClick = { showAiChat = true }) {
                                                Text("Chat")
                                            }
                                        }
                                    }
                                }
                                
                                item {
                                    InventoryOverviewCard(
                                        inventoryItems = uiState.inventoryItems,
                                        lowStockItems = uiState.lowStockItems,
                                        excessStockItems = uiState.excessStockItems
                                    )
                                }
                                
                                // Alert cards for low stock
                                if (uiState.lowStockItems.isNotEmpty()) {
                                    item {
                                        LowStockAlertCard(lowStockItems = uiState.lowStockItems)
                                    }
                                }
                                
                                item { Spacer(modifier = Modifier.height(8.dp)) }
                            }
                            
                            groupedItems.entries.forEach { (category, itemsInCategory) ->
                                item {
                                    CategoryHeaderCard(
                                        category = category,
                                        itemCount = itemsInCategory.size,
                                        totalValue = itemsInCategory.sumOf { it.currentStock * it.costPerUnit }
                                    )
                                }
                                
                                items(itemsInCategory) { item ->
                                    InventoryItemCard(item = item)
                                }
                                
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryAiChatSection(
    uiState: InventoryUiState,
    onSendMessage: (String) -> Unit,
    onUpdateInput: (String) -> Unit,
    onLanguageChange: (ResponseLanguage) -> Unit,
    onNavigateToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Icon(
                    Icons.Rounded.Inventory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "Inventory AI Assistant",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Language Selection
            Text(
                "Response Language:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(ResponseLanguage.values()) { language ->
                    FilterChip(
                        onClick = { onLanguageChange(language) },
                        label = { 
                            Text(
                                language.displayName,
                                style = MaterialTheme.typography.bodySmall
                            ) 
                        },
                        selected = uiState.selectedLanguage == language
                    )
                }
            }

            // Settings button for selecting a model
            Button(
                onClick = onNavigateToSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Go to Model Manager")
            }
            Spacer(modifier = Modifier.height(16.dp))
            
            // Chat Messages
            val chatListState = rememberLazyListState()
            val scope = rememberCoroutineScope()

            LazyColumn(
                state = chatListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.chatMessages) { message ->
                    InventoryChatMessageBubble(message = message)
                }

                if (uiState.isAiThinking) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                shape = RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Analyzing inventory...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Auto-scroll to bottom when new messages arrive
            LaunchedEffect(uiState.chatMessages.size) {
                if (uiState.chatMessages.isNotEmpty()) {
                    scope.launch {
                        chatListState.animateScrollToItem(uiState.chatMessages.size - 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Input Section
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                val placeholderText = when (uiState.selectedLanguage) {
                    ResponseLanguage.ENGLISH -> "Ask about stock levels, wastage, consumption..."
                    ResponseLanguage.HINDI -> "स्टॉक स्तर, बर्बादी, उपभोग के बारे में पूछें..."
                    ResponseLanguage.MARATHI -> "साठा पातळी, बर्बादी, वापराबद्दल विचारा..."
                }
                
                OutlinedTextField(
                    value = uiState.currentUserInput,
                    onValueChange = onUpdateInput,
                    placeholder = { Text(placeholderText) },
                    modifier = Modifier.weight(1f),
                    maxLines = 3,
                    enabled = !uiState.isAiThinking
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = { 
                        if (uiState.currentUserInput.isNotBlank()) {
                            onSendMessage(uiState.currentUserInput)
                        }
                    },
                    enabled = uiState.currentUserInput.isNotBlank() && !uiState.isAiThinking
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send message",
                        tint = if (uiState.currentUserInput.isNotBlank() && !uiState.isAiThinking) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            // Quick suggestion chips
            if (uiState.chatMessages.size <= 1) {
                Spacer(modifier = Modifier.height(8.dp))
                val quickQuestionsLabel = when (uiState.selectedLanguage) {
                    ResponseLanguage.ENGLISH -> "Quick questions:"
                    ResponseLanguage.HINDI -> "त्वरित प्रश्न:"
                    ResponseLanguage.MARATHI -> "द्रुत प्रश्न:"
                }
                Text(
                    quickQuestionsLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                
                val suggestions = when (uiState.selectedLanguage) {
                    ResponseLanguage.ENGLISH -> listOf(
                        "What items are running low?",
                        "Show me waste patterns",
                        "Which ingredients are most consumed?",
                        "What items are in surplus?"
                    )
                    ResponseLanguage.HINDI -> listOf(
                        "कौन सी वस्तुएं कम हो रही हैं?",
                        "मुझे बर्बादी के पैटर्न दिखाएं",
                        "कौन सी सामग्री सबसे ज्यादा उपयोग होती है?",
                        "कौन सी वस्तुएं अधिक मात्रा में हैं?"
                    )
                    ResponseLanguage.MARATHI -> listOf(
                        "कोणत्या वस्तू संपत आहेत?",
                        "मला बर्बादीचे पैटर्न दाखवा",
                        "कोणते घटक सर्वाधिक वापरले जातात?",
                        "कोणत्या वस्तू जास्त आहेत?"
                    )
                }
                
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(suggestions.chunked(2)) { rowSuggestions ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSuggestions.forEach { suggestion ->
                                SuggestionChip(
                                    onClick = { onSendMessage(suggestion) },
                                    label = { 
                                        Text(
                                            suggestion,
                                            style = MaterialTheme.typography.bodySmall
                                        ) 
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = !uiState.isAiThinking
                                )
                            }
                            // Add empty space if odd number of suggestions in row
                            if (rowSuggestions.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventoryChatMessageBubble(
    message: ChatMessage,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (message.isUser) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ),
            shape = if (message.isUser) {
                RoundedCornerShape(16.dp, 4.dp, 16.dp, 16.dp)
            } else {
                RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp)
            },
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isUser) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    }
                )
            }
        }
    }
}

@Composable
private fun InventoryOverviewCard(
    inventoryItems: List<InventoryItem>,
    lowStockItems: List<InventoryItem>,
    excessStockItems: List<InventoryItem>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("📊", style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    "Inventory Overview",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            
            val totalItems = inventoryItems.size
            val totalValue = inventoryItems.sumOf { it.currentStock * it.costPerUnit }
            val categories = inventoryItems.distinctBy { it.category }.size
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InventorySummaryItem(
                    icon = "📦",
                    label = "Total Items",
                    value = totalItems.toString(),
                    modifier = Modifier.weight(1f)
                )
                
                InventorySummaryItem(
                    icon = "💰",
                    label = "Total Value",
                    value = "₹${String.format("%.0f", totalValue)}",
                    modifier = Modifier.weight(1f)
                )
                
                InventorySummaryItem(
                    icon = "🏷️",
                    label = "Categories",
                    value = categories.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                InventorySummaryItem(
                    icon = "⚠️",
                    label = "Low Stock",
                    value = lowStockItems.size.toString(),
                    modifier = Modifier.weight(1f),
                    isAlert = lowStockItems.isNotEmpty()
                )
                
                InventorySummaryItem(
                    icon = "📈",
                    label = "Excess Stock",
                    value = excessStockItems.size.toString(),
                    modifier = Modifier.weight(1f),
                    isAlert = excessStockItems.isNotEmpty()
                )
                
                InventorySummaryItem(
                    icon = "✅",
                    label = "Normal Stock",
                    value = (totalItems - lowStockItems.size - excessStockItems.size).toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun InventorySummaryItem(
    icon: String,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            icon,
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (isAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LowStockAlertCard(
    lowStockItems: List<InventoryItem>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "⚠️ Low Stock Alert",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            
            Text(
                "The following items are running low and need restocking:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
            )
            
            lowStockItems.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "• ${item.name}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        "${String.format("%.1f", item.currentStock)} ${item.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryHeaderCard(
    category: InventoryCategory,
    itemCount: Int,
    totalValue: Double,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    category.icon,
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        category.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        "$itemCount items",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
                    )
                }
            }
            
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Text(
                    "₹${String.format("%.0f", totalValue)}",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun InventoryItemCard(
    item: InventoryItem,
    modifier: Modifier = Modifier
) {
    val isLowStock = item.currentStock <= item.minThreshold
    val isHighStock = item.currentStock >= item.maxCapacity * 0.9
    val stockPercentage = (item.currentStock / item.maxCapacity).coerceIn(0.0, 1.0)
    
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isLowStock) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Item Icon
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isLowStock -> MaterialTheme.colorScheme.errorContainer
                        isHighStock -> MaterialTheme.colorScheme.tertiaryContainer
                        else -> MaterialTheme.colorScheme.primaryContainer
                    }
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    item.category.icon,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    
                    if (isLowStock) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "LOW",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onError
                            )
                        }
                    }
                }
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Current: ${String.format("%.1f", item.currentStock)} ${item.unit}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    Text(
                        "Min: ${String.format("%.1f", item.minThreshold)} ${item.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                
                // Stock level progress bar
                LinearProgressIndicator(
                    progress = stockPercentage.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    color = when {
                        isLowStock -> MaterialTheme.colorScheme.error
                        isHighStock -> MaterialTheme.colorScheme.tertiary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "₹${String.format("%.0f", item.costPerUnit)}/${item.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Text(
                        item.supplier,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
