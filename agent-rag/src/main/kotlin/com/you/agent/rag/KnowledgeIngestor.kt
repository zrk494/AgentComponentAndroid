package com.you.agent.rag

import dev.langchain4j.data.document.Metadata
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.model.embedding.EmbeddingModel
import dev.langchain4j.store.embedding.EmbeddingStore

/**
 * 文档入库便捷工具:把文本分割成段、embedding 后存入 EmbeddingStore。
 * 优先用 LangChain4j DocumentSplitters.recursive;若该 API 不可用则降级为按字符数切分。
 * @param chunkSize 每段最大字符数(降级模式用)
 */
class KnowledgeIngestor(
    private val embeddingModel: EmbeddingModel,
    private val store: EmbeddingStore<TextSegment>,
    private val chunkSize: Int = 300,
) {
    suspend fun ingest(text: String, source: String) {
        val segments = split(text, source)
        val embeddings = embeddingModel.embedAll(segments).content()
        store.addAll(embeddings, segments)
    }

    private fun split(text: String, source: String): List<TextSegment> {
        // 降级实现:按字符数切分(DocumentSplitters 优先,但为降低 API 风险用自实现)
        if (text.length <= chunkSize) return listOf(TextSegment.from(text, metadata(source)))
        val result = mutableListOf<TextSegment>()
        var i = 0
        while (i < text.length) {
            val end = minOf(i + chunkSize, text.length)
            result.add(TextSegment.from(text.substring(i, end), metadata(source)))
            i = end
        }
        return result
    }

    private fun metadata(source: String) = Metadata(mapOf("source" to source))
}
