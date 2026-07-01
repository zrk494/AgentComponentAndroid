package com.you.agent.llm

import com.you.agent.core.llm.LlmProvider
import com.you.agent.llm.internal.OpenAiCompatibleProvider

object LlmFactory {
    fun from(config: UserLlmConfig): LlmProvider = when (config.providerId) {
        "deepseek" -> OpenAiCompatibleProvider(
            config.baseUrl ?: "https://api.deepseek.com/v1",
            config.apiKey, config.model ?: "deepseek-chat")
        "qwen" -> OpenAiCompatibleProvider(
            config.baseUrl ?: "https://dashscope.aliyuncs.com/compatible-mode/v1",
            config.apiKey, config.model ?: "qwen-plus")
        "glm" -> OpenAiCompatibleProvider(
            config.baseUrl ?: "https://open.bigmodel.cn/api/paas/v4",
            config.apiKey, config.model ?: "glm-4")
        "moonshot" -> OpenAiCompatibleProvider(
            config.baseUrl ?: "https://api.moonshot.cn/v1",
            config.apiKey, config.model ?: "moonshot-v1-8k")
        "custom" -> OpenAiCompatibleProvider(
            checkNotNull(config.baseUrl) { "custom provider 必须提供 baseUrl" },
            config.apiKey,
            checkNotNull(config.model) { "custom provider 必须提供 model" })
        else -> error("未知 providerId: ${config.providerId}")
    }
}
