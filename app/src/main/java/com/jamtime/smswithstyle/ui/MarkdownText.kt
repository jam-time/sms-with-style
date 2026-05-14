package com.jamtime.smswithstyle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamtime.smswithstyle.markdown.Block
import com.jamtime.smswithstyle.markdown.Markdown

@Composable
fun MarkdownText(
    source: String,
    modifier: Modifier = Modifier,
    onLink: (String) -> Unit = {},
) {
    val blocks = remember(source) { Markdown.parse(source) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { RenderBlock(it, onLink) }
    }
}

@Composable
private fun RenderBlock(block: Block, onLink: (String) -> Unit) {
    when (block) {
        is Block.Paragraph -> LinkedText(block.text, onLink)
        is Block.Heading -> {
            val size = when (block.level) { 1 -> 22.sp; 2 -> 20.sp; 3 -> 18.sp; else -> 16.sp }
            Text(
                text = withLinkListener(block.text, onLink),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = size, fontWeight = FontWeight.SemiBold,
                ),
            )
        }
        is Block.Quote -> Row {
            Box(
                Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.primary),
            )
            Spacer(Modifier.width(8.dp))
            LinkedText(block.text, onLink)
        }
        is Block.Bullet -> Row {
            Text("•  ")
            LinkedText(block.text, onLink)
        }
        is Block.Numbered -> Row {
            Text("${block.n}. ")
            LinkedText(block.text, onLink)
        }
        is Block.CodeFence -> Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(8.dp),
        ) {
            Text(text = block.code, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
        }
        Block.HorizontalRule -> HorizontalDivider()
    }
}

@Composable
private fun LinkedText(text: AnnotatedString, onLink: (String) -> Unit) {
    Text(text = withLinkListener(text, onLink), color = LocalContentColor.current)
}

/**
 * The markdown parser emits LinkAnnotation.Url entries. Compose's Text will
 * open URLs through the default handler, but for `msg://` we want to scroll
 * within the thread instead. Re-wrap each link as a Clickable annotation
 * pointing at our onLink callback so the caller can decide.
 */
private fun withLinkListener(src: AnnotatedString, onLink: (String) -> Unit): AnnotatedString {
    val b = AnnotatedString.Builder(src.text)
    src.spanStyles.forEach { b.addStyle(it.item, it.start, it.end) }
    src.paragraphStyles.forEach { b.addStyle(it.item, it.start, it.end) }
    src.getLinkAnnotations(0, src.length).forEach { range ->
        when (val link = range.item) {
            is LinkAnnotation.Url -> b.addLink(
                LinkAnnotation.Clickable(
                    tag = link.url,
                    styles = link.styles,
                    linkInteractionListener = { onLink(link.url) },
                ),
                range.start, range.end,
            )
            is LinkAnnotation.Clickable -> b.addLink(link, range.start, range.end)
        }
    }
    return b.toAnnotatedString()
}
