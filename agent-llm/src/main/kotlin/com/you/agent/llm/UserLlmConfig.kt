package com.you.agent.llm

/** 用户自定义 LLM 配置(BYO Key)。宿主可暴露给最终用户填写,Phase 2 接入运行时切换。 */
data class UserLlmConfig(
    val providerId: String,           // "deepseek" / "qwen" / "glm" / "moonshot" / "custom"
    val apiKey: String,               // 用户自有 key
    val baseUrl: String? = null,      // custom 模式必填;预设模式可覆盖默认 baseUrl
    val model: String? = null,        // 可选,覆盖默认模型名
    val temperature: Double? = null,
    val maxTokens: Int? = null,
)
