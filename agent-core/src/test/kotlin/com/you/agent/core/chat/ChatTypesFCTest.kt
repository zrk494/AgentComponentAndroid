package com.you.agent.core.chat

import com.you.agent.core.chat.Message.Role
import com.you.agent.core.tools.MapToolRegistry
import com.you.agent.core.tools.Tool
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatTypesFCTest {
    @Test
    fun `message carries tool calls and tool call id`() {
        val tc = ToolCall(id = "call_1", name = "get_time", args = mapOf("city" to "Beijing"))
        val assistant = Message(Role.ASSISTANT, content = "", toolCalls = listOf(tc))
        assertEquals(Role.ASSISTANT, assistant.role)
        assertEquals(1, assistant.toolCalls!!.size)
        assertEquals("call_1", assistant.toolCalls!![0].id)

        val toolMsg = Message(Role.TOOL, content = "result", toolCallId = "call_1")
        assertEquals("call_1", toolMsg.toolCallId)
        assertNull(toolMsg.toolCalls)
    }

    @Test
    fun `chat request carries tools`() {
        val decl = Tool(name = "get_time", description = "d", parametersJsonSchema = "{}") { "{}" }.toDeclaration()
        val req = ChatRequest(
            model = "m",
            messages = listOf(Message.user("hi")),
            tools = listOf(decl),
        )
        assertEquals(1, req.tools!!.size)
        assertEquals("get_time", req.tools!![0].name)
        assertEquals("{}", req.tools!![0].parametersJsonSchema)
    }

    @Test
    fun `chat response carries tool calls`() {
        val tc = ToolCall(id = "c1", name = "get_time", args = mapOf("city" to "Shanghai"))
        val resp = ChatResponse(content = "", model = "m", finishReason = "tool_calls", toolCalls = listOf(tc))
        assertEquals("tool_calls", resp.finishReason)
        assertEquals(1, resp.toolCalls!!.size)
        assertEquals("get_time", resp.toolCalls!![0].name)
        assertEquals("Shanghai", resp.toolCalls!![0].args["city"])
    }

    @Test
    fun `tool declaration strips handler`() {
        val tool = Tool(name = "t", description = "desc", parametersJsonSchema = "{\"type\":\"object\"}") { "ok" }
        val decl = tool.toDeclaration()
        assertEquals("t", decl.name)
        assertEquals("desc", decl.description)
        assertEquals("{\"type\":\"object\"}", decl.parametersJsonSchema)
    }

    @Test
    fun `map tool registry get and all`() {
        val reg = MapToolRegistry()
        val tool = Tool("t", "d", "{}") { "x" }
        reg.register(tool)
        assertTrue(reg.get("t") === tool)
        assertEquals(1, reg.all().size)
        assertNull(reg.get("missing"))
    }
}
