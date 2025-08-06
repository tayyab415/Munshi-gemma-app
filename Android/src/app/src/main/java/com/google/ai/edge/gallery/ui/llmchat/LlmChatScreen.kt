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

package com.google.ai.edge.gallery.ui.llmchat

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.bundleOf
import com.google.ai.edge.gallery.firebaseAnalytics
import com.google.ai.edge.gallery.ui.common.chat.ChatMessageAudioClip
import com.google.ai.edge.gallery.ui.common.chat.ChatMessageImage
import com.google.ai.edge.gallery.ui.common.chat.ChatMessageText
import com.google.ai.edge.gallery.ui.common.chat.ChatSide
import com.google.ai.edge.gallery.ui.common.chat.ChatView
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel

/** Navigation destination data */
object LlmChatDestination {
  val route = "LlmChatRoute"
}

object LlmAskImageDestination {
  val route = "LlmAskImageRoute"
}

object LlmAskAudioDestination {
  val route = "LlmAskAudioRoute"
}

@Composable
fun LlmChatScreen(
  modelManagerViewModel: ModelManagerViewModel,
  navigateUp: () -> Unit,
  onNavigateToOrderHistory: () -> Unit = {},
  onNavigateToInventory: () -> Unit = {},
  modifier: Modifier = Modifier,
  viewModel: LlmChatViewModel,
) {
  ChatViewWrapper(
    viewModel = viewModel,
    modelManagerViewModel = modelManagerViewModel,
    navigateUp = navigateUp,
    onNavigateToOrderHistory = onNavigateToOrderHistory,
    onNavigateToInventory = onNavigateToInventory,
    modifier = modifier,
  )
}

@Composable
fun LlmAskImageScreen(
  modelManagerViewModel: ModelManagerViewModel,
  navigateUp: () -> Unit,
  onNavigateToOrderHistory: () -> Unit = {},
  onNavigateToInventory: () -> Unit = {},
  modifier: Modifier = Modifier,
  viewModel: LlmAskImageViewModel,
) {
  ChatViewWrapper(
    viewModel = viewModel,
    modelManagerViewModel = modelManagerViewModel,
    navigateUp = navigateUp,
    onNavigateToOrderHistory = onNavigateToOrderHistory,
    onNavigateToInventory = onNavigateToInventory,
    modifier = modifier,
  )
}

@Composable
fun LlmAskAudioScreen(
  modelManagerViewModel: ModelManagerViewModel,
  navigateUp: () -> Unit,
  onNavigateToOrderHistory: () -> Unit = {},
  onNavigateToInventory: () -> Unit = {},
  modifier: Modifier = Modifier,
  viewModel: LlmAskAudioViewModel,
) {
  ChatViewWrapper(
    viewModel = viewModel,
    modelManagerViewModel = modelManagerViewModel,
    navigateUp = navigateUp,
    onNavigateToOrderHistory = onNavigateToOrderHistory,
    onNavigateToInventory = onNavigateToInventory,
    modifier = modifier,
  )
}

@Composable
fun ChatViewWrapper(
  viewModel: LlmChatViewModelBase,
  modelManagerViewModel: ModelManagerViewModel,
  navigateUp: () -> Unit,
  onNavigateToOrderHistory: () -> Unit = {},
  onNavigateToInventory: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  ChatView(
    task = viewModel.task,
    viewModel = viewModel,
    modelManagerViewModel = modelManagerViewModel,
    onSendMessage = { model, messages ->
      for (message in messages) {
        viewModel.addMessage(model = model, message = message)
      }

      var text = ""
      val images: MutableList<Bitmap> = mutableListOf()
      val audioMessages: MutableList<ChatMessageAudioClip> = mutableListOf()
      var chatMessageText: ChatMessageText? = null
      for (message in messages) {
        if (message is ChatMessageText) {
          chatMessageText = message
          text = message.content
          
          // Check if user is asking about order history and provide intelligent response
          if (isOrderHistoryQuestion(text)) {
            // Add a helpful response with navigation guidance and action button
            viewModel.addMessage(
              model = model, 
              message = ChatMessageText(
                content = "I can help you with your order history! You can view all your past orders, track order status, and see order details in the Order History section.\n\n🎯 **Quick Action:** I can take you directly to Order History, or continue our conversation if you have other questions.",
                side = ChatSide.AGENT
              )
            )
            return@ChatView
          }
          
          // Check if user is asking about inventory and provide intelligent response
          if (isInventoryQuestion(text)) {
            // Add a helpful response with navigation guidance and action button
            viewModel.addMessage(
              model = model, 
              message = ChatMessageText(
                content = "I can help you manage your inventory! You can monitor stock levels, track ingredient usage, view low stock alerts, and analyze inventory trends in the Inventory Manager.\n\n📦 **Quick Action:** I can take you directly to Inventory Manager, or continue our conversation if you have other questions.",
                side = ChatSide.AGENT
              )
            )
            return@ChatView
          }
          
          // Check if user wants to navigate to order history
          if (isNavigateToHistoryRequest(text)) {
            viewModel.addMessage(
              model = model,
              message = ChatMessageText(
                content = "Perfect! Taking you to Order History now... 🚀",
                side = ChatSide.AGENT
              )
            )
            // Navigate to order history
            onNavigateToOrderHistory()
            return@ChatView
          }
          
          // Check if user wants to navigate to inventory
          if (isNavigateToInventoryRequest(text)) {
            viewModel.addMessage(
              model = model,
              message = ChatMessageText(
                content = "Perfect! Taking you to Inventory Manager now... 📦",
                side = ChatSide.AGENT
              )
            )
            // Navigate to inventory
            onNavigateToInventory()
            return@ChatView
          }
        } else if (message is ChatMessageImage) {
          images.add(message.bitmap)
        } else if (message is ChatMessageAudioClip) {
          audioMessages.add(message)
        }
      }
      if ((text.isNotEmpty() && chatMessageText != null) || audioMessages.isNotEmpty()) {
        modelManagerViewModel.addTextInputHistory(text)
        viewModel.generateResponse(
          model = model,
          input = text,
          images = images,
          audioMessages = audioMessages,
          onError = {
            viewModel.handleError(
              context = context,
              model = model,
              modelManagerViewModel = modelManagerViewModel,
              triggeredMessage = chatMessageText,
            )
          },
        )

        firebaseAnalytics?.logEvent(
          "generate_action",
          bundleOf("capability_name" to viewModel.task.type.toString(), "model_id" to model.name),
        )
      }
    },
    onRunAgainClicked = { model, message ->
      if (message is ChatMessageText) {
        viewModel.runAgain(
          model = model,
          message = message,
          onError = {
            viewModel.handleError(
              context = context,
              model = model,
              modelManagerViewModel = modelManagerViewModel,
              triggeredMessage = message,
            )
          },
        )
      }
    },
    onBenchmarkClicked = { _, _, _, _ -> },
    onResetSessionClicked = { model -> viewModel.resetSession(model = model) },
    showStopButtonInInputWhenInProgress = true,
    onStopButtonClicked = { model -> viewModel.stopResponse(model = model) },
    navigateUp = navigateUp,
    modifier = modifier,
  )
}

/**
 * Determines if the user's question is related to order history or navigation.
 * This provides fast, targeted responses for order history questions instead of 
 * generating full LLM responses for better user experience and performance.
 */
private fun isOrderHistoryQuestion(text: String): Boolean {
  val lowerText = text.lowercase()
  
  val orderHistoryKeywords = listOf(
    "order history", "past orders", "previous orders", "order list", "order details",
    "my orders", "see orders", "view orders", "check orders", "show orders",
    "order status", "track orders", "order tracking", "order record",
    "purchase history", "buying history", "transaction history",
    "orders i made", "orders i placed", "what i ordered"
  )
  
  val navigationKeywords = listOf(
    "navigate to", "go to", "take me to", "show me", "bring me to",
    "where is", "how to find", "find", "access", "get to",
    "direct me to", "guide me to", "lead me to"
  )
  
  val questionKeywords = listOf(
    "how do i", "how can i", "where can i", "can you", "could you",
    "help me", "show me", "guide me", "tell me", "explain",
    "i want to", "i need to", "i would like to"
  )
  
  val generalOrderKeywords = listOf("order", "orders", "purchase", "buy", "bought")
  val historyKeywords = listOf("history", "past", "previous", "old", "earlier", "before")
  
  // Check for direct order history mentions
  val hasDirectOrderHistoryKeyword = orderHistoryKeywords.any { lowerText.contains(it) }
  
  // Check for navigation + order/history combinations
  val hasNavigationKeyword = navigationKeywords.any { lowerText.contains(it) }
  val hasOrderKeyword = generalOrderKeywords.any { lowerText.contains(it) }
  val hasHistoryKeyword = historyKeywords.any { lowerText.contains(it) }
  
  // Check for question + order history combinations
  val hasQuestionKeyword = questionKeywords.any { lowerText.contains(it) }
  
  return hasDirectOrderHistoryKeyword || 
         (hasNavigationKeyword && (hasOrderKeyword || hasHistoryKeyword)) ||
         (hasQuestionKeyword && hasDirectOrderHistoryKeyword) ||
         (hasQuestionKeyword && hasOrderKeyword && hasHistoryKeyword)
}

/**
 * Detects if the user is making a direct request to navigate to order history.
 * This handles follow-up responses like "yes", "take me there", "go", etc.
 */
private fun isNavigateToHistoryRequest(text: String): Boolean {
  val lowerText = text.lowercase()
  
  val affirmativeKeywords = listOf(
    "yes", "yeah", "yep", "sure", "ok", "okay", "alright",
    "go ahead", "let's go", "take me", "take me there", "go there",
    "navigate", "go", "proceed", "continue", "do it"
  )
  
  val directNavigationKeywords = listOf(
    "take me to order history", "go to order history", "show order history",
    "navigate to order history", "order history please", "yes take me there"
  )
  
  return affirmativeKeywords.any { lowerText.contains(it) } ||
         directNavigationKeywords.any { lowerText.contains(it) }
}

/**
 * Determines if the user's question is related to inventory or stock management.
 * This provides fast, targeted responses for inventory questions instead of 
 * processing them through the AI model.
 */
private fun isInventoryQuestion(text: String): Boolean {
  val lowerText = text.lowercase()
  
  val inventoryKeywords = listOf(
    "inventory", "stock", "supplies", "ingredients", "raw materials",
    "stock level", "low stock", "out of stock", "restock", "shortage",
    "surplus", "waste", "supply chain", "ingredient usage", "depletion",
    "stock alert", "inventory management", "stock tracking", "ingredient tracking"
  )
  
  val inventoryQuestionPatterns = listOf(
    "what", "how much", "how many", "show me", "check", "status",
    "track", "monitor", "manage", "analyze", "report"
  )
  
  return inventoryKeywords.any { lowerText.contains(it) } &&
         inventoryQuestionPatterns.any { lowerText.contains(it) }
}

/**
 * Detects if the user is making a direct request to navigate to inventory manager.
 * This handles follow-up responses like "yes", "take me there", "go", etc.
 */
private fun isNavigateToInventoryRequest(text: String): Boolean {
  val lowerText = text.lowercase()
  
  val affirmativeKeywords = listOf(
    "yes", "yeah", "yep", "sure", "ok", "okay", "alright",
    "go ahead", "let's go", "take me", "take me there", "go there",
    "navigate", "go", "proceed", "continue", "do it"
  )
  
  val directNavigationKeywords = listOf(
    "take me to inventory", "go to inventory", "show inventory",
    "navigate to inventory", "inventory please", "inventory manager",
    "take me to stock", "show stock", "go to stock manager"
  )
  
  return affirmativeKeywords.any { lowerText.contains(it) } ||
         directNavigationKeywords.any { lowerText.contains(it) }
}
