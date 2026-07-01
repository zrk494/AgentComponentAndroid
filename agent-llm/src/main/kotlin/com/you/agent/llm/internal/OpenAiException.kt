package com.you.agent.llm.internal

class OpenAiException(val statusCode: Int, override val message: String) : RuntimeException(message)
