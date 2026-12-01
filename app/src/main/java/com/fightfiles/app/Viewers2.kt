package com.fightfiles.app

import android.webkit.WebView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private fun extOf(name: String) = name.substringAfterLast('.', "").lowercase()

@Composable
fun OfficeViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) {
            when (extOf(item.name)) {
                "docx" -> docxText(item.path)
                "pptx" -> pptxText(item.path)
                else -> "формат не поддержан"
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Bone
        )
    }
}

@Composable
fun SheetViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) {
            when (extOf(item.name)) {
                "xlsx" -> xlsxText(item.path)
                else -> csvPreview(readHead(item.path))
            }
        }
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
fun WebViewer(item: FileItem) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = false
                settings.allowFileAccess = true
                setBackgroundColor(android.graphics.Color.WHITE)
                loadUrl(File(item.path).toURI().toString())
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun FontViewer(item: FileItem) {
    val family = remember(item.path) {
        runCatching { FontFamily(Font(File(item.path))) }.getOrNull()
    }
    if (family == null) {
        Text("не удалось загрузить шрифт", color = Dim, style = MaterialTheme.typography.bodyMedium)
        return
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("Абвгдеёжзийклмнопрстуфхцчшщъыьэюя", fontFamily = family, fontSize = 30.sp, color = Bone)
        Spacer(Modifier.height(16.dp))
        Text("ABCDEFGHIJKLMNOPQRSTUVWXYZ", fontFamily = family, fontSize = 26.sp, color = Bone)
        Text("abcdefghijklmnopqrstuvwxyz", fontFamily = family, fontSize = 26.sp, color = Bone)
        Spacer(Modifier.height(16.dp))
        Text("0123456789 !@#\$%&*()?", fontFamily = family, fontSize = 22.sp, color = Bone)
        Spacer(Modifier.height(24.dp))
        Text("Тихо. Ты видишь текст только тогда, когда он уже на экране.", fontFamily = family, fontSize = 18.sp, color = Dim)
    }
}

@Composable
fun EbookViewer(item: FileItem) {
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) { epubText(item.path) }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Bone
        )
    }
}

@Composable
fun ApkViewer(item: FileItem) {
    val context = LocalContext.current
    val text by produceState("загрузка...", item.path) {
        value = withContext(Dispatchers.IO) { apkInfo(context, item.path) }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 14.sp,
            color = Bone
        )
    }
}
