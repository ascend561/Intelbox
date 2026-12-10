package com.intelbox

import android.content.Context
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.Writer
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Kotlin implementation of DiscordChatExporter's commands over Discord's REST API (same command names,
 * formats and --after/--before semantics). Used when no native libdce.so is bundled.
 * Token kind is auto-detected, like the original (its --bot switch is obsolete): user token first, then "Bot <token>".
 */
object DiscordExporter {
    private const val API = "https://discord.com/api/v10"
    private const val EPOCH = 1420070400000L
    private val textTypes = setOf(0, 5)          // text, announcement
    private val vcTypes = setOf(2, 13)           // voice / stage text chats (--include-vc)

    private suspend fun get(path: String, auth: String, emit: Emit): String? {
        while (true) {
            val r = Net.get("$API$path", mapOf("Authorization" to auth)) ?: return null.also { emit("[!] Network error") }
            if (r.code == 429) { delay(((r.retryAfter?.toDoubleOrNull() ?: 2.0) * 1000).toLong() + 100); continue }
            if (r.code != 200) return null.also { emit("[!] HTTP ${r.code} on $path: ${r.body.take(160)}") }
            return r.body
        }
    }

    private suspend fun detectAuth(token: String, emit: Emit): String? {
        val t = token.trim()
        if (t.startsWith("Bot ")) return t
        for (a in listOf(t, "Bot $t")) {
            val r = Net.get("$API/users/@me", mapOf("Authorization" to a)) ?: return null.also { emit("[!] Network error") }
            if (r.code == 200) { if (a == t) emit("[!] This is a USER token. Automating user accounts violates Discord's ToS and can get the account banned."); return a }
        }
        emit("[!] Token rejected by Discord (401). Run command 'guide' for how to get a token.")
        return null
    }

    private fun snowflake(s: String): String? {
        val v = s.trim(); if (v.isEmpty()) return null
        if (v.all { it.isDigit() } && v.length >= 15) return v
        val ms = runCatching { OffsetDateTime.parse(v).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching { LocalDate.parse(v.take(10)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
            ?: return null
        return ((ms - EPOCH) shl 22).toString()
    }

    fun guide() = listOf(
        "User token: open Discord in a browser, open DevTools > Network, trigger a request, copy the value of the 'authorization' request header.",
        "Bot token: Discord Developer Portal > your application > Bot > Reset Token. Enable the Message Content Intent to read messages.",
        "Warning: automating user accounts is against Discord's ToS and may get the account banned. Prefer a bot where possible.")

    suspend fun run(ctx: Context, v: Map<String, String>, emit: Emit) {
        val cmd = v["cmd"]!!
        if (cmd == "guide") return guide().forEach(emit)
        val auth = detectAuth(v["tok"] ?: "", emit) ?: return
        val id = v["id"]!!.trim()
        val vc = v["vc"] == "true"
        when (cmd) {
            "guilds" -> arr(get("/users/@me/guilds", auth, emit))?.forEachObj { emit("${it.getString("id")} | ${it.getString("name")}") }
            "dm" -> dms(auth, emit).forEach { emit("${it.getString("id")} | ${dmName(it)}") }
            "channels" -> channels(id, auth, vc, emit).forEach { emit("${it.getString("id")} | ${it.getString("name")}") }
            "export" -> export(ctx, id, "", v, auth, emit)
            "exportdm" -> dms(auth, emit).forEach { export(ctx, it.getString("id"), "DM - ${dmName(it)}", v, auth, emit) }
            "exportguild" -> exportGuild(ctx, id, v, auth, vc, emit)
            "exportall" -> {
                arr(get("/users/@me/guilds", auth, emit))?.forEachObj { exportGuild(ctx, it.getString("id"), v, auth, vc, emit) }
                dms(auth, emit).forEach { export(ctx, it.getString("id"), "DM - ${dmName(it)}", v, auth, emit) }
            }
            else -> emit("[!] Unknown command $cmd")
        }
    }

    private fun arr(s: String?) = s?.let { JSONArray(it) }
<<<<<<< HEAD
    private inline fun JSONArray.forEachObj(f: (JSONObject) -> Unit) { for (i in 0 until length()) f(getJSONObject(i)) }
=======
<<<<<<< HEAD
    private inline fun JSONArray.forEachObj(f: (JSONObject) -> Unit) { for (i in 0 until length()) f(getJSONObject(i)) }
=======
    private fun JSONArray.forEachObj(f: (JSONObject) -> Unit) { for (i in 0 until length()) f(getJSONObject(i)) }
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
>>>>>>> branch 'master' of https://github.com/ascend561/Intelbox.git
    private suspend fun dms(auth: String, emit: Emit): List<JSONObject> =
        arr(get("/users/@me/channels", auth, emit))?.let { a -> List(a.length()) { a.getJSONObject(it) } } ?: emptyList()
    private fun dmName(c: JSONObject) = c.optString("name").ifEmpty {
        c.optJSONArray("recipients")?.let { r -> (0 until r.length()).joinToString(", ") { r.getJSONObject(it).optString("username") } } ?: c.getString("id")
    }
    private suspend fun channels(guild: String, auth: String, vc: Boolean, emit: Emit): List<JSONObject> {
        val a = arr(get("/guilds/$guild/channels", auth, emit)) ?: return emptyList()
        val ok = if (vc) textTypes + vcTypes else textTypes
        return List(a.length()) { a.getJSONObject(it) }.filter { it.getInt("type") in ok }
    }
    private suspend fun exportGuild(ctx: Context, guild: String, v: Map<String, String>, auth: String, vc: Boolean, emit: Emit) {
        val gname = runCatching { JSONObject(get("/guilds/$guild", auth, emit)!!).getString("name") }.getOrDefault(guild)
        channels(guild, auth, vc, emit).forEach { export(ctx, it.getString("id"), "$gname - ${it.getString("name")}", v, auth, emit) }
    }

    private fun safe(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "_")
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    private fun csv(s: String) = "\"" + s.replace("\"", "\"\"") + "\""

    private suspend fun export(ctx: Context, ch: String, label: String, v: Map<String, String>, auth: String, emit: Emit) {
        val fmt = v["fmt"]!!
        var after = snowflake(v["after"] ?: "") ?: "0"
        val before = snowflake(v["before"] ?: "")?.toLong()
        val name = label.ifEmpty { runCatching { JSONObject(get("/channels/$ch", auth, emit)!!).optString("name", ch) }.getOrDefault(ch) }
        val ext = when (fmt) { "Json" -> "json"; "Csv" -> "csv"; "PlainText" -> "txt"; else -> "html" }
        val dir = ctx.getExternalFilesDir("dce")!!.apply { mkdirs() }
        val file = File(dir, "${safe(name)} [$ch].$ext")
        var count = 0
        file.bufferedWriter().use { w ->
            head(w, fmt, name, ch)
            var first = true
            loop@ while (true) {
                val body = get("/channels/$ch/messages?limit=100&after=$after", auth, emit) ?: break
                val a = JSONArray(body); if (a.length() == 0) break
                val page = List(a.length()) { a.getJSONObject(it) }.sortedBy { it.getString("id").toLong() }
                for (m in page) {
                    if (before != null && m.getString("id").toLong() >= before) break@loop
                    row(w, fmt, m, first); first = false; count++
                }
                after = page.last().getString("id")
                emit("[$name] $count messages...")
            }
            foot(w, fmt)
        }
        emit("Exported $count messages → ${file.absolutePath}")
    }

    private fun author(m: JSONObject) = m.getJSONObject("author").let { it.optString("global_name").takeIf { g -> g.isNotEmpty() && g != "null" } ?: it.getString("username") }
    private fun atts(m: JSONObject) = m.optJSONArray("attachments")?.let { a -> (0 until a.length()).map { a.getJSONObject(it).getString("url") } } ?: emptyList()

    private fun head(w: Writer, fmt: String, name: String, ch: String) = when (fmt) {
        "Json" -> w.write("{\"channel\":{\"id\":\"$ch\",\"name\":${JSONObject.quote(name)}},\"messages\":[")
        "Csv" -> w.write("AuthorID,Author,Date,Content,Attachments,Reactions\n")
        "HtmlDark", "HtmlLight" -> w.write("<html><meta charset=utf-8><body style=\"font-family:sans-serif;${if (fmt == "HtmlDark") "background:#36393e;color:#dcddde" else "background:#fff;color:#2e3338"}\"><h2>${esc(name)}</h2>")
        else -> w.write("Channel: $name ($ch)\n\n")
    }
    private fun row(w: Writer, fmt: String, m: JSONObject, first: Boolean) {
        when (fmt) {
            "Json" -> { if (!first) w.write(","); w.write(m.toString()) }
            "Csv" -> w.write("${m.getJSONObject("author").getString("id")},${csv(author(m))},${m.getString("timestamp")},${csv(m.getString("content"))},${csv(atts(m).joinToString(" "))},${m.optJSONArray("reactions")?.length() ?: 0}\n")
            "HtmlDark", "HtmlLight" -> w.write("<p><b>${esc(author(m))}</b> <small>${m.getString("timestamp")}</small><br>${esc(m.getString("content"))}<br>${atts(m).joinToString("") { "<a href=\"$it\">$it</a><br>" }}</p>")
            else -> w.write("[${m.getString("timestamp")}] ${author(m)}\n${m.getString("content")}\n${atts(m).joinToString("\n")}\n\n")
        }
    }
    private fun foot(w: Writer, fmt: String) { when (fmt) { "Json" -> w.write("]}"); "HtmlDark", "HtmlLight" -> w.write("</body></html>") } }
}
