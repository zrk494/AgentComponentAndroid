package com.you.agent.memory

import com.you.agent.core.persona.Persona
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class WritablePersonaStoreTest {
    @TempDir
    lateinit var baseDir: Path

    private fun persona(id: String, name: String = id) = Persona(
        id = id, name = name, systemPrompt = "prompt for $id",
        traits = mapOf("style" to "concise"),
        knowledgeSources = listOf("kb_$id"), tools = listOf("t_$id"),
    )

    @Test
    fun `save then load roundtrip`() = runTest {
        val store = WritablePersonaStore(baseDir)
        val p = persona("custom_1", "我的助手")
        store.save(p)

        val loaded = store.load("custom_1")
        assertEquals(p, loaded)
    }

    @Test
    fun `load unknown id throws`() = runTest {
        val store = WritablePersonaStore(baseDir)
        val ex = assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { store.load("not_exist") }
        }
        assertTrue(ex.message!!.contains("not_exist"))
    }

    @Test
    fun `list returns saved personas`() = runTest {
        val store = WritablePersonaStore(baseDir)
        store.save(persona("a"))
        store.save(persona("b"))

        val ids = store.list().map { it.id }
        assertTrue(ids.contains("a"))
        assertTrue(ids.contains("b"))
        assertEquals(2, store.list().size)
    }

    @Test
    fun `save overwrites existing persona`() = runTest {
        val store = WritablePersonaStore(baseDir)
        store.save(persona("p", "v1"))
        store.save(persona("p", "v2"))

        val loaded = store.load("p")
        assertEquals("v2", loaded.name)
        assertEquals(1, store.list().size)
    }

    @Test
    fun `persists across instances`() = runTest {
        val store1 = WritablePersonaStore(baseDir)
        store1.save(persona("durable", "持久角色"))

        // 新实例同目录应能看到已保存角色
        val store2 = WritablePersonaStore(baseDir)
        val loaded = store2.load("durable")
        assertEquals("持久角色", loaded.name)
        assertTrue(store2.list().map { it.id }.contains("durable"))
    }

    @Test
    fun `empty store list returns empty`() {
        val store = WritablePersonaStore(baseDir)
        assertTrue(store.list().isEmpty())
    }
}
