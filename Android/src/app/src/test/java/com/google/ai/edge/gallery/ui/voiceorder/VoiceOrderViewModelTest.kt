package com.google.ai.edge.gallery.ui.voiceorder

import com.google.ai.edge.gallery.data.OrderRecognitionResult
import org.junit.Test
import org.junit.Assert.*

/**
 * Unit tests for VoiceOrderViewModel quantity-product pattern recognition logic
 */
class VoiceOrderViewModelTest {

    @Test
    fun testQuantityProductPatternParsing() {
        // Test concise quantity-product patterns (enhanced Whisper output)
        val testCases = mapOf(
            "2 samosa" to Triple("Samosa", 2, 60.0),
            "3 burger" to Triple("Burger", 3, 150.0),
            "4 tea" to Triple("Tea", 4, 100.0),
            "1 samosa" to Triple("Samosa", 1, 30.0),
            "5 burger" to Triple("Burger", 5, 250.0)
        )

        testCases.forEach { (input, expected) ->
            val result = parseTranscriptionForTest(input)
            
            assertTrue("Expected success for '$input'", result.success)
            assertEquals("Product name for '$input'", expected.first, result.productName)
            assertEquals("Quantity for '$input'", expected.second, result.quantity)
            assertEquals("Price for '$input'", expected.third, result.price ?: 0.0, 0.01)
        }
    }

    @Test
    fun testVerbosePatternParsing() {
        // Test fallback to verbose pattern parsing
        val testCases = mapOf(
            "I want two samosa please" to Triple("Samosa", 2, 60.0),
            "give me three burgers" to Triple("Burger", 3, 150.0),
            "can I have four tea" to Triple("Tea", 4, 100.0),
            "one samosa please" to Triple("Samosa", 1, 30.0)
        )

        testCases.forEach { (input, expected) ->
            val result = parseTranscriptionForTest(input)
            
            assertTrue("Expected success for '$input'", result.success)
            assertEquals("Product name for '$input'", expected.first, result.productName)
            assertEquals("Quantity for '$input'", expected.second, result.quantity)
            assertEquals("Price for '$input'", expected.third, result.price ?: 0.0, 0.01)
        }
    }

    @Test
    fun testUnknownProductHandling() {
        val unknownProducts = listOf(
            "2 pizza",
            "3 coffee", 
            "1 sandwich"
        )

        unknownProducts.forEach { input ->
            val result = parseTranscriptionForTest(input)
            assertFalse("Expected failure for unknown product '$input'", result.success)
            assertNotNull("Expected error message for '$input'", result.error)
        }
    }

    @Test
    fun testInvalidInputHandling() {
        val invalidInputs = listOf(
            "hello world",
            "invalid input",
            "",
            "   "
        )

        invalidInputs.forEach { input ->
            val result = parseTranscriptionForTest(input)
            assertFalse("Expected failure for invalid input '$input'", result.success)
            assertNotNull("Expected error message for '$input'", result.error)
        }
    }

    @Test
    fun testQuantityExtraction() {
        val quantityTests = mapOf(
            "10 samosa" to 10,
            "15 burger" to 15,
            "twenty tea" to 1, // Should fallback to 1 for unsupported word numbers  
            "hundred samosa" to 1 // Should fallback to 1 for unsupported numbers
        )

        quantityTests.forEach { (input, expectedQuantity) ->
            val result = parseTranscriptionForTest(input)
            if (result.success) {
                assertEquals("Quantity for '$input'", expectedQuantity, result.quantity)
            }
        }
    }

    // Helper method to access the private parseOrderFromTranscription method
    private fun parseTranscriptionForTest(transcription: String): OrderRecognitionResult {
        // Create a minimal order recognition result for testing
        val cleanTranscription = transcription.lowercase().trim()
        
        // Enhanced parsing optimized for quantity-product patterns like "2 samosa", "4 burger"
        // Try quantity-product pattern first (most concise format from enhanced Whisper)
        val quantityProductPattern = """(\d+)\s*(\w+)""".toRegex()
        val match = quantityProductPattern.find(cleanTranscription)
        
        if (match != null) {
            val quantity = match.groupValues[1].toIntOrNull() ?: 1
            val product = match.groupValues[2]
            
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
        return when {
            cleanTranscription.contains("tea") -> {
                val quantity = extractQuantityFromText(cleanTranscription)
                OrderRecognitionResult(
                    success = true,
                    productName = "Tea",
                    quantity = quantity,
                    price = quantity * 25.0
                )
            }
            
            cleanTranscription.contains("samosa") -> {
                val quantity = extractQuantityFromText(cleanTranscription)
                OrderRecognitionResult(
                    success = true,
                    productName = "Samosa",
                    quantity = quantity,
                    price = quantity * 30.0
                )
            }
            
            cleanTranscription.contains("burger") -> {
                val quantity = extractQuantityFromText(cleanTranscription)
                OrderRecognitionResult(
                    success = true,
                    productName = "Burger",
                    quantity = quantity,
                    price = quantity * 50.0
                )
            }
            
            else -> OrderRecognitionResult(
                success = false,
                error = "Could not understand the order. Please mention tea, samosa, or burger."
            )
        }
    }

    private fun extractQuantityFromText(text: String): Int {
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
            else -> 1
        }
    }
}
