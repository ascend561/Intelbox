package com.intelbox

import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

typealias Emit = (String) -> Unit
fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

object Net {
    private val client = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    class Res(val code: Int, val body: String, val retryAfter: String?)

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): Res? = withContext(Dispatchers.IO) {
        try {
            val b = Request.Builder().url(url)
            headers.forEach { (k, v) -> b.header(k, v) }
            client.newCall(b.build()).execute().use { Res(it.code, it.body?.string().orEmpty(), it.header("Retry-After")) }
        } catch (e: Exception) { null }
    }
}
