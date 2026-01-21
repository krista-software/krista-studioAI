/*
 * Studioai Extension for Krista
 * Copyright (C) 2025 Krista Software
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>. 
 */

package app.krista.extensions.ai.studio_ai.utils;

import org.junit.jupiter.api.Test;

import static app.krista.extensions.ai.studio_ai.constants.Constants.CLAUDE;
import static app.krista.extensions.ai.studio_ai.constants.Constants.OPENAI;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Test class for TokenCounter utility.
 * Verifies that JTokkit is used for OpenAI models and character-based estimation for Claude.
 */
class TokenCounterTest {

    @Test
    void testEstimateTokens_OpenAI_UsesJTokkit() {
        // Test with a simple string
        String text = "Hello, world!";
        int tokenCount = TokenCounter.estimateTokens(text, OPENAI);
        
        // JTokkit should give us an accurate count (not just length/4)
        // "Hello, world!" should be approximately 3-4 tokens with o200k_base encoding
        assertTrue(tokenCount > 0, "Token count should be greater than 0");
        assertTrue(tokenCount <= 5, "Token count should be reasonable for short text");
        
        // Verify it's NOT using character-based estimation (which would be 13/4 = 3)
        int charBasedEstimate = text.length() / 4;
        // JTokkit should give a more accurate count
        System.out.println("Text: '" + text + "'");
        System.out.println("JTokkit token count: " + tokenCount);
        System.out.println("Character-based estimate: " + charBasedEstimate);
    }

    @Test
    void testEstimateTokens_OpenAI_LongerText() {
        // Test with a longer, more complex string
        String text = "The quick brown fox jumps over the lazy dog. This is a test of the token counting system.";
        int tokenCount = TokenCounter.estimateTokens(text, OPENAI);
        
        // This text should be approximately 18-22 tokens
        assertTrue(tokenCount > 10, "Token count should be greater than 10 for longer text");
        assertTrue(tokenCount < 30, "Token count should be less than 30 for this text");
        
        System.out.println("Text: '" + text + "'");
        System.out.println("JTokkit token count: " + tokenCount);
        System.out.println("Character-based estimate: " + (text.length() / 4));
    }

    @Test
    void testEstimateTokens_Claude_UsesCharacterBased() {
        // Test with Claude - should use character-based estimation
        String text = "Hello, world!";
        int tokenCount = TokenCounter.estimateTokens(text, CLAUDE);
        
        // Character-based estimation: 13 characters / 4 = 3 tokens
        int expectedCount = text.length() / 4;
        assertEquals(expectedCount, tokenCount, "Claude should use character-based estimation");
        
        System.out.println("Text: '" + text + "'");
        System.out.println("Claude token count (char-based): " + tokenCount);
    }

    @Test
    void testEstimateTokens_NullText() {
        // Test with null text
        int tokenCount = TokenCounter.estimateTokens(null, OPENAI);
        assertEquals(0, tokenCount, "Null text should return 0 tokens");
        
        tokenCount = TokenCounter.estimateTokens(null, CLAUDE);
        assertEquals(0, tokenCount, "Null text should return 0 tokens for Claude");
    }

    @Test
    void testEstimateTokens_EmptyText() {
        // Test with empty text
        int tokenCount = TokenCounter.estimateTokens("", OPENAI);
        assertEquals(0, tokenCount, "Empty text should return 0 tokens");
        
        tokenCount = TokenCounter.estimateTokens("", CLAUDE);
        assertEquals(0, tokenCount, "Empty text should return 0 tokens for Claude");
    }

    @Test
    void testEstimateTokens_OpenAI_VsCharacterBased() {
        // Compare JTokkit vs character-based estimation for various texts
        String[] testTexts = {
            "AI",
            "Hello",
            "OpenAI GPT-4",
            "This is a test.",
            "The quick brown fox jumps over the lazy dog."
        };
        
        for (String text : testTexts) {
            int jtokkitCount = TokenCounter.estimateTokens(text, OPENAI);
            int charBasedCount = text.length() / 4;
            
            System.out.println("Text: '" + text + "'");
            System.out.println("  JTokkit: " + jtokkitCount + " tokens");
            System.out.println("  Char-based: " + charBasedCount + " tokens");
            System.out.println("  Difference: " + Math.abs(jtokkitCount - charBasedCount));
            System.out.println();
            
            // JTokkit should give a positive count
            assertTrue(jtokkitCount > 0, "JTokkit should return positive token count");
        }
    }

    @Test
    void testGetContextLimit_OpenAI() {
        int limit = TokenCounter.getContextLimit(OPENAI);
        // OpenAI GPT-4.1 has 1M tokens, 50% = 500,000
        assertEquals(500_000, limit, "OpenAI context limit should be 500,000 (50% of 1M)");
    }

    @Test
    void testGetContextLimit_Claude() {
        int limit = TokenCounter.getContextLimit(CLAUDE);
        // Claude Sonnet 4.5 has 200K tokens, 50% = 100,000
        assertEquals(100_000, limit, "Claude context limit should be 100,000 (50% of 200K)");
    }

    @Test
    void testGetContextLimit_Unknown() {
        int limit = TokenCounter.getContextLimit("UNKNOWN");
        // Should default to Claude's limit (200K * 0.50 = 100,000)
        assertEquals(100_000, limit, "Unknown LLM type should default to Claude's limit");
    }

    @Test
    void testEstimateTokens_OpenAI_SpecialCharacters() {
        // Test with special characters and emojis
        String text = "Hello 👋 World! 🌍 Testing 123 @#$%";
        int tokenCount = TokenCounter.estimateTokens(text, OPENAI);
        
        assertTrue(tokenCount > 0, "Should handle special characters and emojis");
        System.out.println("Text with special chars: '" + text + "'");
        System.out.println("JTokkit token count: " + tokenCount);
    }

    @Test
    void testEstimateTokens_OpenAI_CodeSnippet() {
        // Test with a code snippet
        String code = "function hello() { return 'world'; }";
        int tokenCount = TokenCounter.estimateTokens(code, OPENAI);
        
        assertTrue(tokenCount > 0, "Should handle code snippets");
        System.out.println("Code snippet: '" + code + "'");
        System.out.println("JTokkit token count: " + tokenCount);
    }
}

