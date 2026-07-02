package com.you.agent.memory

import com.you.agent.core.persona.Persona
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class CompositePersonaStoreTest {
    @TempDir
    lateinit var baseDir: Path

    private fun customPersona(id: String) = Persona(id, id, "custom prompt $id")

    @Test
    fun `load custom from primary`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        primary.save(customPersona("my_role"))
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        val loaded = composite.load("my_role")
        assertEquals("custom prompt my_role", loaded.systemPrompt)
    }

    @Test
    fun `load preset from fallback when primary miss`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        // assistant_v1 是预设角色,M3 PresetPersonaStore 提供
        val loaded = composite.load("assistant_v1")
        assertEquals("assistant_v1", loaded.id)
        assertEquals("通用助手", loaded.name)
    }

    @Test
    fun `load unknown throws when both miss`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        val ex = assertThrows(IllegalStateException::class.java) {
            runBlocking { composite.load("totally_unknown") }
        }
        assertTrue(ex.message!!.contains("totally_unknown"))
    }

    @Test
    fun `list combines primary and fallback`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        primary.save(customPersona("custom_a"))
        primary.save(customPersona("custom_b"))
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        val ids = composite.list().map { it.id }
        // 自定义 + 预设 3 个(assistant_v1/coder_v1/translator_v1)
        assertTrue(ids.contains("custom_a"))
        assertTrue(ids.contains("custom_b"))
        assertTrue(ids.contains("assistant_v1"))
        assertTrue(ids.contains("coder_v1"))
        assertEquals(5, composite.list().size)
    }

    @Test
    fun `save goes to primary not fallback`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        val fallback = PresetPersonaStore()
        val composite = CompositePersonaStore(primary = primary, fallback = fallback)

        composite.save(customPersona("new_custom"))

        // primary 能读到
        assertEquals("new_custom", primary.load("new_custom").id)
        // fallback 仍是只读,不含 new_custom
        assertThrows(UnsupportedOperationException::class.java) {
            runBlocking { fallback.save(customPersona("should_fail")) }
        }
    }

    @Test
    fun `custom overrides preset by id`() = runTest {
        val primary = WritablePersonaStore(baseDir)
        // 用预设同 id 保存自定义版本
        primary.save(Persona(
            id = "assistant_v1",
            name = "我的覆盖版",
            systemPrompt = "overridden",
        ))
        val composite = CompositePersonaStore(primary = primary, fallback = PresetPersonaStore())

        val loaded = composite.load("assistant_v1")
        assertEquals("我的覆盖版", loaded.name)
        assertEquals("overridden", loaded.systemPrompt)
        // list 中 assistant_v1 不重复(去重,primary 优先)
        val count = composite.list().count { it.id == "assistant_v1" }
        assertEquals(1, count)
    }
}
