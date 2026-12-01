package com.example.damthoai.host

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Giả lập các kết nối tới lõi máy chủ: ghi lại mọi gói mỗi kết nối nhận được. */
class HostHarness(event: HostedEvent = EVENT) {
    private var now = 0.0
    val core = SignalingHostCore(event) { now }
    private var nextConn = 1
    private val inbox = mutableMapOf<Int, MutableList<JsonObject>>()

    /** Các lần máy chủ đóng kết nối: conn -> mã đóng. */
    val closed = mutableMapOf<Int, Int>()

    fun connect(): Int = (nextConn++).also { core.onOpen(it); inbox[it] = mutableListOf() }

    private fun deliver(out: List<HostOutbound>) {
        for (o in out) {
            if (o.text.isNotEmpty()) {
                inbox.getOrPut(o.conn) { mutableListOf() } += Json.parseToJsonElement(o.text).jsonObject
            }
            o.closeCode?.let { closed[o.conn] = it }
        }
    }

    fun sendRaw(conn: Int, text: String) = deliver(core.onMessage(conn, text))

    fun send(conn: Int, vararg pairs: Pair<String, Any?>) = sendRaw(conn, toJson(mapOf(*pairs)).toString())

    fun received(conn: Int, type: String): List<JsonObject> =
        inbox[conn].orEmpty().filter { it["type"]?.jsonPrimitive?.content == type }

    fun last(conn: Int, type: String): JsonObject = received(conn, type).last()

    fun all(conn: Int): List<JsonObject> = inbox[conn].orEmpty()

    fun advance(seconds: Double) {
        now += seconds
        deliver(core.onTick())
    }

    fun close(conn: Int) = deliver(core.onClose(conn))

    fun register(userId: String, organizer: Boolean = false, extra: Map<String, Any?> = emptyMap()): Int {
        val conn = connect()
        val fields = mutableMapOf<String, Any?>("type" to "register", "user_id" to userId, "event_pin" to EVENT.pin)
        if (organizer) {
            fields["is_organizer"] = true
            fields["admin_code"] = EVENT.adminCode
        }
        fields.putAll(extra)
        sendRaw(conn, toJson(fields).toString())
        return conn
    }

    companion object {
        val EVENT = HostedEvent("123456", "ADM-TEST01", "Đêm nhạc", null)

        fun toJson(v: Any?): JsonElement = when (v) {
            null -> JsonNull
            is JsonElement -> v
            is Boolean -> JsonPrimitive(v)
            is Number -> JsonPrimitive(v)
            is String -> JsonPrimitive(v)
            is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to toJson(it.value) })
            is List<*> -> JsonArray(v.map { toJson(it) })
            else -> error("Kiểu không hỗ trợ: $v")
        }
    }
}
