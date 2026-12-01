package com.fightfiles.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.util.zip.ZipFile

fun zipListing(path: String): String {
    ZipFile(path).use { z ->
        val lines = mutableListOf<String>()
        val en = z.entries()
        while (en.hasMoreElements()) {
            val e = en.nextElement()
            lines += if (e.isDirectory) "${e.name}" else "${e.name}  —  ${formatSize(e.size)}"
            if (lines.size >= 2000) break
        }
        return lines.joinToString("\n").ifBlank { "архив пустой" }
    }
}

fun prettyJson(text: String): String {
    return try {
        when (val v = JSONTokener(text).nextValue()) {
            is JSONObject -> v.toString(2)
            is JSONArray -> v.toString(2)
            else -> text
        }
    } catch (e: Exception) {
        "невалидный JSON, показываю как есть\n\n$text"
    }
}

fun hexDump(path: String, limit: Int = 16 * 1024): String {
    val file = File(path)
    val size = minOf(file.length(), limit.toLong()).toInt()
    val buf = ByteArray(size)
    var total = 0
    file.inputStream().use { s ->
        while (total < size) {
            val n = s.read(buf, total, size - total)
            if (n <= 0) break
            total += n
        }
    }
    return buildString {
        var row = 0
        while (row < total) {
            append(String.format("%08X  ", row))
            for (i in 0 until 16) {
                if (row + i < total) append(String.format("%02X ", buf[row + i].toInt() and 0xFF))
                else append("   ")
            }
            append(" ")
            for (i in 0 until 16) {
                if (row + i < total) {
                    val b = buf[row + i].toInt() and 0xFF
                    append(if (b in 32..126) b.toChar() else '.')
                }
            }
            append('\n')
            row += 16
        }
        if (file.length() > limit) append("\n… показаны первые ${limit / 1024} КБ")
    }
}

@Composable
fun ArchiveViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) {
            runCatching { zipListing(item.path) }
                .getOrElse { "этот архив не открывается внутри приложения, жми НАРУЖУ" }
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = Bone
        )
    }
}

@Composable
fun JsonViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) { prettyJson(readHead(item.path)) }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = Bone
        )
    }
}

@Composable
fun HexViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) { hexDump(item.path) }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .horizontalScroll(rememberScrollState())
    ) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = Bone
        )
    }
}
