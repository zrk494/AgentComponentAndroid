package com.you.agent.rag

import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class KnowledgeIngestorTest {
    @Test
    fun `ingest splits text and stores segments`() = runTest {
        val store = InMemoryEmbeddingStore<dev.langchain4j.data.segment.TextSegment>()
        val model = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(model, store, chunkSize = 20)

        ingestor.ingest("ABCDEFGHIJKLMNOPQRSTUVWXYZ", source = "doc1")

        // chunkSize=20 应把 26 字符切成至少 2 段
        // InMemoryEmbeddingStore 没有公开 size(),用检索验证:retrieve 任意文本应能命中
        // 这里用 store.search 间接验证有数据
        val emb = model.embed("ABC").content()
        val req = dev.langchain4j.store.embedding.EmbeddingSearchRequest.builder()
            .queryEmbedding(emb).maxResults(10).build()
        val result = store.search(req)
        assertTrue(result.matches().isNotEmpty())
    }

    @Test
    fun `ingest multiple texts all retrievable`() = runTest {
        val store = InMemoryEmbeddingStore<dev.langchain4j.data.segment.TextSegment>()
        val model = FakeEmbeddingModel()
        val ingestor = KnowledgeIngestor(model, store, chunkSize = 100)

        ingestor.ingest("Beijing is the capital of China", source = "geo")
        ingestor.ingest("Python is a programming language", source = "tech")

        val emb = model.embed("Beijing capital").content()
        val req = dev.langchain4j.store.embedding.EmbeddingSearchRequest.builder()
            .queryEmbedding(emb).maxResults(10).build()
        val result = store.search(req)
        assertEquals(2, result.matches().size)
    }
}
