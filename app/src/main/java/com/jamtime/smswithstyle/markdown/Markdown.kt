package com.jamtime.smswithstyle.markdown

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/**
 * A line of parsed markdown. The view layer turns these into composables.
 */
sealed class Block {
    data class Paragraph(val text: AnnotatedString) : Block()
    data class Heading(val level: Int, val text: AnnotatedString) : Block()
    data class Quote(val text: AnnotatedString) : Block()
    data class Bullet(val text: AnnotatedString) : Block()
    data class Numbered(val n: Int, val text: AnnotatedString) : Block()
    data class CodeFence(val lang: String?, val code: String) : Block()
    object HorizontalRule : Block()
}

object Markdown {
    private val LINK_COLOR = androidx.compose.ui.graphics.Color(0xFF1A73E8)
    private val CODE_BG = androidx.compose.ui.graphics.Color(0x14000000)

    private val LINK_STYLE = TextLinkStyles(
        style = SpanStyle(color = LINK_COLOR, textDecoration = TextDecoration.Underline)
    )

    fun parse(source: String): List<Block> {
        val lines = source.split('\n')
        val blocks = mutableListOf<Block>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            // Fenced code blocks
            if (line.trimStart().startsWith("```")) {
                val lang = line.trimStart().removePrefix("```").trim().ifEmpty { null }
                val buf = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                    buf.appendLine(lines[i])
                    i++
                }
                if (i < lines.size) i++ // consume closing fence
                blocks += Block.CodeFence(lang, buf.toString().trimEnd('\n'))
                continue
            }
            val trimmed = line.trimStart()
            when {
                trimmed.isEmpty() -> { /* skip blank */ }
                trimmed.matches(Regex("^-{3,}$|^\\*{3,}$|^_{3,}$")) -> {
                    blocks += Block.HorizontalRule
                }
                trimmed.startsWith("#") -> {
                    val m = Regex("^(#{1,6})\\s+(.*)$").find(trimmed)
                    if (m != null) {
                        val (hashes, rest) = m.destructured
                        blocks += Block.Heading(hashes.length, inline(rest))
                    } else {
                        blocks += Block.Paragraph(inline(trimmed))
                    }
                }
                trimmed.startsWith("> ") || trimmed == ">" -> {
                    blocks += Block.Quote(inline(trimmed.removePrefix(">").trimStart()))
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    blocks += Block.Bullet(inline(trimmed.drop(2)))
                }
                else -> {
                    val numbered = Regex("^(\\d+)\\.\\s+(.*)$").find(trimmed)
                    if (numbered != null) {
                        val (n, rest) = numbered.destructured
                        blocks += Block.Numbered(n.toInt(), inline(rest))
                    } else {
                        blocks += Block.Paragraph(inline(line))
                    }
                }
            }
            i++
        }
        return blocks
    }

    /**
     * Inline parser. Recognizes (in priority): code spans, links, bold, italic,
     * strikethrough, autolinks (http, msg).
     */
    fun inline(source: String): AnnotatedString = buildAnnotated(source)

    private fun buildAnnotated(source: String): AnnotatedString {
        val b = AnnotatedString.Builder()
        var i = 0
        while (i < source.length) {
            val c = source[i]
            // code span
            if (c == '`') {
                val end = source.indexOf('`', i + 1)
                if (end > i) {
                    b.withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = CODE_BG)) {
                        append(source.substring(i + 1, end))
                    }
                    i = end + 1; continue
                }
            }
            // bold ** or __
            if ((c == '*' || c == '_') && i + 1 < source.length && source[i + 1] == c) {
                val token = "$c$c"
                val end = source.indexOf(token, i + 2)
                if (end > i + 1) {
                    val inner = source.substring(i + 2, end)
                    b.withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(buildAnnotated(inner))
                    }
                    i = end + 2; continue
                }
            }
            // italic * or _
            if (c == '*' || c == '_') {
                val end = findUnescaped(source, c, i + 1)
                if (end > i) {
                    val inner = source.substring(i + 1, end)
                    b.withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(buildAnnotated(inner))
                    }
                    i = end + 1; continue
                }
            }
            // strikethrough
            if (c == '~' && i + 1 < source.length && source[i + 1] == '~') {
                val end = source.indexOf("~~", i + 2)
                if (end > i + 1) {
                    val inner = source.substring(i + 2, end)
                    b.withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        append(buildAnnotated(inner))
                    }
                    i = end + 2; continue
                }
            }
            // link [text](url)
            if (c == '[') {
                val match = LINK_REGEX.find(source, i)
                if (match != null && match.range.first == i) {
                    val text = match.groupValues[1]
                    val url = match.groupValues[2]
                    b.withLink(LinkAnnotation.Url(url, LINK_STYLE)) {
                        append(buildAnnotated(text))
                    }
                    i = match.range.last + 1; continue
                }
            }
            // autolink http(s) or msg
            val auto = AUTO_LINK_REGEX.find(source, i)
            if (auto != null && auto.range.first == i) {
                val url = auto.value
                b.withLink(LinkAnnotation.Url(url, LINK_STYLE)) {
                    append(url)
                }
                i = auto.range.last + 1; continue
            }
            // escape
            if (c == '\\' && i + 1 < source.length) {
                b.append(source[i + 1])
                i += 2; continue
            }
            b.append(c)
            i++
        }
        return b.toAnnotatedString()
    }

    private fun findUnescaped(s: String, ch: Char, start: Int): Int {
        var i = start
        while (i < s.length) {
            if (s[i] == '\\') { i += 2; continue }
            if (s[i] == ch) return i
            i++
        }
        return -1
    }

    private val LINK_REGEX = Regex("\\[((?:[^\\[\\]]|\\\\.)*)\\]\\(([^)\\s]+)\\)")
    private val AUTO_LINK_REGEX = Regex("(https?|msg)://[^\\s)]+")
}
