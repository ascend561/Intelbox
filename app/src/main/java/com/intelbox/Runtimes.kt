package com.intelbox

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.*
import java.io.File
import java.util.zip.ZipInputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Embedded CPython (Chaquopy): runs the original sherlock / holehe / ignorant / ghunt / crosslinked packages. */
object Py {
    fun interface Sink { fun emit(s: String) }

    suspend fun call(ctx: Context, fn: String, vararg args: Any?, emit: Emit) = withContext(Dispatchers.IO) {
        if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
        val m = Python.getInstance().getModule("intelbox_bridge")
        try { m.callAttr(fn, *args, Sink { emit(it) }) } catch (e: Exception) { emit("[!] ${e.message}") }
    }
    fun home(ctx: Context): String = ctx.filesDir.absolutePath
}

/** Runs a native executable bundled as lib<name>.so (e.g. the original Rust Findomain built with cargo-ndk). */
object Native {
    fun file(ctx: Context, lib: String) = File(ctx.applicationInfo.nativeLibraryDir, lib)

    /** Starts [exe], streams its output through [emit] and returns the exit code (or -1 if it could not start). */
    suspend fun exec(ctx: Context, exe: File, args: List<String>, env: Map<String, String> = emptyMap(), emit: Emit): Int = withContext(Dispatchers.IO) {
        val work = ctx.getExternalFilesDir("native")!!.apply { mkdirs() }
        val pb = ProcessBuilder(listOf(exe.path) + args).redirectErrorStream(true).directory(work)
        pb.environment().apply { put("HOME", ctx.filesDir.path); put("TMPDIR", ctx.cacheDir.path); putAll(env) }
        val p = try { pb.start() } catch (e: Exception) { emit("[!] cannot start ${exe.name}: ${e.message}"); return@withContext -1 }
        coroutineContext.job.invokeOnCompletion { p.destroy() }
        p.inputStream.bufferedReader().forEachLine { l -> l.split('\r').filter { it.isNotBlank() }.forEach(emit) }
        p.waitFor()
    }

    suspend fun run(ctx: Context, lib: String, args: List<String>, emit: Emit) {
        val exe = file(ctx, lib)
        if (!exe.exists()) return emit("[!] $lib is not bundled in this build. See README: run tools/build-findomain.sh or the GitHub Actions workflow.")
        val code = exec(ctx, exe, args, emit = emit)
        emit("[exit $code]  working dir: ${ctx.getExternalFilesDir("native")!!.path}")
    }
}

/**
 * The ORIGINAL DiscordChatExporter.Cli (C#), self-contained for linux-bionic-arm64 on .NET 8 (tools/build-dce.sh), bundled
 * as assets/dce/dce-bionic-arm64.zip and unpacked into filesDir on first use.
 * Apps with targetSdk >= 29 can't exec files from filesDir, so a tiny native launcher (libdcelauncher.so, built from
 * tools/dce-launcher.c) is exec'd from nativeLibraryDir; it dlopen()s libhostfxr.so from $DCE_ROOT and enters the runtime
 * like the .NET apphost does. targetSdk stays 36. A self-test runs once per install; on failure callers fall back.
 */
object Dotnet {
    private const val ASSET = "dce/dce-bionic-arm64.zip"
    private const val LAUNCHER = "libdcelauncher.so"
    @Volatile private var cached: File? = null
    @Volatile private var failed = false

    fun bundled(ctx: Context) = runCatching { ctx.assets.open(ASSET).close(); true }.getOrDefault(false)
    private fun rt(ctx: Context) = File(ctx.filesDir, "dce-rt")
    private fun stamp(ctx: Context) = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()

    fun env(ctx: Context): Map<String, String> {
        val ca = listOf("/apex/com.android.conscrypt/cacerts", "/system/etc/security/cacerts").firstOrNull { File(it).isDirectory }
        return buildMap {
            put("DCE_ROOT", rt(ctx).path)
            put("DOTNET_SYSTEM_GLOBALIZATION_INVARIANT", "1")
            put("DOTNET_EnableWriteXorExecute", "0")
            put("DOTNET_TieredPGO", "0")
            put("DOTNET_gcServer", "0")
            put("DOTNET_CLI_TELEMETRY_OPTOUT", "1")
            put("DOTNET_BUNDLE_EXTRACT_BASE_DIR", File(ctx.cacheDir, "dotnet").apply { mkdirs() }.path)
            put("CLR_OPENSSL_VERSION_OVERRIDE", "1.1")       // matches the bundled NDK OpenSSL (libssl.so.1.1)
            put("LD_LIBRARY_PATH", rt(ctx).path)
            if (ca != null) put("SSL_CERT_DIR", ca)         // Android system CA store (there is no /etc/ssl on Android)
        }
    }

    /** Returns the launcher to exec (runtime unpacked and self-tested), or null with the reason when [verbose]. */
    suspend fun ready(ctx: Context, emit: Emit, verbose: Boolean = false): File? = withContext(Dispatchers.IO) {
        fun why(m: String) { if (verbose) emit("[i] $m") }
        cached?.let { return@withContext it }
        val launcher = Native.file(ctx, LAUNCHER)
        if (failed) { why("embedded C# exporter failed earlier this session"); return@withContext null }
        if (!bundled(ctx)) { why("runtime asset $ASSET is not in this build"); return@withContext null }
        if (!launcher.exists()) { why("$LAUNCHER is not in this build"); return@withContext null }
        if (Build.SUPPORTED_ABIS.firstOrNull() != "arm64-v8a") { why("embedded C# exporter is arm64-only"); return@withContext null }
        val dir = rt(ctx)
        val okMark = File(dir, ".ok")
        val st = stamp(ctx)
        if (!(okMark.exists() && okMark.readText() == st && File(dir, "DiscordChatExporter.Cli.dll").exists())) {
            emit("[i] Preparing embedded .NET runtime (first run after install)...")
            dir.deleteRecursively(); dir.mkdirs()
            try {
                ZipInputStream(ctx.assets.open(ASSET).buffered()).use { z ->
                    generateSequence { z.nextEntry }.forEach { e ->
                        val f = File(dir, e.name).canonicalFile
                        if (!f.path.startsWith(dir.canonicalPath + File.separator)) return@forEach   // zip-slip guard
                        if (e.isDirectory) f.mkdirs() else { f.parentFile?.mkdirs(); f.outputStream().use { o -> z.copyTo(o) } }
                    }
                }
            } catch (e: Exception) { emit("[!] could not unpack embedded runtime: ${e.message}"); failed = true; return@withContext null }
            File(dir, "dce-build.txt").takeIf { it.exists() }?.let { emit("[i] build: ${it.readText().trim()}") }
            val out = mutableListOf<String>()
            val code = withTimeoutOrNull(90_000) { Native.exec(ctx, launcher, listOf("--version"), env(ctx)) { out += it } }
            if (code != 0 || out.none { it.isNotBlank() }) {
                val hint = when (code) {
                    null -> "timed out"
                    139, 11 -> "segfault - the runtime is probably .NET 9+, which crashes on Android (dotnet/runtime #111071); rebuild with .NET 8"
                    101 -> "libhostfxr.so could not be loaded (see message; 16 KB page-size or missing libs?)"
                    else -> "exit $code"
                }
                emit("[!] embedded C# exporter failed its self-test: $hint")
                out.take(6).forEach { emit("    $it") }
                failed = true; return@withContext null
            }
            emit("[i] embedded C# exporter OK: ${out.first { it.isNotBlank() }}")
            okMark.writeText(st)
        }
        cached = launcher
        launcher
    }

    /** Prints everything needed to debug the embedded runtime, then re-runs the self-test. */
    suspend fun diag(ctx: Context, emit: Emit) {
        failed = false; cached = null
        val page = runCatching { android.system.Os.sysconf(android.system.OsConstants._SC_PAGESIZE) }.getOrNull()
        emit("[i] device ABI ${Build.SUPPORTED_ABIS.joinToString()}, Android API ${Build.VERSION.SDK_INT}, targetSdk ${ctx.applicationInfo.targetSdkVersion}, page size $page")
        emit("[i] launcher ${Native.file(ctx, LAUNCHER)} exists=${Native.file(ctx, LAUNCHER).exists()}")
        emit("[i] runtime asset bundled=${bundled(ctx)}")
        val dir = rt(ctx)
        emit("[i] libssl bundled=${File(dir, "libssl.so").exists()}  system CA dir=${env(ctx)["SSL_CERT_DIR"]}")
        if (ready(ctx, emit, verbose = true) != null) emit("[i] C# engine ready")
    }
}

/** Android Keystore (AES-GCM) backed storage so tokens never touch disk in plaintext. */
object Vault {
    private const val ALIAS = "intelbox_vault"
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return g.generateKey()
    }
    private fun prefs(c: Context) = c.getSharedPreferences("vault", Context.MODE_PRIVATE)

    fun put(c: Context, name: String, value: String) {
        val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val ct = ci.doFinal(value.toByteArray())
        prefs(c).edit().putString(name, Base64.encodeToString(ci.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)).apply()
    }
    fun get(c: Context, name: String): String? = runCatching {
        val (iv, ct) = prefs(c).getString(name, null)!!.split(":")
        val ci = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP))) }
        String(ci.doFinal(Base64.decode(ct, Base64.NO_WRAP)))
    }.getOrNull()
    fun clear(c: Context, name: String) { prefs(c).edit().remove(name).apply() }
}
