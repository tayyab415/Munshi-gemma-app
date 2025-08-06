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

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "AGSupabaseRepository"

/**
 * Repository for managing orders with Supabase backend.
 * 
 * Currently using mock implementation for demo purposes.
 * To use real Supabase: Replace with your actual Supabase URL and API key
 */
@Singleton
class SupabaseRepository @Inject constructor() {
    // Mock implementation - replace with real Supabase credentials for production
    private val useMockImplementation = true
    private val supabaseUrl = "https://your-project.supabase.co"
    private val supabaseKey = "your-anon-key"
    private val gson = Gson()
    
    // Mock data storage for demo
    private val mockOrders = mutableListOf<Order>()
    
    init {
        // Initialize with some demo data for testing
        if (useMockImplementation) {
            populateDemoData()
        }
    }
    
    private fun populateDemoData() {
        val currentTime = System.currentTimeMillis()
        mockOrders.addAll(listOf(
            Order(
                id = "1", 
                productName = "Tea", 
                quantity = 2, 
                price = 25.0, 
                createdAt = currentTime - 3600000 // 1 hour ago
            ),
            Order(
                id = "2", 
                productName = "Samosa", 
                quantity = 3, 
                price = 30.0, 
                createdAt = currentTime - 7200000 // 2 hours ago
            ),
            Order(
                id = "3", 
                productName = "Burger", 
                quantity = 1, 
                price = 50.0, 
                createdAt = currentTime - 10800000 // 3 hours ago
            )
        ))
    }

    /**
     * Insert a new order into the Supabase orders table.
     */
    suspend fun insertOrder(order: Order): Result<Order> = withContext(Dispatchers.IO) {
        try {
            if (useMockImplementation) {
                // Mock implementation for demo
                val newOrder = order.copy(
                    id = (mockOrders.size + 1).toString(),
                    createdAt = System.currentTimeMillis()
                )
                mockOrders.add(newOrder)
                Log.d(TAG, "Mock: Order inserted successfully: ${newOrder.productName}")
                return@withContext Result.success(newOrder)
            }
            
            // Real Supabase implementation
            val url = URL("$supabaseUrl/rest/v1/orders")
            val connection = url.openConnection() as HttpURLConnection
            
            connection.apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $supabaseKey")
                setRequestProperty("apikey", supabaseKey)
                doOutput = true
            }

            val orderJson = JsonObject().apply {
                addProperty("id", order.id)
                addProperty("product_name", order.productName)
                addProperty("quantity", order.quantity)
                order.price?.let { addProperty("price", it) }
                addProperty("created_at", java.time.Instant.ofEpochMilli(order.createdAt).toString())
            }

            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(orderJson.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_CREATED || responseCode == HttpURLConnection.HTTP_OK) {
                Log.d(TAG, "Order inserted successfully: ${order.productName}")
                Result.success(order)
            } else {
                val errorMessage = connection.errorStream?.bufferedReader()?.readText() 
                    ?: "HTTP Error: $responseCode"
                Log.e(TAG, "Failed to insert order: $errorMessage")
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error inserting order", e)
            Result.failure(e)
        }
    }

    /**
     * Fetch all orders from the Supabase orders table.
     */
    suspend fun fetchOrders(): Result<List<Order>> = withContext(Dispatchers.IO) {
        try {
            if (useMockImplementation) {
                // Mock implementation for demo - return orders in reverse chronological order
                val sortedOrders = mockOrders.sortedByDescending { it.createdAt }
                Log.d(TAG, "Mock: Fetched ${sortedOrders.size} orders")
                return@withContext Result.success(sortedOrders)
            }
            
            // Real Supabase implementation
            val url = URL("$supabaseUrl/rest/v1/orders?select=*&order=created_at.desc")
            val connection = url.openConnection() as HttpURLConnection
            
            connection.apply {
                requestMethod = "GET"
                setRequestProperty("Authorization", "Bearer $supabaseKey")
                setRequestProperty("apikey", supabaseKey)
            }

            val responseCode = connection.responseCode
            if (responseCode == HttpURLConnection.HTTP_OK) {
                val response = connection.inputStream.bufferedReader().readText()
                val ordersJson = gson.fromJson(response, Array<JsonObject>::class.java)
                
                val orders = ordersJson.map { orderJson ->
                    Order(
                        id = orderJson.get("id").asString,
                        productName = orderJson.get("product_name").asString,
                        quantity = orderJson.get("quantity").asInt,
                        price = orderJson.get("price")?.takeIf { !it.isJsonNull }?.asDouble,
                        createdAt = java.time.Instant.parse(orderJson.get("created_at").asString).toEpochMilli()
                    )
                }
                
                Log.d(TAG, "Fetched ${orders.size} orders")
                Result.success(orders)
            } else {
                val errorMessage = connection.errorStream?.bufferedReader()?.readText() 
                    ?: "HTTP Error: $responseCode"
                Log.e(TAG, "Failed to fetch orders: $errorMessage")
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching orders", e)
            Result.failure(e)
        }
    }
}
