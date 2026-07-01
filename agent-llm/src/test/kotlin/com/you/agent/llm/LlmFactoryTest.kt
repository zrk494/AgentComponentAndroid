package com.you.agent.llm

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class LlmFactoryTest {
    @Test
    fun `deepseek defaults`() {
        val p = LlmFactory.from(UserLlmConfig(providerId = "deepseek", apiKey = "k"))
        assertEquals("deepseek-chat", p.modelId)
    }

    @Test
    fun `qwen defaults`() {
        assertEquals("qwen-plus", LlmFactory.from(UserLlmConfig("qwen", "k")).modelId)
    }

    @Test
    fun `glm defaults`() {
        assertEquals("glm-4", LlmFactory.from(UserLlmConfig("glm", "k")).modelId)
    }

    @Test
    fun `moonshot defaults`() {
        assertEquals("moonshot-v1-8k", LlmFactory.from(UserLlmConfig("moonshot", "k")).modelId)
    }

    @Test
    fun `custom model override`() {
        val p = LlmFactory.from(UserLlmConfig("deepseek", "k", model = "deepseek-reasoner"))
        assertEquals("deepseek-reasoner", p.modelId)
    }

    @Test
    fun `custom provider requires baseUrl`() {
        assertThrows(IllegalStateException::class.java) {
            LlmFactory.from(UserLlmConfig("custom", "k"))
        }
    }

    @Test
    fun `custom provider requires model`() {
        assertThrows(IllegalStateException::class.java) {
            LlmFactory.from(UserLlmConfig("custom", "k", baseUrl = "https://x/v1"))
        }
    }

    @Test
    fun `unknown provider throws`() {
        assertThrows(IllegalStateException::class.java) {
            LlmFactory.from(UserLlmConfig("nope", "k"))
        }
    }
}
