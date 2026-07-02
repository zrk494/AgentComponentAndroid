package com.you.agent.memory

import com.you.agent.core.chat.Message
import com.you.agent.core.conversation.ConversationStore

/** Phase 1 内存会话存储:Map<sessionId, MutableList<Message>>。非线程安全(M3 单测足够,M5 持久化时再处理并发)。 */
class InMemoryConversationStore : ConversationStore {
    private val sessions = mutableMapOf<String, MutableList<Message>>()

    override suspend fun load(sessionId: String): List<Message> =
        sessions[sessionId]?.toList() ?: emptyList()

    override suspend fun append(sessionId: String, messages: List<Message>) {
        sessions.getOrPut(sessionId) { mutableListOf() }.addAll(messages)
    }

    override suspend fun clear(sessionId: String) {
        sessions.remove(sessionId)
    }
}
