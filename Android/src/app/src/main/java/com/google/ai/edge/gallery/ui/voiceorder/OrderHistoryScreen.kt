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

import androidx.compose.animation.*
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.ShoppingBag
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
import com.google.ai.edge.gallery.data.Order
import com.google.ai.edge.gallery.data.TASK_LLM_CHAT
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/** Navigation destination data */
object OrderHistoryDestination {
    val route = "OrderHistoryRoute"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderHistoryScreen(
    navigateUp: () -> Unit,
    onOpenModelManager: () -> Unit = {},
    modelManagerViewModel: ModelManagerViewModel,
    modifier: Modifier = Modifier,
    viewModel: OrderHistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val modelManagerState by modelManagerViewModel.uiState.collectAsStateWithLifecycle()
    var showAiChat by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadOrders()
    }

    // Set the AI model in the ViewModel when it's available
    LaunchedEffect(modelManagerState.selectedModel) {
        // Check if the model is not empty and use it
        if (modelManagerState.selectedModel.name != EMPTY_MODEL.name) {
            viewModel.setAiModel(modelManagerState.selectedModel)
            // Clear the "select model" message when a model is available
            viewModel.clearModelSelectionMessages()
        } else {
            // Add the "select model" message if no model is selected
            viewModel.addModelSelectionMessage()
        }
    }

    // Initialize model when model/download state changes (similar to ChatView)
    val curDownloadStatus = modelManagerState.modelDownloadStatus[modelManagerState.selectedModel.name]
    LaunchedEffect(curDownloadStatus, modelManagerState.selectedModel.name) {
        if (modelManagerState.selectedModel.name != EMPTY_MODEL.name && 
            curDownloadStatus?.status == com.google.ai.edge.gallery.data.ModelDownloadStatusType.SUCCEEDED) {
            // Initialize the model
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
                        stringResource(R.string.order_history),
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
                            if (showAiChat) Icons.Rounded.Close else Icons.Rounded.Psychology,
                            contentDescription = if (showAiChat) "Close AI Chat" else "Open AI Data Analyst",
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
                AiChatSection(
                    uiState = uiState,
                    onSendMessage = viewModel::sendMessage,
                    onUpdateInput = viewModel::updateUserInput,
                    onLanguageChange = viewModel::setResponseLanguage,
                    modifier = Modifier.weight(1f),
                    onNavigateToSettings = onOpenModelManager
                )
            }

            // Orders Section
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
                                Button(onClick = { viewModel.loadOrders() }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                    
                    uiState.orders.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ShoppingBag,
                                    contentDescription = null,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.no_orders_found),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    stringResource(R.string.no_orders_description),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    
                    else -> {
                        val groupedOrders = uiState.orders.groupBy { order ->
                            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(order.createdAt))
                        }
                        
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
                                                Icons.Rounded.Psychology,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "AI Data Analyst",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "Ask me about sales trends, popular items, and more!",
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
                                    OrderSummaryCard(orders = uiState.orders)
                                }
                                
                                item { Spacer(modifier = Modifier.height(8.dp)) }
                            }
                            
                            groupedOrders.entries.forEach { (monthYear, ordersInMonth) ->
                                item {
                                    MonthHeaderCard(
                                        monthYear = monthYear,
                                        orderCount = ordersInMonth.size,
                                        totalRevenue = ordersInMonth.mapNotNull { it.price }.sum()
                                    )
                                }
                                
                                items(ordersInMonth) { order ->
                                    OrderItem(order = order)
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
private fun AiChatSection(
    uiState: OrderHistoryUiState,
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
                    Icons.Rounded.Psychology,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    "AI Data Analyst",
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
                    ChatMessageBubble(message = message)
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
                                        "Analyzing data...",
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
                    ResponseLanguage.ENGLISH -> "Ask about sales, trends, popular items..."
                    ResponseLanguage.HINDI -> "बिक्री, ट्रेंड्स, लोकप्रिय आइटम के बारे में पूछें..."
                    ResponseLanguage.MARATHI -> "विक्री, ट्रेंड, लोकप्रिय वस्तूंबद्दल विचारा..."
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
                        "What are my most popular items?",
                        "Show me sales trends",
                        "When are my peak hours?",
                        "How much revenue have I made?"
                    )
                    ResponseLanguage.HINDI -> listOf(
                        "मेरे सबसे लोकप्रिय आइटम कौन से हैं?",
                        "मुझे सेल्स ट्रेंड्स दिखाएं",
                        "मेरे पीक आवर्स कब हैं?",
                        "मैंने कितना रेवेन्यू बनाया है?"
                    )
                    ResponseLanguage.MARATHI -> listOf(
                        "माझे सर्वात लोकप्रिय आयटम कोणते आहेत?",
                        "मला विक्री ट्रेंड दाखवा",
                        "माझे पीक तास कधी आहेत?",
                        "मी किती कमाई केली आहे?"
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
private fun OrderSummaryCard(
    orders: List<Order>,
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
                    "Business Overview",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            
            val totalOrders = orders.size
            val totalRevenue = orders.mapNotNull { it.price }.sum()
            val avgOrderValue = if (totalRevenue > 0) totalRevenue / orders.count { it.price != null } else 0.0
            val topProduct = orders.groupBy { it.productName }.maxByOrNull { it.value.size }?.key
            val uniqueProducts = orders.distinctBy { it.productName }.size
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryItem(
                    icon = "📦",
                    label = "Total Orders",
                    value = totalOrders.toString(),
                    modifier = Modifier.weight(1f)
                )
                
                SummaryItem(
                    icon = "💰",
                    label = "Revenue",
                    value = "₹${String.format("%.0f", totalRevenue)}",
                    modifier = Modifier.weight(1f)
                )
                
                SummaryItem(
                    icon = "📈",
                    label = "Avg Order",
                    value = "₹${String.format("%.0f", avgOrderValue)}",
                    modifier = Modifier.weight(1f)
                )
                
                SummaryItem(
                    icon = "🍽️",
                    label = "Menu Items",
                    value = uniqueProducts.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            
            if (topProduct != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏆", style = MaterialTheme.typography.headlineLarge)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                "Most Popular Item",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                topProduct,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            val topProductCount = orders.count { it.productName == topProduct }
                            Text(
                                "Ordered $topProductCount times",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryItem(
    icon: String,
    label: String,
    value: String,
    modifier: Modifier = Modifier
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
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MonthHeaderCard(
    monthYear: String,
    orderCount: Int,
    totalRevenue: Double,
    modifier: Modifier = Modifier
) {
    val monthIcon = when {
        monthYear.contains("January") -> "❄️"
        monthYear.contains("February") -> "💝"
        monthYear.contains("March") -> "🌸"
        monthYear.contains("April") -> "🌷"
        monthYear.contains("May") -> "🌺"
        monthYear.contains("June") -> "☀️"
        monthYear.contains("July") -> "🏖️"
        monthYear.contains("August") -> "🌻"
        monthYear.contains("September") -> "🍂"
        monthYear.contains("October") -> "🎃"
        monthYear.contains("November") -> "🦃"
        monthYear.contains("December") -> "🎄"
        else -> "📅"
    }
    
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
                    monthIcon,
                    style = MaterialTheme.typography.headlineLarge
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        monthYear,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        "$orderCount orders • Avg ₹${String.format("%.0f", if (orderCount > 0) totalRevenue / orderCount else 0)} per order",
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
                    "₹${String.format("%.0f", totalRevenue)}",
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
private fun ChatMessageBubble(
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
private fun OrderItem(
    order: Order,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Product Icon based on product name (simplified for 3 items)
            val productIcon = when {
                order.productName.contains("Chai", ignoreCase = true) -> "☕"
                order.productName.contains("Samosa", ignoreCase = true) -> "�"
                order.productName.contains("Burger", ignoreCase = true) -> "�"
                else -> "🍽️"
            }
            
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    productIcon,
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = order.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "×${order.quantity}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(8.dp))
                    
                    Text(
                        text = formatTime(order.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                order.price?.let { price ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "₹${String.format("%.0f", price)}",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                
                Text(
                    text = formatDateShort(order.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatTime(timestamp: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}

private fun formatDateShort(timestamp: Long): String {
    val formatter = SimpleDateFormat("MMM dd", Locale.getDefault())
    return formatter.format(Date(timestamp))
}

private fun formatDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
