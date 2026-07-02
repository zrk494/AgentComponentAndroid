package com.you.agent.core.conversation

import com.you.agent.core.chat.Message

/** agent-core test 内的简单 InMemory 实现(避免 test 依赖 agent-memory 模块)。 */
class InMemoryConversationStoreShim : ConversationStore {
    private val sessions = mutableMapOf<String, MutableList<Message>>()
    override suspend fun load(sessionId: String): List<Message> = sessions[sessionId]?.toList() ?: emptyList()
    override suspend fun append(sessionId: String, messages: List<Message>) {
        sessions.getOrPut(sessionId) { mutableListOf() }.addAll(messages)
    }
    override suspend fun clear(sessionId: String) { sessions.remove(sessionId) }
    fun sessionCount(): Int = sessions.size
}
