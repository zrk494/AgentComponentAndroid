# agent-android

[![Kotlin](https://img.shields.io/badge/Kotlin-2.1.20-7F52FF)](https://kotlinlang.org/)
[![Gradle](https://img.shields.io/badge/Gradle-8.14-02303A?logo=gradle&logoColor=white)](https://gradle.org/)
[![JDK](https://img.shields.io/badge/JDK-17-orange)](https://adoptium.net/)
[![Tests](https://img.shields.io/badge/tests-102%20passing-brightgreen)](#测试)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

一个面向 Android 宿主集成的 **Agent 组件库**:以 Gradle 多模块形式提供手写 ReAct 循环、OpenAI 兼容 function calling、多轮会话记忆、RAG 检索增强、角色持久化与运行时 BYO Key 切换。LLM 默认走国产模型(DeepSeek / 通义 / GLM / Moonshot),并通过 `custom` 模式适配任意 OpenAI 兼容端点。

> 纯 JVM 实现,不依赖 Android SDK / Context,可在任意 Kotlin/JVM 项目或 Android 工程中作为组件引入。先不考虑 UI,聚焦 Agent 内核与可集成性。

## 特性

- **手写 ReAct 循环** —— 不绑定任何具体 Agent SDK,基于自研 `LlmProvider` 抽象 + OpenAI function calling 标准协议;`maxSteps` 防失控。
- **OpenAI 兼容 function calling 双向适配** —— 请求体 `tools` / `tool_choice` 序列化,响应 `tool_calls` 解析,工具结果以 `tool` 角色回灌。
- **国产模型开箱即用** —— `LlmFactory` 内置 DeepSeek / Qwen / GLM / Moonshot 默认端点与模型名,只需传 API Key。
- **BYO Key 运行时切换** —— `Agent.reconfigure(provider)` 在不重建 Agent 的前提下切换厂商 / 模型 / Key;进行中的 run 用开始时的快照,语义清晰可测。
- **多轮会话记忆** —— `ConversationStore` 接口 + `InMemoryConversationStore` / `FileConversationStore`(原子文件写入,完整保留 tool_calls / tool_call_id)。
- **角色系统 + 持久化** —— 预设角色(classpath JSON,只读)+ 可写角色(`<baseDir>/personas/<id>.json`)+ `CompositePersonaStore` 合成。
- **RAG 检索增强** —— 基于 LangChain4j 1.0.0,检索结果拼入 system prompt(不改消息结构),`retriever` 为 null 时自动跳过。
- **完全可测** —— 102 个测试全绿,所有 LLM 交互用 MockWebServer 验证请求体与多轮协议,无真实 API 依赖。

## 模块结构

| 模块 | 职责 | 关键类型 |
| --- | --- | --- |
| `agent-core` | Agent 内核:抽象、ReAct/Minimal 实现、Builder、Tool、消息类型 | `Agent` / `AgentBuilder` / `AgentEvent` / `LlmProvider` / `Persona` / `ConversationStore` / `KnowledgeRetriever` / `Tool` |
| `agent-llm` | OpenAI 兼容 Provider + 国产模型工厂 | `LlmFactory` / `OpenAiCompatibleProvider` / `UserLlmConfig` |
| `agent-tools` | 工具构造 DSL + 内置工具 | `tool { }` / `SchemaBuilder` / `getCurrentTime()` |
| `agent-memory` | 角色与会话持久化 | `PresetPersonaStore` / `WritablePersonaStore` / `CompositePersonaStore` / `InMemoryConversationStore` / `FileConversationStore` |
| `agent-rag` | LangChain4j 检索实现 + 知识注入 | `LangChain4jRetriever` / `KnowledgeIngestor` / `FakeEmbeddingModel` |
| `sample` | 端到端 Demo(纯 JVM,MockWebServer 模拟国产模型) | `Main.kt#runDemo()` |

```
agent-android/
├── agent-core/      Agent 内核与抽象
├── agent-llm/       OpenAI 兼容 Provider + 国产模型工厂
├── agent-tools/     工具 DSL 与内置工具
├── agent-memory/    角色与会话持久化
├── agent-rag/       LangChain4j 检索实现
├── sample/          端到端 Demo
├── gradle/
│   └── libs.versions.toml   统一版本目录
├── settings.gradle.kts
└── build.gradle.kts
```

## 快速开始

### 1. 在宿主项目接入

宿主 `settings.gradle.kts` 引入本组件:

```kotlin
include(":agent-android")
project(":agent-android").projectDir = file("path/to/agent-android")
// 或使用 includeBuild("path/to/agent-android") 做 composite build
```

按需依赖子模块:

```kotlin
dependencies {
    implementation(project(":agent-android:agent-core"))
    implementation(project(":agent-android:agent-llm"))
    implementation(project(":agent-android:agent-tools"))
    implementation(project(":agent-android:agent-memory"))
    implementation(project(":agent-android:agent-rag"))
}
```

### 2. 最小示例:单轮对话

```kotlin
import com.you.agent.core.Agent
import com.you.agent.core.builder
import com.you.agent.llm.LlmFactory
import com.you.agent.llm.UserLlmConfig
import kotlinx.coroutines.flow.toList

val provider = LlmFactory.from(UserLlmConfig(
    providerId = "deepseek",
    apiKey = System.getenv("DEEPSEEK_API_KEY"),
))
val agent = Agent.builder().llm(provider).build()
val events = agent.run("你好,介绍一下你自己").toList()
```

### 3. ReAct 工具调用闭环

```kotlin
import com.you.agent.core.tools.Tool

val agent = Agent.builder()
    .llm(provider)
    .tools {
        +Tool(
            name = "echo",
            description = "回显输入文本",
            parametersJsonSchema = """
                {"type":"object","properties":{"text":{"type":"string"}},"required":["text"]}
            """.trimIndent(),
        ) { args -> "Echo: ${args["text"]}" }
    }
    .build()
// 工具非空时自动走 ReActAgent;AgentEvent 流会依次发出 ToolCall → ToolResult → Answer
```

也可用 `agent-tools` 的 schema DSL 简化声明:

```kotlin
import com.you.agent.tools.tool
import com.you.agent.tools.getCurrentTime

val agent = Agent.builder()
    .llm(provider)
    .tools {
        +tool("echo", "回显输入", { prop("text", "string", "文本", required = true) }) { args -> "Echo: ${args["text"]}" }
        +getCurrentTime()
    }
    .build()
```

### 4. 多轮会话记忆

```kotlin
import com.you.agent.memory.InMemoryConversationStore

val conversation = InMemoryConversationStore()
val agent = Agent.builder()
    .llm(provider)
    .conversation(conversation)
    .build()
// 同一 sessionId 的多次 run 会自动累积历史(system 每轮由 persona 重新注入)
agent.run("我叫张三", sessionId = "sess-1").toList()
agent.run("我叫什么?", sessionId = "sess-1").toList()  // 能看到上一轮
```

跨进程持久化用 `FileConversationStore(baseDir)`,消息完整序列化(含 tool_calls / tool_call_id)。

### 5. 角色系统:预设 + 自定义合成

```kotlin
import com.you.agent.memory.CompositePersonaStore
import com.you.agent.memory.PresetPersonaStore
import com.you.agent.memory.WritablePersonaStore
import java.nio.file.Paths

// primary 为可写(自定义角色),fallback 为预设(只读);同 id 以 primary 为准
val store = CompositePersonaStore(
    primary = WritablePersonaStore(Paths.get("data")),
    fallback = PresetPersonaStore(),
)
val persona = store.load("assistant_v1")  // 预设角色
store.save(myCustomPersona)                // 写入 data/personas/<id>.json
```

### 6. RAG 检索增强

```kotlin
import com.you.agent.rag.KnowledgeIngestor
import com.you.agent.rag.LangChain4jRetriever
import dev.langchain4j.data.segment.TextSegment
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore
import dev.langchain4j.model.embedding.EmbeddingModel

val embedModel: EmbeddingModel = /* 你的 embedding 模型 */
val store = InMemoryEmbeddingStore<TextSegment>()
KnowledgeIngestor(embedModel, store, chunkSize = 100).apply {
    ingest("Beijing is the capital of China", "geo")
    ingest("Python is a programming language", "tech")
}
val retriever = LangChain4jRetriever(embedModel, store, topK = 2)

val agent = Agent.builder()
    .llm(provider)
    .persona(persona)
    .rag(retriever)   // 每轮检索结果拼入 system prompt;为 null 时自动跳过
    .build()
```

> 测试场景可直接用 `com.you.agent.rag.FakeEmbeddingModel`(确定性 384 维向量,无真实 API 依赖)。

### 7. BYO Key:运行时切换 Provider

```kotlin
val provider1 = LlmFactory.from(UserLlmConfig("deepseek", apiKey = userKey1))
val provider2 = LlmFactory.from(UserLlmConfig("glm", apiKey = userKey2))

val agent = Agent.builder().llm(provider1).build()
agent.run("第一轮").toList()

agent.reconfigure(provider2)   // 切到 GLM;影响后续 run,不影响进行中的 run
agent.run("第二轮").toList()    // 走新 provider,历史保留
```

## 支持的 LLM

`LlmFactory.from(UserLlmConfig(...))` 内置:

| `providerId` | 默认端点 | 默认模型 |
| --- | --- | --- |
| `deepseek` | `https://api.deepseek.com/v1` | `deepseek-chat` |
| `qwen` | `https://dashscope.aliyuncs.com/compatible-mode/v1` | `qwen-plus` |
| `glm` | `https://open.bigmodel.cn/api/paas/v4` | `glm-4` |
| `moonshot` | `https://api.moonshot.cn/v1` | `moonshot-v1-8k` |
| `custom` | 用户必填 | 用户必填 |

所有预设均可通过 `UserLlmConfig.baseUrl` / `model` 覆盖;`custom` 适配任意 OpenAI 兼容端点(含本地部署)。

## 构建 & 测试

环境要求:**JDK 17**、Gradle 8.14+(仓库未带 wrapper,使用系统 `gradle` 或自行生成 `gradlew`)。

```bash
# 全量测试(102 个)
gradle test

# 运行端到端 Demo
gradle :sample:run

# 单模块测试
gradle :agent-core:test
```

测试分布:`agent-core` 41 / `agent-llm` 17 / `agent-tools` 6 / `agent-memory` 28 / `agent-rag` 6 / `sample` 4。

所有 LLM 交互通过 MockWebServer 验证请求体与多轮协议,不依赖真实 API Key。

## 设计要点

- **手写 ReAct 而非引 ADK Runner** —— ADK Kotlin 0.2.0 仅含 Gemini,无 OpenAI 兼容 Model。本库用 `LlmProvider` 抽象挡在所有具体 SDK 之前,未来可平滑接入 ADK Model 或其他 SDK。
- **文件持久化而非 Room/DataStore** —— `ConversationStore` / `PersonaStore` 仅定义接口,默认实现用 `java.io.File` + `kotlinx.serialization`,纯 JVM 可测、不依赖 Android SDK。Android 特定持久化(Room/DataStore)由宿主自行实现接口。
- **`reconfigure` 快照语义** —— `run` 开始时快照当前 provider,整个 run 用快照;`reconfigure` 仅影响后续 run。`@Volatile` 保证可见性,不加锁(YAGNI)。
- **RAG 注入而非改消息结构** —— 检索结果拼到 `persona.systemPrompt` 之后,每轮重新检索,不污染消息历史。
- **未配置 LLM 时绝不静默回退** —— `AgentBuilder.build()` 在无 `LlmProvider` 时直接报错,避免误用默认 Provider。

## 路线图

已完成里程碑(M1–M7):

- **M1** 内核抽象:`Agent` / `AgentEvent` / `LlmProvider` / `Persona` / `Tool` / `Message` / `AgentBuilder`
- **M2** OpenAI 兼容 Provider:`LlmFactory` + 国产模型适配 + function calling 双向序列化
- **M3** 角色 & 会话:`PresetPersonaStore` + `InMemoryConversationStore` + ReAct 循环 + 多轮历史
- **M4** RAG 检索:`KnowledgeIngestor` + `LangChain4jRetriever` + system prompt 注入 + 端到端测试
- **M5** 持久化:`WritablePersonaStore` + `FileConversationStore`(原子写入)+ `CompositePersonaStore`
- **M6** BYO Key 运行时切换:`Agent.reconfigure` + 快照语义 + 端到端测试
- **M7** Sample Demo:工具 + 多轮 + reconfigure + RAG + 持久化全链路演示

可能的后续方向(未承诺):发布配置(maven-publish / version catalog)、Android 宿主 App 集成示例、真实 LLM Key 接入验证、性能基准。

## 协议

[MIT](LICENSE)
