package com.kjota.spec

import android.content.Intent
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.kjota.spec.data.MediaItem
import com.kjota.spec.data.Message
import com.kjota.spec.data.SpecDb
import com.kjota.spec.service.MediaWatcherService
import com.kjota.spec.ui.Accent
import com.kjota.spec.ui.Bg
import com.kjota.spec.ui.Border
import com.kjota.spec.ui.Danger
import com.kjota.spec.ui.Ok
import com.kjota.spec.ui.Surface1
import com.kjota.spec.ui.SpecTheme
import com.kjota.spec.ui.TextMain
import com.kjota.spec.ui.TextSub
import com.kjota.spec.update.Updater
import com.kjota.spec.util.Perms
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SpecTheme { AppRoot() } }
    }
}

private fun fmt(ts: Long): String =
    android.text.format.DateFormat.format("dd MMM HH:mm", ts).toString()

@Composable
private fun resumeKey(): Int {
    var key by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) key++
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return key
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val tick = resumeKey()

    val notif = remember(tick) { Perms.notificationAccess(context) }
    val files = remember(tick) { Perms.allFiles(context) }

    // Arrancar el vigilante de multimedia cuando ya hay permiso de archivos.
    LaunchedEffect(files, tick) {
        if (files) {
            val svc = Intent(context, MediaWatcherService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    context.startForegroundService(svc) else context.startService(svc)
            } catch (_: Throwable) {
            }
        }
    }

    if (!notif || !files) {
        Onboarding(notif, files)
    } else {
        MainScaffold()
    }
}

@Composable
private fun Onboarding(notif: Boolean, files: Boolean) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().background(Bg).padding(22.dp)
    ) {
        Spacer(Modifier.height(18.dp))
        Text("Spec", color = TextMain, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            "Activa los permisos para empezar. La app lee solo tu propio telefono.",
            color = TextSub, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp)
        )
        Spacer(Modifier.height(20.dp))

        PermCard(
            "Acceso a notificaciones",
            "Para guardar el texto que llega",
            done = notif,
            action = "Activar"
        ) { Perms.openNotificationSettings(context) }

        Spacer(Modifier.height(12.dp))

        PermCard(
            "Acceso a archivos",
            "Para copiar fotos, videos y notas de voz",
            done = files,
            action = "Activar"
        ) { Perms.openAllFilesSettings(context) }

        Spacer(Modifier.height(12.dp))

        PermCard(
            "Bateria sin limite",
            "Para que no se detenga en segundo plano",
            done = false,
            action = "Abrir"
        ) { Perms.openBatterySettings(context) }

        Spacer(Modifier.height(18.dp))
        Text(
            "Todo queda guardado solo en este telefono. No se inicia sesion en ninguna cuenta.",
            color = TextSub, fontSize = 12.sp
        )
    }
}

@Composable
private fun PermCard(
    title: String,
    desc: String,
    done: Boolean,
    action: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .background(Surface1, RoundedCornerShape(16.dp))
            .border(1.dp, Border, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (done) {
            Text("Listo", color = Ok, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        } else {
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
            ) { Text(action, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun MainScaffold() {
    var tab by remember { mutableIntStateOf(0) }
    var sender by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Surface1) {
                NavItem(tab == 0, "Mensajes") { tab = 0; sender = null }
                NavItem(tab == 1, "Multimedia") { tab = 1 }
                NavItem(tab == 2, "Ajustes") { tab = 2 }
            }
        }
    ) { inner ->
        Box(Modifier.padding(inner).fillMaxSize().background(Bg)) {
            when (tab) {
                0 -> if (sender == null) MessagesScreen { sender = it }
                else ConversationScreen(sender!!) { sender = null }
                1 -> MediaScreen()
                else -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun MiniSwitch(on: Boolean) {
    val track = if (on) Ok else Danger
    Box(
        Modifier.width(34.dp).height(18.dp)
            .background(track, RoundedCornerShape(999.dp))
            .padding(2.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.size(14.dp).background(Color(0xFFF5F5F7), CircleShape))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavItem(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { MiniSwitch(selected) },
        label = { Text(label, fontSize = 11.sp) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Accent,
            selectedTextColor = TextMain,
            unselectedIconColor = TextSub,
            unselectedTextColor = TextSub,
            indicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun Header(title: String) {
    Text(
        title, color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp)
    )
}

@Composable
private fun MessagesScreen(onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val db = remember { SpecDb(context) }
    val tick = resumeKey()
    val messages by produceState(initialValue = emptyList<Message>(), tick) {
        value = withContext(Dispatchers.IO) { db.recentMessages() }
    }
    // Ultimo mensaje por remitente
    val latest = LinkedHashMap<String, Message>()
    for (m in messages) if (!latest.containsKey(m.sender)) latest[m.sender] = m

    Column(Modifier.fillMaxSize()) {
        Header("Mensajes")
        HeaderStatus()
        if (latest.isEmpty()) {
            EmptyHint("Aun no hay mensajes guardados.\nLlegaran apenas recibas uno por WhatsApp.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(latest.values.toList()) { m ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onOpen(m.sender) }.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(m.sender)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.sender, color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(m.text, color = TextSub, fontSize = 13.sp, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
                        }
                        Text(fmt(m.timestamp), color = TextSub, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationScreen(sender: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { SpecDb(context) }
    var refresh by remember { mutableIntStateOf(0) }
    val msgs by produceState(initialValue = emptyList<Message>(), sender, refresh) {
        value = withContext(Dispatchers.IO) { db.messagesBySender(sender) }
    }
    val selected = remember { mutableStateListOf<Long>() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected.isEmpty()) {
                Text("<", color = TextMain, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onBack() }.padding(end = 14.dp))
                Text(sender, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            } else {
                Text("${selected.size} seleccionados", color = TextMain, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("Eliminar", color = Danger, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        val ids = selected.toList()
                        scope.launch {
                            withContext(Dispatchers.IO) { db.deleteMessages(ids) }
                            selected.clear()
                            refresh++
                        }
                    })
            }
        }
        if (selected.isEmpty() && msgs.isNotEmpty()) {
            Text(
                "Toca un mensaje para seleccionarlo y luego Eliminar.",
                color = TextSub, fontSize = 11.sp,
                modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
            )
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            items(msgs) { m ->
                val isSel = selected.contains(m.id)
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .background(if (isSel) Color(0x33FF7A00) else Surface1, RoundedCornerShape(14.dp))
                        .border(1.dp, if (isSel) Accent else Border, RoundedCornerShape(14.dp))
                        .clickable { if (isSel) selected.remove(m.id) else selected.add(m.id) }
                        .padding(12.dp)
                ) {
                    if (m.author.isNotEmpty() && m.author != sender) {
                        Text(m.author, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 3.dp))
                    }
                    Text(m.text, color = TextMain, fontSize = 14.sp)
                    Text(fmt(m.timestamp), color = TextSub, fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp).align(Alignment.End))
                }
            }
        }
    }
}

@Composable
private fun MediaScreen() {
    val context = LocalContext.current
    val db = remember { SpecDb(context) }
    var sub by remember { mutableIntStateOf(0) } // 0 voz,1 fotos,2 video
    val tick = resumeKey()
    val type = when (sub) { 0 -> "voice"; 1 -> "image"; else -> "video" }
    val list by produceState(initialValue = emptyList<MediaItem>(), sub, tick) {
        value = withContext(Dispatchers.IO) {
            if (sub == 0) db.media("voice") + db.media("audio") else db.media(type)
        }
    }
    val player = remember { MediaPlayer() }
    DisposableEffect(Unit) { onDispose { try { player.release() } catch (_: Throwable) {} } }

    Column(Modifier.fillMaxSize()) {
        Header("Multimedia")
        HeaderStatus()
        Row(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Chip("Notas de voz", sub == 0) { sub = 0 }
            Spacer(Modifier.width(8.dp))
            Chip("Fotos", sub == 1) { sub = 1 }
            Spacer(Modifier.width(8.dp))
            Chip("Video", sub == 2) { sub = 2 }
        }
        if (list.isEmpty()) {
            EmptyHint("Aun no hay archivos de este tipo.\nSe guardan solos cuando los recibas.")
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                items(list) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp)
                            .background(Surface1, RoundedCornerShape(14.dp))
                            .border(1.dp, Border, RoundedCornerShape(14.dp))
                            .clickable {
                                when (item.type) {
                                    "video" -> openExternal(context, item.path, "video/*")
                                    "image" -> openExternal(context, item.path, "image/*")
                                    else -> try {
                                        player.reset()
                                        player.setDataSource(item.path)
                                        player.prepare()
                                        player.start()
                                    } catch (_: Throwable) {}
                                }
                            }
                            .padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(44.dp).background(Accent, CircleShape), contentAlignment = Alignment.Center) {
                            Text("▶", color = Bg, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(fileLabel(item), color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(fmt(item.timestamp), color = TextSub, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun fileLabel(item: MediaItem): String {
    val name = item.path.substringAfterLast('/')
    return name
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var crash by remember {
        mutableStateOf(
            runCatching {
                val f = File(context.getExternalFilesDir(null), "crash.txt")
                if (f.exists()) f.readText() else ""
            }.getOrDefault("")
        )
    }
    var progress by remember { mutableStateOf<Int?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val diag = remember {
        val base = Environment.getExternalStorageDirectory()
        fun info(sub: String): String {
            val d = File(base, "Android/media/com.whatsapp/WhatsApp/Media/$sub")
            if (!d.exists()) return "carpeta no existe"
            val n = runCatching {
                d.walkTopDown().maxDepth(3).filter { it.isFile }.take(5000).count()
            }.getOrDefault(-1)
            return if (n < 0) "sin acceso" else "$n archivos"
        }
        listOf(
            "Notas de voz" to info("WhatsApp Voice Notes"),
            "Fotos" to info("WhatsApp Images"),
            "Video" to info("WhatsApp Video")
        )
    }

    Column(Modifier.fillMaxSize()) {
        Header("Ajustes")
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (crash.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Surface1, RoundedCornerShape(14.dp))
                        .border(1.dp, Danger, RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text("Ultimo error detectado", color = Danger, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(crash.take(900), color = TextSub, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching { File(context.getExternalFilesDir(null), "crash.txt").delete() }
                            crash = ""
                        },
                        modifier = Modifier.padding(top = 8.dp)
                    ) { Text("Borrar", color = TextMain) }
                }
                Spacer(Modifier.height(18.dp))
            }
            SectionLabel("APPS VIGILADAS")
            InfoCard("WhatsApp y WhatsApp Business", "Se guardan los mensajes y la multimedia de ambos.")
            Spacer(Modifier.height(18.dp))

            SectionLabel("PERMISOS")
            StatusRow("Acceso a notificaciones", Perms.notificationAccess(context))
            StatusRow("Acceso a archivos", Perms.allFiles(context))
            StatusRow("Permiso para instalar", Perms.canInstall(context))
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { Perms.openInstallSettings(context) }) {
                Text("Permitir instalar actualizaciones", color = TextMain)
            }
            Spacer(Modifier.height(18.dp))

            SectionLabel("DIAGNOSTICO (carpetas de WhatsApp)")
            diag.forEach { (k, v) ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(k, color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Text(v, color = if (v.endsWith("archivos")) Ok else Danger, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(18.dp))

            SectionLabel("ACTUALIZACION")
            InfoCard("Version actual", BuildConfig.VERSION_NAME)
            Spacer(Modifier.height(10.dp))
            UpdateButton(progress, busy) {
                busy = true
                status = ""
                scope.launch {
                    val res = withContext(Dispatchers.IO) { Updater.check() }
                    when {
                        res.error != null -> { status = "No se pudo comprobar (${res.error})"; busy = false }
                        !res.updateAvailable -> { status = "Ya tienes la ultima version."; busy = false }
                        else -> {
                            status = "Nueva version ${res.remoteVersion}"
                            progress = 0
                            val apk = withContext(Dispatchers.IO) {
                                Updater.downloadApk(context) { p -> mainHandler.post { progress = p } }
                            }
                            progress = null
                            busy = false
                            if (apk == null) status = "No se pudo descargar."
                            else { status = "Instalando..."; Updater.install(context, apk) }
                        }
                    }
                }
            }
            if (status.isNotEmpty()) {
                Text(status, color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
            Text(
                "Se descarga sola desde GitHub y se instala sin reinstalar a mano.",
                color = TextSub, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp)
            )
        }
    }
}

@Composable
private fun SectionLabel(t: String) {
    Text(t, color = TextSub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 9.dp, top = 2.dp))
}

@Composable
private fun InfoCard(title: String, value: String) {
    Column(
        Modifier.fillMaxWidth().background(Surface1, RoundedCornerShape(14.dp))
            .border(1.dp, Border, RoundedCornerShape(14.dp)).padding(15.dp)
    ) {
        Text(title, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, color = TextSub, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextMain, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(if (ok) "Activo" else "Falta", color = if (ok) Ok else TextSub, fontSize = 12.5f.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Accent else Surface1
    val fg = if (selected) Bg else TextMain
    Box(
        Modifier.background(bg, RoundedCornerShape(999.dp))
            .border(1.dp, if (selected) Accent else Border, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) { Text(label, color = fg, fontSize = 12.5f.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun Avatar(name: String) {
    val initials = name.trim().take(2).uppercase()
    Box(Modifier.size(46.dp).background(Color(0xFF2A2A31), CircleShape), contentAlignment = Alignment.Center) {
        Text(initials, color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = TextSub, fontSize = 13.sp, modifier = Modifier.padding(32.dp))
    }
}

@Composable
private fun HeaderStatus() {
    val context = LocalContext.current
    val notifOn = Perms.notificationAccess(context)
    val base = Environment.getExternalStorageDirectory()
    val wa = runCatching { File(base, "Android/media/com.whatsapp/WhatsApp/Media").exists() }.getOrDefault(false)
    val wb = runCatching { File(base, "Android/media/com.whatsapp.w4b/WhatsApp/Media").exists() }.getOrDefault(false)
    val apps = buildList {
        if (wa) add("WhatsApp")
        if (wb) add("Business")
    }.joinToString(" · ").ifEmpty { "WhatsApp" }
    Row(
        Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).background(if (notifOn) Ok else Danger, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(
            if (notifOn) "Escuchando $apps" else "Sin acceso a notificaciones",
            color = if (notifOn) Ok else Danger, fontSize = 12.sp
        )
    }
}

@Composable
private fun UpdateButton(progress: Int?, busy: Boolean, onClick: () -> Unit) {
    val label = when {
        progress != null -> "Descargando ${progress.coerceIn(0, 100)}%"
        busy -> "Buscando..."
        else -> "Buscar actualizacion"
    }
    val clickable = progress == null && !busy
    Box(
        Modifier.fillMaxWidth().height(50.dp)
            .background(if (progress != null) Surface1 else Accent, RoundedCornerShape(12.dp))
            .border(1.dp, Accent, RoundedCornerShape(12.dp))
            .then(if (clickable) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (progress != null) {
            Box(
                Modifier.align(Alignment.CenterStart)
                    .fillMaxWidth(progress.coerceIn(0, 100) / 100f)
                    .height(50.dp)
                    .background(Accent, RoundedCornerShape(12.dp))
            )
        }
        Text(
            label,
            color = if (progress != null) TextMain else Bg,
            fontSize = 14.5f.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun openExternal(context: android.content.Context, path: String, mime: String) {
    try {
        val f = File(path)
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(i)
    } catch (_: Throwable) {
    }
}
