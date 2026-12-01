package com.fightfiles.app

import android.media.MediaMetadataRetriever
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun mediaMeta(path: String): String {
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(path)
        fun k(id: Int): String? = r.extractMetadata(id)
        buildString {
            appendLine("название: ${k(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: "—"}")
            appendLine("исполнитель: ${k(MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: "—"}")
            appendLine("альбом: ${k(MediaMetadataRetriever.METADATA_KEY_ALBUM) ?: "—"}")
            appendLine("жанр: ${k(MediaMetadataRetriever.METADATA_KEY_GENRE) ?: "—"}")
            k(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { ms ->
                appendLine("длительность: ${ms / 60000} мин ${(ms % 60000) / 1000} с")
            }
            val w = k(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val h = k(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            if (w != null && h != null) appendLine("разрешение: ${w}x$h")
            k(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let {
                appendLine("битрейт: ${it / 1000} кбит/с")
            }
        }
    } catch (e: Exception) {
        "метаданные не прочитались"
    } finally {
        r.release()
    }
}

fun exifMeta(path: String): String {
    return try {
        val e = ExifInterface(path)
        fun a(tag: String): String = e.getAttribute(tag) ?: "—"
        buildString {
            appendLine("дата съёмки: ${a(ExifInterface.TAG_DATETIME_ORIGINAL)}")
            appendLine("камера: ${a(ExifInterface.TAG_MAKE)} ${a(ExifInterface.TAG_MODEL)}")
            appendLine("размер: ${a(ExifInterface.TAG_IMAGE_WIDTH)} x ${a(ExifInterface.TAG_IMAGE_LENGTH)}")
            e.latLong?.let { appendLine("координаты: ${it[0]}, ${it[1]}") }
        }
    } catch (ex: Exception) {
        "EXIF не найден"
    }
}

fun generalMeta(item: FileItem): String {
    val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(item.modified))
    return buildString {
        appendLine("имя: ${item.name}")
        appendLine("размер: ${formatSize(item.size)}")
        appendLine("изменён: $date")
        appendLine("путь: ${item.path}")
    }
}

@Composable
fun MetaViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) {
            val specific = when (item.kind) {
                FileItem.Kind.AUDIO, FileItem.Kind.VIDEO -> mediaMeta(item.path)
                FileItem.Kind.IMAGE -> exifMeta(item.path)
                else -> ""
            }
            generalMeta(item) + "\n" + specific
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = Bone)
    }
}

private fun androidx.compose.ui.text.AnnotatedString.Builder.appendInline(s: String) {
    s.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Bone)) { append(part) }
        } else {
            append(part)
        }
    }
}

fun renderMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    text.lines().forEach { line ->
        when {
            line.startsWith("# ") -> withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = Bone)) {
                append(line.drop(2))
            }
            line.startsWith("## ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Bone)) {
                append(line.drop(3))
            }
            line.startsWith("### ") -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Bone)) {
                append(line.drop(4))
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                append("  •  ")
                appendInline(line.drop(2))
            }
            else -> appendInline(line)
        }
        append("\n")
    }
}

@Composable
fun MarkdownViewer(item: FileItem) {
    val text by produceState(AnnotatedString("загрузка..."), item.path) {
        value = withContext(Dispatchers.IO) { renderMarkdown(readHead(item.path)) }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = Bone)
    }
}
