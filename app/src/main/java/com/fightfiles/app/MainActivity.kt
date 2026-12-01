package com.fightfiles.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class FileItem(
    val name: String,
    val path: String,
    val size: Long,
    val kind: Kind,
    val modified: Long = 0L
) {
    enum class Kind(val label: String) {
        FOLDER("DIR"),
        AUDIO("MP3"),
        VIDEO("MP4"),
        IMAGE("IMG"),
        PDF("PDF"),
        TEXT("TXT"),
        DOCUMENT("DOC"),
        SHEET("XLS"),
        WEB("WEB"),
        FONT("AA"),
        EBOOK("EPUB"),
        APK("APK"),
        ARCHIVE("ZIP"),
        OTHER("FILE")
    }
}

enum class Group(val label: String) {
    ALL("ВСЕ"),
    MEDIA("МЕДИА"),
    IMAGES("ФОТО"),
    DOCS("ДОКИ"),
    OTHER("ПРОЧЕЕ");

    fun matches(k: FileItem.Kind): Boolean {
        if (k == FileItem.Kind.FOLDER) return true
        return when (this) {
            ALL -> true
            MEDIA -> k == FileItem.Kind.AUDIO || k == FileItem.Kind.VIDEO
            IMAGES -> k == FileItem.Kind.IMAGE
            DOCS -> k in setOf(
                FileItem.Kind.PDF, FileItem.Kind.DOCUMENT, FileItem.Kind.SHEET,
                FileItem.Kind.EBOOK, FileItem.Kind.TEXT, FileItem.Kind.WEB
            )
            OTHER -> k in setOf(
                FileItem.Kind.FONT, FileItem.Kind.APK, FileItem.Kind.ARCHIVE, FileItem.Kind.OTHER
            )
        }
    }
}

enum class SortMode(val label: String) { NAME("ИМЯ"), DATE("ДАТА"), SIZE("РАЗМЕР") }

fun kindOf(name: String): FileItem.Kind {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "mp3", "m4a", "wav", "ogg", "flac", "aac", "opus" -> FileItem.Kind.AUDIO
        "mp4", "mkv", "webm", "3gp", "mov", "avi" -> FileItem.Kind.VIDEO
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> FileItem.Kind.IMAGE
        "pdf" -> FileItem.Kind.PDF
        "txt", "md", "json", "log", "xml", "kt", "java", "py", "js", "ts", "css",
        "srt", "vtt", "yaml", "yml", "ini", "gradle", "sh", "c", "cpp", "h", "go",
        "rs", "sql", "php", "rb", "swift", "kts", "properties" -> FileItem.Kind.TEXT
        "docx", "pptx" -> FileItem.Kind.DOCUMENT
        "xlsx", "csv", "tsv" -> FileItem.Kind.SHEET
        "html", "htm", "svg" -> FileItem.Kind.WEB
        "ttf", "otf" -> FileItem.Kind.FONT
        "epub" -> FileItem.Kind.EBOOK
        "apk" -> FileItem.Kind.APK
        "zip", "rar", "7z", "tar", "gz", "jar" -> FileItem.Kind.ARCHIVE
        else -> FileItem.Kind.OTHER
    }
}

fun listDir(dir: File): List<FileItem> {
    return (dir.listFiles() ?: emptyArray())
        .filter { !it.name.startsWith(".") }
        .map {
            if (it.isDirectory) FileItem(it.name, it.absolutePath, 0L, FileItem.Kind.FOLDER, it.lastModified())
            else FileItem(it.name, it.absolutePath, it.length(), kindOf(it.name), it.lastModified())
        }
}

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}

fun shareFile(context: Context, item: FileItem) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(item.path))
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeOf(item.name)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться"))
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FightFilesTheme {
                App()
            }
        }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val root = Environment.getExternalStorageDirectory()

    var granted by remember { mutableStateOf(false) }
    var dir by remember { mutableStateOf(root) }
    var files by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var refresh by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var group by remember { mutableStateOf(Group.ALL) }
    var sort by remember { mutableStateOf(SortMode.NAME) }
    var opened by remember { mutableStateOf<FileItem?>(null) }
    var menuFor by remember { mutableStateOf<FileItem?>(null) }
    var renameFor by remember { mutableStateOf<FileItem?>(null) }
    var deleteFor by remember { mutableStateOf<FileItem?>(null) }
    var newName by remember { mutableStateOf("") }

    val legacyPicker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) Toast.makeText(context, "Нет доступа к файлам", Toast.LENGTH_LONG).show()
    }

    val allFilesPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        granted = Environment.isExternalStorageManager()
        if (!granted) Toast.makeText(context, "Без доступа ко всем файлам список пустой", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Environment.isExternalStorageManager()) {
                granted = true
            } else {
                allFilesPicker.launch(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        } else {
            legacyPicker.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    LaunchedEffect(granted, dir, refresh) {
        if (granted) files = withContext(Dispatchers.IO) { listDir(dir) }
    }

    BackHandler(enabled = opened != null || dir != root) {
        when {
            opened != null -> opened = null
            dir != root -> dir = dir.parentFile ?: root
        }
    }

    val shown = files
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .filter { group.matches(it.kind) }
        .let { list ->
            when (sort) {
                SortMode.NAME -> list.sortedBy { it.name.lowercase() }
                SortMode.DATE -> list.sortedByDescending { it.modified }
                SortMode.SIZE -> list.sortedByDescending { it.size }
            }
        }
        .sortedByDescending { it.kind == FileItem.Kind.FOLDER }

    Box(modifier = Modifier.fillMaxSize().background(Ink)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Text(text = "Splinter", style = MaterialTheme.typography.headlineLarge, color = Bone)
            Text(
                text = "первое правило: ты видишь всё",
                style = MaterialTheme.typography.bodyMedium,
                color = Dim
            )
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (dir == root) "/ корень" else "/ ${dir.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = Bone,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (dir != root) {
                    TextButton(onClick = { dir = dir.parentFile ?: root }) {
                        Text("ВВЕРХ", style = MaterialTheme.typography.labelSmall, color = Blood)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            SearchBar(query = query, onChange = { query = it })
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Group.values().forEach { g ->
                    Chip(label = g.label, selected = g == group) { group = g }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "сорт:",
                    style = MaterialTheme.typography.labelSmall,
                    color = Dim,
                    modifier = Modifier.padding(top = 7.dp)
                )
                SortMode.values().forEach { s ->
                    Chip(label = s.label, selected = s == sort) { sort = s }
                }
                Text(
                    text = "${shown.size} шт.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Dim,
                    modifier = Modifier.padding(top = 7.dp, start = 8.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.path }) { item ->
                    FileRow(
                        item = item,
                        onClick = {
                            if (item.kind == FileItem.Kind.FOLDER) dir = File(item.path)
                            else opened = item
                        },
                        onLongClick = { menuFor = item }
                    )
                }
            }
        }

        opened?.let { item ->
            Viewer(item = item, onClose = { opened = null })
        }
    }

    menuFor?.let { t ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            containerColor = CardBg,
            title = { Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Bone) },
            text = {
                Column {
                    TextButton(onClick = { newName = t.name; renameFor = t; menuFor = null }) {
                        Text("ПЕРЕИМЕНОВАТЬ", color = Bone)
                    }
                    if (t.kind != FileItem.Kind.FOLDER) {
                        TextButton(onClick = { shareFile(context, t); menuFor = null }) {
                            Text("ПОДЕЛИТЬСЯ", color = Bone)
                        }
                    }
                    TextButton(onClick = { deleteFor = t; menuFor = null }) {
                        Text("УДАЛИТЬ", color = Blood)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { menuFor = null }) { Text("ОТМЕНА", color = Dim) }
            }
        )
    }

    renameFor?.let { t ->
        AlertDialog(
            onDismissRequest = { renameFor = null },
            containerColor = CardBg,
            title = { Text("Новое имя", color = Bone) },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = File(File(t.path).parentFile, newName)
                    if (newName.isNotBlank() && File(t.path).renameTo(target)) {
                        refresh++
                    } else {
                        Toast.makeText(context, "Не получилось переименовать", Toast.LENGTH_SHORT).show()
                    }
                    renameFor = null
                }) { Text("ОК", color = Blood) }
            },
            dismissButton = {
                TextButton(onClick = { renameFor = null }) { Text("ОТМЕНА", color = Dim) }
            }
        )
    }

    deleteFor?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            containerColor = CardBg,
            title = { Text("Удалить навсегда?", color = Bone) },
            text = { Text(t.name, color = Dim, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { File(t.path).deleteRecursively() }
                        refresh++
                    }
                    deleteFor = null
                }) { Text("УДАЛИТЬ", color = Blood) }
            },
            dismissButton = {
                TextButton(onClick = { deleteFor = null }) { Text("ОТМЕНА", color = Dim) }
            }
        )
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) Bone else Dim,
        modifier = Modifier
            .background(if (selected) Blood else CardBg, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
fun SearchBar(query: String, onChange: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CardBg,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SurfaceHi, RoundedCornerShape(14.dp))
    ) {
        BasicTextField(
            value = query,
            onValueChange = onChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Bone),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text("поиск по названию", color = Dim, style = MaterialTheme.typography.bodyLarge)
                }
                inner()
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(item: FileItem, onClick: () -> Unit, onLongClick: () -> Unit) {
    val isPlain = item.kind == FileItem.Kind.OTHER ||
        item.kind == FileItem.Kind.ARCHIVE ||
        item.kind == FileItem.Kind.FOLDER
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(CardBg, RoundedCornerShape(14.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isPlain) SurfaceHi else Blood,
            modifier = Modifier.size(44.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = item.kind.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Bone,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(Modifier.size(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = Bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.kind == FileItem.Kind.FOLDER) "папка" else formatSize(item.size),
                style = MaterialTheme.typography.bodyMedium,
                color = Dim
            )
        }
    }
}
