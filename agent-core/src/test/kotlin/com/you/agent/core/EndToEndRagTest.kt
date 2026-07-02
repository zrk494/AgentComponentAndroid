package com.you.agent.core

import com.you.agent.core.persona.Persona
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import com.you.agent.rag.KnowledgeIngestor
import com.you.agent.rag.LangChain4jRetriever
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class EndToEndRagTest {
    @Test
    fun `rag injects knowledge into LLM request end to end`() = runTest {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody(
            """{"model":"deepseek-chat","choices":[{"message":{"role":"assistant","content":"Beijing is the capital"}}]}"""))
        server.start()
        try {
            // 准备 RAG:Fake embedding + InMemory store + ingest 知识
            val store = InMemoryEmbeddingStore<TextSegment>()
            val model = com.you.agent.rag.FakeEmbeddingModel()
            val ingestor = KnowledgeIngestor(model, store, chunkSize = 100)
            ingestor.ingest("Beijing is the capital of China", source = "geo")
            val retriever = LangChain4jRetriever(model, store, topK = 2)

            val provider = LlmFactory.from(UserLlmConfig(
                providerId = "custom",
                apiKey = "key",
                baseUrl = server.url("/v1").toString().trimEnd('/'),
                model = "deepseek-chat",
            ))
            val agent = Agent.builder()
                .llm(provider)
                .persona(Persona("p", "P", "You are a geography assistant."))
                .rag(retriever)
                .build()

            val events = agent.run("What is the capital of China?").toList()
            assertInstanceOf(AgentEvent.Answer::class.java, events.last())
            assertEquals("Beijing is the capital", (events.last() as AgentEvent.Answer).text)

            // 请求体的 system 消息应含检索到的知识
            val body = server.takeRequest().body.readUtf8()
            assertTrue(body.contains("\"role\":\"system\""))
            assertTrue(body.contains("Beijing is the capital of China"))
            assertTrue(body.contains("You are a geography assistant."))
        } finally { server.shutdown() }
    }
}
