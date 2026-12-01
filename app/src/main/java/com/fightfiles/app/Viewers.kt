package com.fightfiles.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Viewer(item: FileItem, onClose: () -> Unit) {
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink)
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = Bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { showInfo = !showInfo }) {
                Text(if (showInfo) "ФАЙЛ" else "ИНФО", style = MaterialTheme.typography.labelSmall, color = Dim)
            }
            TextButton(onClick = { openWithSystem(context, item.path, mimeOf(item.name)) }) {
                Text("НАРУЖУ", style = MaterialTheme.typography.labelSmall, color = Dim)
            }
            TextButton(onClick = onClose) {
                Text("ЗАКРЫТЬ", style = MaterialTheme.typography.labelSmall, color = Blood)
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showInfo) MetaViewer(item) else when (item.kind) {
                FileItem.Kind.AUDIO, FileItem.Kind.VIDEO -> MediaViewer(item)
                FileItem.Kind.IMAGE -> ImageViewer(item)
                FileItem.Kind.PDF -> PdfViewer(item)
                FileItem.Kind.TEXT -> when {
                    item.name.endsWith(".md", ignoreCase = true) -> MarkdownViewer(item)
                    item.name.endsWith(".json", ignoreCase = true) -> JsonViewer(item)
                    else -> TextViewer(item)
                }
                FileItem.Kind.DOCUMENT -> OfficeViewer(item)
                FileItem.Kind.SHEET -> SheetViewer(item)
                FileItem.Kind.WEB -> WebViewer(item)
                FileItem.Kind.FONT -> FontViewer(item)
                FileItem.Kind.EBOOK -> EbookViewer(item)
                FileItem.Kind.APK -> ApkViewer(item)
                FileItem.Kind.ARCHIVE -> ArchiveViewer(item)
                FileItem.Kind.FOLDER -> InfoViewer(item)
                FileItem.Kind.OTHER -> HexViewer(item)
            }
        }
    }
}

@Composable
fun MediaViewer(item: FileItem) {
    val context = LocalContext.current
    val player = remember(item.path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(item.path))))
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun ImageViewer(item: FileItem) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, item.path) {
        value = withContext(Dispatchers.IO) {
            decodeSampled(item.path, 2048)?.asImageBitmap()
        }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    val b = bitmap
    if (b == null) {
        Text("загрузка...", color = Dim, style = MaterialTheme.typography.bodyMedium)
    } else {
        Image(
            bitmap = b,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        scale = (scale * zoom).coerceIn(1f, 5f)
                    }
                }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}

@Composable
fun PdfViewer(item: FileItem) {
    val pages by produceState<List<ImageBitmap>>(initialValue = emptyList(), item.path) {
        value = withContext(Dispatchers.IO) { renderPdf(item.path, maxPages = 8) }
    }
    if (pages.isEmpty()) {
        Text("рендер страниц...", color = Dim, style = MaterialTheme.typography.bodyMedium)
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(pages) { index, page ->
                Column {
                    Image(
                        bitmap = page,
                        contentDescription = null,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "стр. ${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Dim
                    )
                }
            }
        }
    }
}

@Composable
fun TextViewer(item: FileItem) {
    val text by produceState("", item.path) {
        value = withContext(Dispatchers.IO) { readHead(item.path) }
    }
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(
            text = text,
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            color = Bone
        )
    }
}

@Composable
fun InfoViewer(item: FileItem) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "тип: ${item.name.substringAfterLast('.', "неизвестно").uppercase()}",
            style = MaterialTheme.typography.bodyLarge,
            color = Bone
        )
        Text(
            text = "размер: ${formatSize(item.size)}",
            style = MaterialTheme.typography.bodyLarge,
            color = Bone
        )
        Text(
            text = "путь: ${item.path}",
            style = MaterialTheme.typography.bodyMedium,
            color = Dim
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { openWithSystem(context, item.path, mimeOf(item.name)) },
            colors = ButtonDefaults.buttonColors(containerColor = Blood)
        ) {
            Text("ОТКРЫТЬ СНАРУЖИ", color = Bone, style = MaterialTheme.typography.labelSmall)
        }
    }
}

fun decodeSampled(path: String, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

fun renderPdf(path: String, maxPages: Int): List<ImageBitmap> {
    val descriptor = ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
    descriptor.use { fd ->
        PdfRenderer(fd).use { renderer ->
            val count = minOf(renderer.pageCount, maxPages)
            return (0 until count).map { i ->
                renderer.openPage(i).use { page ->
                    val scale = 1.5f
                    val bmp = Bitmap.createBitmap(
                        (page.width * scale).toInt(),
                        (page.height * scale).toInt(),
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp.asImageBitmap()
                }
            }
        }
    }
}

fun readHead(path: String, limit: Int = 512 * 1024): String {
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
    val text = String(buf, 0, total, Charsets.UTF_8)
    return if (file.length() > limit) text + "\n\n… показаны первые 512 КБ" else text
}

fun mimeOf(name: String): String {
    val ext = name.substringAfterLast('.', "").lowercase()
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
}

fun openWithSystem(context: Context, path: String, mime: String) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        File(path)
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Открыть через"))
}
