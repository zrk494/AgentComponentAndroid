package com.you.agent.tools

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SchemaTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `object schema with required string prop`() {
        val s = jsonSchema {
            prop("city", "string", "城市名称", required = true)
        }
        val obj = json.parseToJsonElement(s).jsonObject
        assertEquals("object", obj["type"]!!.jsonPrimitive.content)
        assertTrue(obj["properties"]!!.jsonObject.containsKey("city"))
        assertEquals(listOf("city"), obj["required"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `enum prop`() {
        val s = jsonSchema {
            prop("unit", "string", "单位", required = false, enum = listOf("celsius", "fahrenheit"))
        }
        val obj = json.parseToJsonElement(s).jsonObject
        val unit = obj["properties"]!!.jsonObject["unit"]!!.jsonObject
        assertEquals(listOf("celsius", "fahrenheit"), unit["enum"]!!.jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun `empty schema is bare object`() {
        val s = jsonSchema { }
        val obj = json.parseToJsonElement(s).jsonObject
        assertEquals("object", obj["type"]!!.jsonPrimitive.content)
        assertTrue(obj["properties"]!!.jsonObject.isEmpty())
    }
}
