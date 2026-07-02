package com.you.agent.memory

import com.you.agent.core.chat.Message
import com.you.agent.core.conversation.ConversationStore
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * 持久化 ConversationStore:每会话存 `<baseDir>/sessions/<sessionId>.json`。
 * append = load 现有 + 追加 + 原子写回(临时文件 → rename)。
 * 完整保留 toolCalls/toolCallId(支持 ReAct 多轮恢复)。
 * 非线程安全(单测足够,生产并发留宿主加锁)。
 *
 * @param baseDir 持久化根目录
 */
class FileConversationStore(
    private val baseDir: Path,
) : ConversationStore {
    private val json = Json { prettyPrint = true }
    private val serializer = ListSerializer(MessageJson.serializer())
    private val dir: Path = baseDir.resolve("sessions")

    override suspend fun load(sessionId: String): List<Message> {
        val file = dir.resolve("$sessionId.json")
        if (!Files.exists(file)) return emptyList()
        val text = Files.readString(file)
        val jsonList = json.decodeFromString(serializer, text)
        return jsonList.map { it.toMessage() }
    }

    override suspend fun append(sessionId: String, messages: List<Message>) {
        Files.createDirectories(dir)
        val existing = load(sessionId).toMutableList()
        existing.addAll(messages)
        val jsonList = existing.map { it.toJson() }
        val text = json.encodeToString(serializer, jsonList)
        // 原子写:先写临时文件再替换,防写一半崩溃
        val target = dir.resolve("$sessionId.json")
        val tmp = dir.resolve("$sessionId.json.tmp")
        Files.writeString(tmp, text)
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    override suspend fun clear(sessionId: String) {
        val file = dir.resolve("$sessionId.json")
        Files.deleteIfExists(file)
    }
}
