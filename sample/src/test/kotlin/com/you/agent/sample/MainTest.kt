package com.you.agent.sample

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MainTest {
    @Test
    fun `runDemo produces answer and tool events`() = runTest {
        val output = runDemo()
        // 至少含一个 Answer
        assertTrue(output.any { it.contains("Answer") })
        // 含工具调用(ReAct 闭环)
        assertTrue(output.any { it.contains("ToolCall") })
        assertTrue(output.any { it.contains("ToolResult") })
        // 含 reconfigure 切换提示
        assertTrue(output.any { it.contains("reconfigure") || it.contains("Reconfigure") })
        // 含多轮(第二轮历史)
        assertTrue(output.any { it.contains("round 2") || it.contains("Round 2") || it.contains("历史") })
    }

    @Test
    fun `runDemo is non-empty`() = runTest {
        val output = runDemo()
        assertTrue(output.isNotEmpty())
    }
}
