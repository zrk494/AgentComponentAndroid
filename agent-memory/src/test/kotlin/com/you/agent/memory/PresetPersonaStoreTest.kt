package com.you.agent.memory

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PresetPersonaStoreTest {
    private val store = PresetPersonaStore()

    @Test
    fun `load assistant_v1 returns persona with system prompt`() = runTest {
        val p = store.load("assistant_v1")
        assertEquals("assistant_v1", p.id)
        assertEquals("通用助手", p.name)
        assertTrue(p.systemPrompt.isNotBlank())
    }

    @Test
    fun `list returns all preset personas from index`() {
        val list = store.list()
        val ids = list.map { it.id }
        assertTrue(ids.contains("assistant_v1"))
        assertTrue(ids.contains("coder_v1"))
        assertTrue(ids.contains("translator_v1"))
        assertEquals(3, list.size)
    }

    @Test
    fun `load unknown id throws`() = runTest {
        val ex = assertThrows(IllegalStateException::class.java) { runBlocking { store.load("not_exist") } }
        assertTrue(ex.message!!.contains("not_exist"))
    }

    @Test
    fun `save throws UnsupportedOperationException`() = runTest {
        val p = store.load("assistant_v1")
        assertThrows(UnsupportedOperationException::class.java) { runBlocking { store.save(p) } }
    }

    @Test
    fun `load is idempotent (cached)`() = runTest {
        val a = store.load("coder_v1")
        val b = store.load("coder_v1")
        assertEquals(a, b)
        assertEquals("编程助手", a.name)
    }
}
