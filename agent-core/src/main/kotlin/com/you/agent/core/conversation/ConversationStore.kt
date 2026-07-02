package com.you.agent.core.conversation

import com.you.agent.core.chat.Message

/**
 * 会话记忆存储:按 sessionId 存取对话历史。
 * Phase 1 用 InMemoryConversationStore(Map);M5 提供持久化实现(Room/DataStore)。
 */
interface ConversationStore {
    /** 加载指定会话的历史消息(不含 system,system 由 persona 每轮重新注入)。 */
    suspend fun load(sessionId: String): List<Message>

    /** 追加本轮新增消息到指定会话。 */
    suspend fun append(sessionId: String, messages: List<Message>)

    /** 清空指定会话历史。 */
    suspend fun clear(sessionId: String)
}
