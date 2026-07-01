package com.you.agent.llm

import com.you.agent.core.llm.LlmProvider
import com.you.agent.llm.internal.OpenAiCompatibleProvider

object Providers {
    fun deepSeek(key: String): LlmProvider =
        OpenAiCompatibleProvider("https://api.deepseek.com/v1", key, "deepseek-chat")
    fun qwen(key: String): LlmProvider =
        OpenAiCompatibleProvider("https://dashscope.aliyuncs.com/compatible-mode/v1", key, "qwen-plus")
    fun glm(key: String): LlmProvider =
        OpenAiCompatibleProvider("https://open.bigmodel.cn/api/paas/v4", key, "glm-4")
    fun moonshot(key: String): LlmProvider =
        OpenAiCompatibleProvider("https://api.moonshot.cn/v1", key, "moonshot-v1-8k")
    fun custom(baseUrl: String, key: String, model: String): LlmProvider =
        OpenAiCompatibleProvider(baseUrl, key, model)
}
