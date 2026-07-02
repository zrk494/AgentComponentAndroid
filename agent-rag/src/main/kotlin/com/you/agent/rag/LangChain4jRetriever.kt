package com.you.agent.rag

import com.you.agent.core.persona.KnowledgeChunk
import com.you.agent.core.persona.KnowledgeRetriever
import com.you.agent.core.persona.Persona
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.model.embedding.EmbeddingModel
import dev.langchain4j.store.embedding.EmbeddingMatch
import dev.langchain4j.store.embedding.EmbeddingSearchRequest
import dev.langchain4j.store.embedding.EmbeddingStore

/**
 * 基于 LangChain4j 的 KnowledgeRetriever 实现。
 * @param embeddingModel 用于把 query 转向量(LangChain4j 同步 API,本 suspend 函数直接调)
 * @param store 向量库(M4 用 InMemoryEmbeddingStore,M5 可换持久化)
 * @param topK 默认检索条数,可被 retrieve 参数覆盖
 */
class LangChain4jRetriever(
    private val embeddingModel: EmbeddingModel,
    private val store: EmbeddingStore<TextSegment>,
    private val topK: Int = 4,
) : KnowledgeRetriever {
    override suspend fun retrieve(query: String, persona: Persona, topK: Int): List<KnowledgeChunk> {
        val effectiveTopK = if (topK > 0) topK else this.topK
        val queryEmbedding = embeddingModel.embed(query).content()
        val request = EmbeddingSearchRequest.builder()
            .queryEmbedding(queryEmbedding)
            .maxResults(effectiveTopK)
            .build()
        val result = store.search(request)
        return result.matches().map { it.toChunk() }
    }

    private fun EmbeddingMatch<TextSegment>.toChunk(): KnowledgeChunk {
        val segment = embedded()
        val source = runCatching {
            segment.metadata().getString("source")
        }.getOrNull() ?: "unknown"
        return KnowledgeChunk(text = segment.text(), source = source, score = score())
    }
}
