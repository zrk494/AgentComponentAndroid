package com.you.agent.sample

import com.you.agent.core.Agent
import com.you.agent.core.AgentEvent
import com.you.agent.core.builder
import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import com.you.agent.memory.CompositePersonaStore
import com.you.agent.memory.FileConversationStore
import com.you.agent.memory.InMemoryConversationStore
import com.you.agent.memory.PresetPersonaStore
import com.you.agent.memory.WritablePersonaStore
import com.you.agent.core.tools.Tool
import com.you.agent.rag.FakeEmbeddingModel
import com.you.agent.rag.KnowledgeIngestor
import com.you.agent.rag.LangChain4jRetriever
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore
import kotlinx.coroutines.flow.toList
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import java.nio.file.Files

/**
 * sample Demo:演示 Android Agent 组件完整集成(纯 JVM,MockWebServer 模拟国产模型)。
 *
 * 宿主真实集成时:把 MockWebServer 换成真实端点,UserLlmConfig.apiKey 填用户 key,
 * 其余 Agent.builder() 代码零改动。
 *
 * 运行:`gradle :sample:run`
 */
suspend fun runDemo(): List<String> {
    val output = mutableListOf<String>()
    val server = MockWebServer()
    // 第一轮:ReAct 工具调用(assistant 返回 tool_calls)→ 工具执行 → 第二轮 assistant 返回 answer
    server.enqueue(MockResponse().setBody(
        """{"model":"demo-model","choices":[{"message":{"role":"assistant","content":"","tool_calls":[{"id":"c1","type":"function","function":{"name":"echo","arguments":"{\"text\":\"hello\"}"}}]},"finish_reason":"tool_calls"}]}"""))
    server.enqueue(MockResponse().setBody(
        """{"model":"demo-model","choices":[{"message":{"role":"assistant","content":"Echo: hello"},"finish_reason":"stop"}]}"""))
    // reconfigure 后的第二轮对话(新 model):含历史,单轮 answer
    server.enqueue(MockResponse().setBody(
        """{"model":"demo-model-2","choices":[{"message":{"role":"assistant","content":"Round 2 reply with history"},"finish_reason":"stop"}]}"""))
    server.start()
    try {
        val baseUrl = server.url("/v1").toString().trimEnd('/')
        val provider1 = LlmFactory.from(UserLlmConfig(
            providerId = "custom", apiKey = "demo-key", baseUrl = baseUrl, model = "demo-model"))
        val provider2 = LlmFactory.from(UserLlmConfig(
            providerId = "custom", apiKey = "demo-key-2", baseUrl = baseUrl, model = "demo-model-2"))

        // 角色:预设打底 + 自定义扩展
        val tmpDir = Files.createTempDirectory("agent-sample")
        val personaStore = CompositePersonaStore(
            primary = WritablePersonaStore(tmpDir),
            fallback = PresetPersonaStore(),
        )
        val persona = personaStore.load("assistant_v1")

        // 会话记忆
        val conversation = InMemoryConversationStore()

        // 组装 Agent(含工具)
        val agent = Agent.builder()
            .llm(provider1)
            .persona(persona)
            .conversation(conversation)
            .tools {
                +Tool(name = "echo", description = "回显输入文本", parametersJsonSchema = """
                    {"type":"object","properties":{"text":{"type":"string"}},"required":["text"]}
                """.trimIndent()) { args ->
                    "Echo: ${args["text"]}"
                }
            }
            .build()

        output.add("=== Round 1: ReAct 工具调用闭环 ===")
        val events1 = agent.run("请回显 hello", sessionId = "sess").toList()
        events1.forEach { e -> output.add(formatEvent(e)) }

        output.add("=== Reconfigure: 切换到 provider2 (model: demo-model-2) ===")
        agent.reconfigure(provider2)

        output.add("=== Round 2: 多轮对话(含历史)+ 新 provider ===")
        val events2 = agent.run("第二轮问题", sessionId = "sess").toList()
        events2.forEach { e -> output.add(formatEvent(e)) }

        // === RAG: 知识库检索注入 system prompt ===
        output.add("=== RAG: 知识库检索注入 system prompt ===")
        val ragStore = InMemoryEmbeddingStore<TextSegment>()
        val embedModel = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(embedModel, ragStore, chunkSize = 100)
        ingestor.ingest("Beijing is the capital of China", "geo")
        ingestor.ingest("Python is a programming language", "tech")
        val retriever = LangChain4jRetriever(embedModel, ragStore, topK = 2)

        server.enqueue(MockResponse().setBody(
            """{"model":"demo-model-2","choices":[{"message":{"role":"assistant","content":"Beijing is the capital"},"finish_reason":"stop"}]}"""))
        val ragAgent = Agent.builder()
            .llm(provider2)
            .persona(Persona("geo", "地理助手", "You are a geography assistant."))
            .rag(retriever)
            .build()
        val ragEvents = ragAgent.run("What is the capital of China?").toList()
        ragEvents.forEach { e -> output.add(formatEvent(e)) }

        // === Persistence: FileConversationStore 跨实例恢复 ===
        output.add("=== Persistence: FileConversationStore 持久化跨实例恢复 ===")
        val convDir = Files.createTempDirectory("agent-sample-conv")
        val fileConv1 = FileConversationStore(convDir)
        server.enqueue(MockResponse().setBody(
            """{"model":"demo-model-2","choices":[{"message":{"role":"assistant","content":"persisted reply"},"finish_reason":"stop"}]}"""))
        val persistAgent = Agent.builder()
            .llm(provider2)
            .persona(Persona("p", "P", "sys"))
            .conversation(fileConv1)
            .build()
        persistAgent.run("persistent question", sessionId = "psess").toList()
        // 新实例同目录加载,验证持久化
        val fileConv2 = FileConversationStore(convDir)
        val history = fileConv2.load("psess")
        output.add("Persistence: 跨实例恢复历史条数 = ${history.size}")

        output.add("=== Demo 完成 ===")
    } finally {
        server.shutdown()
    }
    return output
}

private fun formatEvent(e: AgentEvent): String = when (e) {
    is AgentEvent.ToolCall -> "ToolCall(name=${e.name}, args=${e.args})"
    is AgentEvent.ToolResult -> "ToolResult(name=${e.name}, output=${e.output})"
    is AgentEvent.Answer -> "Answer: ${e.text}"
    is AgentEvent.Error -> "Error: ${e.cause.message}"
    is AgentEvent.Thought -> "Thought: ${e.text}"
}

fun main() = kotlinx.coroutines.runBlocking {
    runDemo().forEach(::println)
}
