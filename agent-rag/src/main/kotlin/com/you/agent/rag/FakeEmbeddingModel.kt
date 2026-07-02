package com.you.agent.rag

import dev.langchain4j.data.embedding.Embedding
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.model.embedding.EmbeddingModel
import dev.langchain4j.model.output.Response

/**
 * 测试用确定性 EmbeddingModel:对文本生成 384 维向量。
 * 用字符 char code 循环填充 + L2 归一化,使相同文本向量相同、含相同词的文本 cosine 相近。
 * 不依赖真实 API,纯计算。
 */
class FakeEmbeddingModel : EmbeddingModel {
    private val dim = 384

    override fun embed(textSegment: TextSegment): Response<Embedding> =
        Response.from(Embedding.from(toVector(textSegment.text())))

    override fun embed(text: String): Response<Embedding> =
        Response.from(Embedding.from(toVector(text)))

    override fun embedAll(textSegments: List<TextSegment>): Response<List<Embedding>> =
        Response.from(textSegments.map { Embedding.from(toVector(it.text())) })

    private fun toVector(text: String): FloatArray {
        val v = FloatArray(dim)
        if (text.isEmpty()) return v
        text.forEachIndexed { i, c -> v[i % dim] = v[i % dim] + c.code.toFloat() }
        // L2 归一化,使 cosine 相似度有意义
        val norm = Math.sqrt(v.map { it * it }.sum().toDouble()).toFloat()
        if (norm > 0) for (i in v.indices) v[i] = v[i] / norm
        return v
    }

    override fun dimension(): Int = dim
}
