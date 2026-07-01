package com.you.agent.llm.internal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.BufferedReader
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OpenAiClient(
    private val baseUrl: String,
    private val apiKey: String,
    private val client: OkHttpClient = defaultClient(),
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }
    private val mediaJson = "application/json; charset=utf-8".toMediaType()

    suspend fun chat(dto: OpenAiChatRequest): OpenAiChatResponse {
        val body = json.encodeToString(dto).toRequestBody(mediaJson)
        val request = requestBuilder("/chat/completions").post(body).build()
        val text = executeForBodyText(request)
        return json.decodeFromString(text)
    }

    fun streamChunks(dto: OpenAiChatRequest): Flow<OpenAiStreamChunk> = flow {
        val streamDto = dto.copy(stream = true)
        val body = json.encodeToString(streamDto).toRequestBody(mediaJson)
        val request = requestBuilder("/chat/completions")
            .header("Accept", "text/event-stream")
            .post(body).build()
        val response = execute(request)
        response.use { resp ->
            if (!resp.isSuccessful) {
                val errText = resp.body?.string() ?: ""
                val err = runCatching { json.decodeFromString<OpenAiErrorResponse>(errText) }.getOrNull()
                throw OpenAiException(resp.code, err?.error?.message ?: errText)
            }
            val reader = BufferedReader(resp.body?.charStream() ?: java.io.StringReader(""))
            var line = reader.readLine()
            while (line != null) {
                if (line.startsWith("data:")) {
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isNotBlank()) {
                        runCatching { json.decodeFromString<OpenAiStreamChunk>(data) }
                            .onSuccess { emit(it) }
                    }
                }
                line = reader.readLine()
            }
        }
    }.flowOn(Dispatchers.IO)

    private fun requestBuilder(path: String): Request.Builder {
        val url = baseUrl.trimEnd('/') + if (path.startsWith("/")) path else "/$path"
        return Request.Builder().url(url)
            .header("Authorization", "Bearer $apiKey")
            .header("Accept", "application/json")
    }

    private suspend fun execute(request: Request): Response =
        suspendCancellableCoroutine { cont ->
            val call = client.newCall(request)
            cont.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) { cont.resumeWithException(e) }
                override fun onResponse(call: Call, response: Response) { cont.resume(response) }
            })
        }

    private suspend fun executeForBodyText(request: Request): String {
        val response = execute(request)
        return response.use { resp ->
            val text = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                val err = runCatching { json.decodeFromString<OpenAiErrorResponse>(text) }.getOrNull()
                throw OpenAiException(resp.code, err?.error?.message ?: text)
            }
            text
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}
