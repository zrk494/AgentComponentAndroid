package com.you.agent.tools

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BuiltinToolsTest {
    @Test
    fun `getCurrentTime tool shape`() {
        val tool = getCurrentTime()
        assertEquals("get_current_time", tool.name)
        assertTrue(tool.parametersJsonSchema.contains("city"))
    }

    @Test
    fun `getCurrentTime handler returns json with city`() = runTest {
        val tool = getCurrentTime()
        val out = tool.handler(mapOf("city" to "Beijing"))
        assertTrue(out.contains("Beijing"))
        assertTrue(out.contains("time"))
    }

    @Test
    fun `tool factory builds from schema block`() {
        val t = tool(
            name = "echo",
            description = "回显",
            schema = { prop("text", "string", "文本", required = true) },
        ) { args -> args["text"].toString() }
        assertEquals("echo", t.name)
        assertTrue(t.parametersJsonSchema.contains("text"))
    }
}
