package com.you.agent.memory

import com.you.agent.core.chat.Message
import com.you.agent.core.chat.ToolCall
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class FileConversationStoreTest {
    @TempDir
    lateinit var baseDir: Path

    @Test
    fun `append then load roundtrip`() = runTest {
        val store = FileConversationStore(baseDir)
        store.append("s1", listOf(
            Message.user("hello"),
            Message.assistant("hi there"),
        ))

        val loaded = store.load("s1")
        assertEquals(2, loaded.size)
        assertEquals(Message.Role.USER, loaded[0].role)
        assertEquals("hello", loaded[0].content)
        assertEquals(Message.Role.ASSISTANT, loaded[1].role)
        assertEquals("hi there", loaded[1].content)
    }

    @Test
    fun `append preserves toolCalls with typed args`() = runTest {
        val store = FileConversationStore(baseDir)
        val toolCall = ToolCall(id = "c1", name = "search", args = mapOf(
            "query" to "Beijing",
            "limit" to 5,
            "verbose" to true,
        ))
        store.append("s2", listOf(
            Message(Message.Role.ASSISTANT, content = "", toolCalls = listOf(toolCall)),
            Message(Message.Role.TOOL, content = "result", toolCallId = "c1"),
        ))

        val loaded = store.load("s2")
        assertEquals(2, loaded.size)
        val loadedCall = loaded[0].toolCalls!!.first()
        assertEquals("c1", loadedCall.id)
        assertEquals("search", loadedCall.name)
        assertEquals("Beijing", loadedCall.args["query"])
        assertEquals(5, loadedCall.args["limit"])
        assertEquals(true, loadedCall.args["verbose"])
        assertEquals("c1", loaded[1].toolCallId)
        assertEquals("result", loaded[1].content)
    }

    @Test
    fun `load unknown session returns empty`() = runTest {
        val store = FileConversationStore(baseDir)
        assertTrue(store.load("nope").isEmpty())
    }

    @Test
    fun `append accumulates across calls`() = runTest {
        val store = FileConversationStore(baseDir)
        store.append("s3", listOf(Message.user("first")))
        store.append("s3", listOf(Message.assistant("second")))

        val loaded = store.load("s3")
        assertEquals(2, loaded.size)
        assertEquals("first", loaded[0].content)
        assertEquals("second", loaded[1].content)
    }

    @Test
    fun `clear removes session`() = runTest {
        val store = FileConversationStore(baseDir)
        store.append("s4", listOf(Message.user("x")))
        store.clear("s4")

        assertTrue(store.load("s4").isEmpty())
    }

    @Test
    fun `persists across instances`() = runTest {
        val store1 = FileConversationStore(baseDir)
        store1.append("durable", listOf(Message.user("persistent msg")))

        val store2 = FileConversationStore(baseDir)
        val loaded = store2.load("durable")
        assertEquals(1, loaded.size)
        assertEquals("persistent msg", loaded[0].content)
    }
}
