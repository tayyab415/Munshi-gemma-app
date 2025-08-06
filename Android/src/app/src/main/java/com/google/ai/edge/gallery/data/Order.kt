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

package com.google.ai.edge.gallery.data

import java.util.UUID

/**
 * Data class representing an order entry from voice input.
 */
data class Order(
  val id: String = UUID.randomUUID().toString(),
  val productName: String,
  val quantity: Int,
  val price: Double? = null,
  val createdAt: Long = System.currentTimeMillis()
)

/**
 * Data class for order recognition result from voice processing.
 */
data class OrderRecognitionResult(
  val success: Boolean,
  val productName: String? = null,
  val quantity: Int? = null,
  val price: Double? = null,
  val error: String? = null
)
