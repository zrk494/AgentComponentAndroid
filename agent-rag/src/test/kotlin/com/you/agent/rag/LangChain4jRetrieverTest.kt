package com.you.agent.rag

import com.you.agent.core.persona.Persona
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LangChain4jRetrieverTest {
    private val persona = Persona("p", "P", "sys")

    @Test
    fun `retrieve returns relevant chunks after ingest`() = runTest {
        val store = InMemoryEmbeddingStore<TextSegment>()
        val model = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(model, store, chunkSize = 100)
        ingestor.ingest("Beijing is the capital of China", source = "geo")
        ingestor.ingest("Python is a programming language", source = "tech")

        val retriever = LangChain4jRetriever(model, store, topK = 2)
        val chunks = retriever.retrieve("What is the capital?", persona)

        assertEquals(2, chunks.size)
        // Beijing 段应排第一(与 capital query 更相关)
        assertTrue(chunks[0].text.contains("Beijing"))
        assertEquals("geo", chunks[0].source)
        assertTrue(chunks[0].score != null)
    }

    @Test
    fun `retrieve empty store returns empty list`() = runTest {
        val store = InMemoryEmbeddingStore<TextSegment>()
        val model = FakeEmbeddingModel()
        val retriever = LangChain4jRetriever(model, store, topK = 4)
        val chunks = retriever.retrieve("anything", persona)
        assertTrue(chunks.isEmpty())
    }

    @Test
    fun `retrieve respects topK limit`() = runTest {
        val store = InMemoryEmbeddingStore<TextSegment>()
        val model = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(model, store, chunkSize = 100)
        ingestor.ingest("doc about cats", source = "a")
        ingestor.ingest("doc about dogs", source = "b")
        ingestor.ingest("doc about birds", source = "c")

        val retriever = LangChain4jRetriever(model, store, topK = 2)
        val chunks = retriever.retrieve("animals", persona)
        assertEquals(2, chunks.size)
    }

    @Test
    fun `retrieve topK override via parameter`() = runTest {
        val store = InMemoryEmbeddingStore<TextSegment>()
        val model = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(model, store, chunkSize = 100)
        ingestor.ingest("one", source = "a")
        ingestor.ingest("two", source = "b")
        ingestor.ingest("three", source = "c")

        val retriever = LangChain4jRetriever(model, store, topK = 1)
        val chunks = retriever.retrieve("query", persona, topK = 3)
        assertEquals(3, chunks.size)
    }
}
