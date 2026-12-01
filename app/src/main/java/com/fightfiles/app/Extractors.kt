package com.fightfiles.app

import android.content.Context
import java.util.zip.ZipFile

private const val TEXT_LIMIT = 300_000

fun zipText(path: String, entry: String): String? {
    ZipFile(path).use { z ->
        val e = z.getEntry(entry) ?: return null
        return z.getInputStream(e).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }
}

fun zipNames(path: String, predicate: (String) -> Boolean): List<String> {
    ZipFile(path).use { z ->
        val names = mutableListOf<String>()
        val en = z.entries()
        while (en.hasMoreElements()) {
            val name = en.nextElement().name
            if (predicate(name)) names += name
        }
        return names
    }
}

fun stripXml(xml: String): String {
    return xml
        .replace(Regex("</w:p>|</a:p>|</p>|<br[^>]*>"), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}

fun docxText(path: String): String {
    val xml = zipText(path, "word/document.xml") ?: return "не найден word/document.xml, файл битый"
    return stripXml(xml).take(TEXT_LIMIT).ifBlank { "документ пустой" }
}

fun pptxText(path: String): String {
    val slides = zipNames(path) { Regex("ppt/slides/slide\\d+\\.xml").matches(it) }
        .sortedBy { Regex("\\d+").find(it.substringAfterLast('/'))?.value?.toIntOrNull() ?: 0 }
    if (slides.isEmpty()) return "слайды не найдены"
    return slides.mapIndexed { i, name ->
        "— слайд ${i + 1} —\n" + stripXml(zipText(path, name).orEmpty())
    }.joinToString("\n\n").take(TEXT_LIMIT)
}

fun xlsxText(path: String): String {
    val shared = zipText(path, "xl/sharedStrings.xml")?.let { x ->
        Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
            .findAll(x)
            .map { stripXml(it.groupValues[1]) }
            .toList()
    } ?: emptyList()

    val sheet = zipText(path, "xl/worksheets/sheet1.xml") ?: return "первый лист не найден"

    val rows = Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        .findAll(sheet)
        .take(500)
        .map { row ->
            Regex("<c(\\s[^>]*?)(?<!/)>(.*?)</c>", RegexOption.DOT_MATCHES_ALL)
                .findAll(row.groupValues[1])
                .map { cell ->
                    val attrs = cell.groupValues[1]
                    val inner = cell.groupValues[2]
                    val raw = Regex("<v>(.*?)</v>").find(inner)?.groupValues?.get(1)
                        ?: Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).find(inner)?.groupValues?.get(1).orEmpty()
                    if (attrs.contains("t=\"s\"")) shared.getOrElse(raw.toIntOrNull() ?: -1) { "" } else raw
                }
                .joinToString(" | ")
        }
        .toList()

    return rows.joinToString("\n").ifBlank { "лист пустой" }
}

fun csvPreview(text: String): String {
    return text.lines()
        .take(1000)
        .joinToString("\n") { line -> line.split(',', ';', '\t').joinToString("  |  ") }
}

fun epubText(path: String): String {
    val parts = zipNames(path) { it.endsWith(".xhtml") || it.endsWith(".html") || it.endsWith(".htm") }.sorted()
    if (parts.isEmpty()) return "текст книги не найден"
    return parts.joinToString("\n\n") { stripXml(zipText(path, it).orEmpty()) }.take(TEXT_LIMIT)
}

fun apkInfo(context: Context, path: String): String {
    val pm = context.packageManager
    val info = pm.getPackageArchiveInfo(path, 0) ?: return "не удалось прочитать APK"
    val ai = info.applicationInfo ?: return "нет данных о приложении в APK"
    ai.sourceDir = path
    ai.publicSourceDir = path
    val label = pm.getApplicationLabel(ai)
    return buildString {
        appendLine("название: $label")
        appendLine("пакет: ${info.packageName}")
        appendLine("версия: ${info.versionName}")
        appendLine("minSdk: ${ai.minSdkVersion}")
        appendLine("targetSdk: ${ai.targetSdkVersion}")
    }
}
