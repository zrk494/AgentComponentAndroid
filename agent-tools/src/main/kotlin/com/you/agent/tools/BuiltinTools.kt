package com.you.agent.tools

import com.you.agent.core.tools.Tool

/** 内置 demo 工具:返回指定城市的(模拟)当前时间。 */
fun getCurrentTime(): Tool = tool(
    name = "get_current_time",
    description = "获取指定城市的当前时间",
    schema = { prop("city", "string", "城市名称", required = true) },
) { args ->
    val city = args["city"] as? String ?: "unknown"
    """{"city":"$city","time":"10:30"}"""
}
