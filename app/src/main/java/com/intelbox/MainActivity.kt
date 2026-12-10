package com.intelbox

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

class Field(val key: String, val label: String, val default: String = "", val options: List<String>? = null, val toggle: Boolean = false, val secret: Boolean = false, val remember: Boolean = false)
class Tool(val title: String, val desc: String, val icon: ImageVector, val fields: List<Field>, val run: suspend (Map<String, String>, Context, Emit) -> Unit)

private fun dceArgs(v: Map<String, String>, ctx: Context): List<String> {
    val cmd = v["cmd"]!!
    val a = mutableListOf(cmd)
    if (cmd != "guide") a += listOf("-t", v["tok"]!!.trim())
    val id = v["id"]!!.trim()
    when (cmd) { "channels", "exportguild" -> if (id.isNotEmpty()) a += listOf("-g", id); "export" -> if (id.isNotEmpty()) a += listOf("-c", id) }
    if (cmd.startsWith("export")) {
        a += listOf("-f", v["fmt"]!!, "-o", ctx.getExternalFilesDir("dce")!!.path + "/")
        if (v["after"]!!.isNotBlank()) a += listOf("--after", v["after"]!!.trim())
        if (v["before"]!!.isNotBlank()) a += listOf("--before", v["before"]!!.trim())
    }
    if (cmd == "channels" || cmd == "exportguild" || cmd == "exportall") a += listOf("--include-vc", v["vc"]!!)
    a += v["extra"]!!.split(" ").filter { it.isNotBlank() }
    return a
}

val tools = listOf(
    Tool("Sherlock", "Username = original sherlock-project. Email (holehe) and phone (phonenumbers + ignorant) are Intelbox additions, not part of sherlock-project.", Icons.Default.Person,
        listOf(Field("mode", "Mode", "username", listOf("username", "email (addition)", "phone (addition)")),
            Field("q", "Username(s) / email / phone (+33612345678 or national number)"),
            Field("cc", "Country code (phone, only if the number has no +)"), Field("s", "Only sites (--site, username mode)"),
            Field("n", "Include NSFW (--nsfw)", "false", toggle = true), Field("o", "Only used (email/phone)", "false", toggle = true))) { v, c, e ->
        when {
            v["mode"]!!.startsWith("email") -> Py.call(c, "holehe", v["q"]!!.trim(), v["o"] == "true", emit = e)
            v["mode"]!!.startsWith("phone") -> Py.call(c, "phone", v["q"]!!.trim(), v["cc"]!!.trim(), v["o"] == "true", emit = e)
            else -> Py.call(c, "sherlock", v["q"]!!, v["n"] == "true", v["s"]!!, emit = e)
        } },
    Tool("holehe", "Check whether an email is registered on 120+ sites (original holehe modules).", Icons.Default.Email,
        listOf(Field("e", "Email"), Field("o", "Only used (--only-used)", "false", toggle = true))) { v, c, e ->
        Py.call(c, "holehe", v["e"]!!.trim(), v["o"] == "true", emit = e) },
    Tool("GHunt", "Original GHunt v2. Paste base64 creds from the GHunt Companion extension and run 'login' once (menu option 2 is chosen for you). Run 'selftest' to see which dependencies import on this device.", Icons.Default.Lock,
        listOf(Field("cmd", "Command", "email", listOf("email", "gaia", "drive", "geolocate", "spiderdal", "login", "selftest")),
            Field("t", "Email / Gaia ID / Drive URL / BSSID, or base64 creds for login", remember = false),
            Field("j", "JSON output (--json, email/gaia/drive)", "false", toggle = true))) { v, c, e ->
        if (v["cmd"] == "selftest") Py.call(c, "selftest", emit = e)
        else if (v["cmd"] == "login") Py.call(c, "ghunt_login", v["t"]!!, Py.home(c), emit = e)
        else Py.call(c, "ghunt", v["cmd"]!!, v["t"]!!, v["j"] == "true", Py.home(c), emit = e) },
    Tool("DiscordChatExporter", "User or bot token (auto-detected). Engine auto = embedded original C# build if it passes its self-test, else a bundled libdce.so, else the built-in Kotlin exporter. User tokens violate Discord's ToS.", Icons.Default.Info,
        listOf(Field("tok", "Token (-t) — user or bot", secret = true, remember = true),
            Field("cmd", "Command", "guilds", listOf("guilds", "channels", "dm", "export", "exportdm", "exportguild", "exportall", "guide", "diag")),
            Field("eng", "Engine", "auto", listOf("auto", "csharp", "kotlin")),
            Field("id", "Guild ID (-g) or Channel ID (-c)"),
            Field("fmt", "Format (-f)", "HtmlDark", listOf("HtmlDark", "HtmlLight", "PlainText", "Csv", "Json")),
            Field("after", "--after (date or ID)"), Field("before", "--before (date or ID)"),
            Field("vc", "Include voice-channel chats (--include-vc)", "true", toggle = true),
            Field("extra", "Extra raw CLI args (C# / libdce engines only). Command diag = explain why C# is/isn't available"))) { v, c, e ->
        val eng = v["eng"] ?: "auto"
        if (v["cmd"] == "diag") Dotnet.diag(c, e)
        else if (v["cmd"] == "guide" || eng == "kotlin") DiscordExporter.run(c, v, e)
        else {
            val args = dceArgs(v, c)
            val cs = Dotnet.ready(c, e, verbose = eng == "csharp")
            when {
                cs != null -> Native.exec(c, cs, args, Dotnet.env(c), e).let { code -> e("[exit $code]  output: ${c.getExternalFilesDir("dce")!!.path}") }
                Native.file(c, "libdce.so").exists() -> Native.run(c, "libdce.so", args, e)
                eng == "csharp" -> e("[!] C# engine unavailable in this build (see README, DiscordChatExporter). Switch Engine to auto or kotlin.")
                else -> DiscordExporter.run(c, v, e)
            }
        } },
    Tool("Findomain", "The original Rust Findomain (54 passive sources) running natively.", Icons.Default.Search,
        listOf(Field("t", "Target domain (-t)"), Field("r", "Resolved only (-r)", "false", toggle = true), Field("i", "Show IPs (-i)", "false", toggle = true),
            Field("q", "Quiet (-q)", "false", toggle = true), Field("th", "--threads"), Field("ex", "--exclude-sources (e.g. wayback,commoncrawl)"),
            Field("extra", "Extra raw CLI args (e.g. --help, --source-budget 60)"))) { v, c, e ->
        val a = mutableListOf("-t", v["t"]!!.trim())
        if (v["r"] == "true") a += "-r"; if (v["i"] == "true") a += "-i"; if (v["q"] == "true") a += "-q"
        if (v["th"]!!.isNotBlank()) a += listOf("--threads", v["th"]!!.trim())
        if (v["ex"]!!.isNotBlank()) a += listOf("--exclude-sources", v["ex"]!!.trim())
        a += v["extra"]!!.split(" ").filter { it.isNotBlank() }
        Native.run(c, "libfindomain.so", a, e) },
    Tool("CrossLinked", "Original CrossLinked (pip package): LinkedIn name enumeration via search engines.", Icons.Default.Share,
        listOf(Field("c", "Company name (as on LinkedIn)"), Field("f", "Format (-f)", "{first}.{last}@domain.com"),
            Field("se", "Search engine (--search)", "google,bing", listOf("google,bing", "google", "bing")),
            Field("t", "Timeout (-t)", "15"), Field("j", "Jitter (-j)", "1"))) { v, c, e ->
        Py.call(c, "crosslinked", v["c"]!!, v["f"]!!, v["se"]!!, v["t"]!!.toIntOrNull() ?: 15, v["j"]!!.toIntOrNull() ?: 1, Py.home(c), emit = e) },
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { IntelboxTheme { App() } }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IntelboxTheme(content: @Composable () -> Unit) {
    val cs = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFF5CF2D6), onPrimary = Color(0xFF00382F), primaryContainer = Color(0xFF0B4F46),
        secondary = Color(0xFFFFC857), secondaryContainer = Color(0xFF5A4300), tertiary = Color(0xFF8AB4FF), tertiaryContainer = Color(0xFF173B7A),
        background = Color(0xFF06141F), surface = Color(0xFF06141F), surfaceVariant = Color(0xFF14262F))
    else lightColorScheme(primary = Color(0xFF00796B), primaryContainer = Color(0xFFB8F5EA), secondary = Color(0xFF8A5F00), secondaryContainer = Color(0xFFFFE2A3),
        tertiary = Color(0xFF3D5AFE), tertiaryContainer = Color(0xFFDDE3FF))
    MaterialExpressiveTheme(colorScheme = cs, motionScheme = MotionScheme.expressive(), content = content)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun App() {
    var cur by remember { mutableStateOf<Tool?>(null) }
    BackHandler(cur != null) { cur = null }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(Modifier.nestedScroll(scroll.nestedScrollConnection), topBar = {
        LargeFlexibleTopAppBar(title = { Text(cur?.title ?: "Intelbox", fontWeight = FontWeight.Bold) },
            subtitle = { if (cur == null) Text("OSINT toolkit") }, scrollBehavior = scroll)
    }) { pad ->
        val t = cur
        if (t == null) {
            val containers = listOf(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.tertiaryContainer)
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.padding(pad), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(tools) { i, tool ->
                    Card(Modifier.fillMaxWidth().clickable { cur = tool }, shape = RoundedCornerShape(if (i % 2 == 0) 36.dp else 20.dp),
                        colors = CardDefaults.cardColors(containerColor = containers[i % 3])) {
                        Column(Modifier.padding(18.dp)) {
                            Box(Modifier.size(52.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.surface), Alignment.Center) {
                                Icon(tool.icon, null, tint = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(tool.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(tool.desc, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        } else ToolScreen(t, pad)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolScreen(t: Tool, pad: PaddingValues) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val vals = remember(t) { mutableStateMapOf<String, String>().apply { t.fields.forEach { put(it.key, it.default) } } }
    val out = remember(t) { mutableStateListOf<String>() }
    LaunchedEffect(t) { t.fields.filter { it.remember }.forEach { f -> Vault.get(ctx, "${t.title}.${f.key}")?.let { vals[f.key] = it } } }
    var running by remember(t) { mutableStateOf(false) }
    var job by remember(t) { mutableStateOf<Job?>(null) }
    Column(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(t.desc, style = MaterialTheme.typography.bodyMedium)
        Column(Modifier.weight(0.55f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            t.fields.forEach { f ->
                when {
                    f.toggle -> Row(verticalAlignment = Alignment.CenterVertically) { Text(f.label, Modifier.weight(1f)); Switch(vals[f.key] == "true", { vals[f.key] = it.toString() }) }
                    f.options != null -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        f.options.forEach { o -> FilterChip(vals[f.key] == o, { vals[f.key] = o }, { Text(o) }) }
                    }
                    else -> OutlinedTextField(vals[f.key] ?: "", { vals[f.key] = it }, Modifier.fillMaxWidth(), label = { Text(f.label) }, singleLine = true, shape = RoundedCornerShape(20.dp),
                        visualTransformation = if (f.secret) PasswordVisualTransformation() else VisualTransformation.None)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                if (running) { job?.cancel(); return@Button }
                out.clear(); running = true
                t.fields.filter { it.remember }.forEach { f -> vals[f.key]?.takeIf { it.isNotBlank() }?.let { Vault.put(ctx, "${t.title}.${f.key}", it) } }
                job = scope.launch(Dispatchers.Main) {
                    try { withContext(Dispatchers.Default) { t.run(vals.toMap(), ctx) { s -> scope.launch(Dispatchers.Main) { out.add(s) } } } }
                    catch (e: CancellationException) { out.add("[!] Stopped") }
                    catch (e: Exception) { out.add("[!] ${e.message}") }
                    finally { running = false }
                }
            }, shapes = ButtonDefaults.shapes()) { Text(if (running) "Stop" else "Run") }
            OutlinedButton(onClick = {
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, out.joinToString("\n")), "Share results"))
            }, enabled = out.isNotEmpty(), shapes = ButtonDefaults.shapes()) { Text("Share") }
            if (running) LoadingIndicator(Modifier.size(40.dp))
        }
        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn { items(out) { Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) } }
        }
    }
}
