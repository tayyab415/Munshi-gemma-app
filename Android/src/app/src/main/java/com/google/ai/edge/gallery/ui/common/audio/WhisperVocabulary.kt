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

package com.google.ai.edge.gallery.ui.common.audio

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Whisper vocabulary manager for token-to-text conversion
 */
class WhisperVocabulary(private val context: Context) {
    
    companion object {
        private const val TAG = "WhisperVocabulary"
        
        // Common Whisper special tokens
        const val START_OF_TRANSCRIPT = 50258
        const val END_OF_TRANSCRIPT = 50257
        const val START_OF_PREV = 50361
        const val END_OF_PREV = 50362
        const val LANGUAGE_EN = 50259
        const val TRANSLATE = 50358
        const val TRANSCRIBE = 50359
        const val TIMESTAMP_BEGIN = 50363
        const val NO_TIMESTAMPS = 50363
    }
    
    private var vocabulary: Map<Int, String> = emptyMap()
    private var reverseVocabulary: Map<String, Int> = emptyMap()
    private var isLoaded = false
    
    /**
     * Initialize vocabulary from assets or create a basic one
     */
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        return@withContext initializeSync()
    }
    
    /**
     * Synchronous initialization for non-suspend contexts
     */
    fun initializeSync(): Boolean {
        return try {
            Log.d(TAG, "Initializing Whisper vocabulary...")
            
            // Try to load vocabulary from assets
            var vocabLoaded = false
            try {
                val vocabStream = context.assets.open("vocab.json")
                val vocabJson = vocabStream.bufferedReader().use { it.readText() }
                vocabStream.close()
                
                vocabulary = parseVocabularyJson(vocabJson)
                reverseVocabulary = vocabulary.entries.associate { it.value to it.key }
                vocabLoaded = true
                Log.d(TAG, "Loaded vocabulary from assets: ${vocabulary.size} tokens")
                
            } catch (e: Exception) {
                Log.w(TAG, "Could not load vocabulary from assets, creating basic vocabulary", e)
                vocabulary = createBasicVocabulary()
                reverseVocabulary = vocabulary.entries.associate { it.value to it.key }
                vocabLoaded = true
                Log.d(TAG, "Created basic vocabulary: ${vocabulary.size} tokens")
            }
            
            isLoaded = vocabLoaded
            vocabLoaded
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize vocabulary", e)
            false
        }
    }
    
    /**
     * Parse vocabulary JSON file
     */
    private fun parseVocabularyJson(jsonContent: String): Map<Int, String> {
        val vocab = mutableMapOf<Int, String>()
        try {
            val jsonObject = JSONObject(jsonContent)
            val keys = jsonObject.keys()
            
            while (keys.hasNext()) {
                val token = keys.next()
                val tokenId = jsonObject.getInt(token)
                vocab[tokenId] = token
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing vocabulary JSON", e)
        }
        return vocab
    }
    
    /**
     * Create basic vocabulary for common food ordering terms
     */
    private fun createBasicVocabulary(): Map<Int, String> {
        val basicVocab = mutableMapOf<Int, String>()
        
        // Special tokens
        basicVocab[START_OF_TRANSCRIPT] = "<|startofprev|>"
        basicVocab[END_OF_TRANSCRIPT] = "<|endoftext|>"
        basicVocab[LANGUAGE_EN] = "<|en|>"
        basicVocab[TRANSCRIBE] = "<|transcribe|>"
        basicVocab[NO_TIMESTAMPS] = "<|notimestamps|>"
        
        // Common words for food ordering - optimized for quantity-product pattern
        val commonWords = listOf(
            // Numbers and quantities
            "1", "2", "3", "4", "5", "6", "7", "8", "9", "10",
            "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "half", "quarter", "dozen", "pair", "piece", "pieces",
            
            // Food items (singular forms to match quantity pattern)
            "samosa", "burger", "dosa", "idli", "vada", "tea", "coffee", "paratha", "roti", "naan",
            "biryani", "rice", "dal", "chole", "rajma", "paneer", "chicken", "mutton", "fish",
            "pizza", "sandwich", "pakora", "bhature", "lassi", "juice", "water", "upma",
            "uttapam", "poori", "chapati", "bhel", "puri", "roll", "cutlet", "vadapav",
            
            // Common connectors and phrases
            "please", "thank", "you", "want", "like", "get", "give", "can", "have",
            "I", "me", "my", "the", "a", "an", "and", "with", "without",
            
            // Action words
            "order", "take", "bring", "make", "serve", "pack", "go"
        )
        
        commonWords.forEachIndexed { index, word ->
            basicVocab[1000 + index] = word
        }
        
        return basicVocab
    }
    
    /**
     * Convert token IDs to text
     */
    fun decodeTokens(tokenIds: IntArray): String {
        if (!isLoaded) {
            Log.w(TAG, "Vocabulary not loaded")
            return "Vocabulary not initialized"
        }
        
        val tokens = mutableListOf<String>()
        var skipSpecial = false
        
        for (tokenId in tokenIds) {
            val token = vocabulary[tokenId]
            when {
                token == null -> {
                    Log.w(TAG, "Unknown token ID: $tokenId")
                    continue
                }
                token.startsWith("<|") && token.endsWith("|>") -> {
                    // Handle special tokens
                    when (tokenId) {
                        START_OF_TRANSCRIPT, LANGUAGE_EN, TRANSCRIBE, NO_TIMESTAMPS -> {
                            skipSpecial = true
                            continue
                        }
                        END_OF_TRANSCRIPT -> break
                        else -> continue
                    }
                }
                skipSpecial && tokenId < 1000 -> continue // Skip other special tokens
                else -> {
                    skipSpecial = false
                    tokens.add(token)
                }
            }
        }
        
        return tokens.joinToString(" ").trim()
    }
    
    /**
     * Convert text to token IDs (for testing purposes)
     */
    fun encodeText(text: String): IntArray {
        if (!isLoaded) return intArrayOf()
        
        val words = text.lowercase().split("\\s+".toRegex())
        val tokenIds = mutableListOf<Int>()
        
        // Add start tokens
        tokenIds.add(START_OF_TRANSCRIPT)
        tokenIds.add(LANGUAGE_EN)
        tokenIds.add(TRANSCRIBE)
        tokenIds.add(NO_TIMESTAMPS)
        
        for (word in words) {
            val tokenId = reverseVocabulary[word]
            if (tokenId != null) {
                tokenIds.add(tokenId)
            } else {
                Log.d(TAG, "Unknown word: $word")
            }
        }
        
        tokenIds.add(END_OF_TRANSCRIPT)
        return tokenIds.toIntArray()
    }
    
    /**
     * Check if vocabulary is loaded
     */
    fun isInitialized(): Boolean = isLoaded
    
    /**
     * Get vocabulary size
     */
    fun getVocabularySize(): Int = vocabulary.size
}
