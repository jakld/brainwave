package com.jakld.brainwave.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jakld.brainwave.domain.MdBlock
import com.jakld.brainwave.domain.Markdown
import com.jakld.brainwave.ui.theme.LocalPalette
import com.jakld.brainwave.ui.theme.Palette
import com.jakld.brainwave.ui.theme.Radius
import com.jakld.brainwave.ui.theme.Spacing
import com.jakld.brainwave.ui.theme.TypeScale

/** Renders Brainwave's Markdown subset; checkboxes call [onToggle] with their source line. */
@Composable
fun MarkdownView(source: String, modifier: Modifier = Modifier, onToggle: ((line: Int) -> Unit)? = null) {
    val c = LocalPalette.current
    val blocks = remember(source) { Markdown.parse(source) }
    val body = TextStyle(fontSize = TypeScale.body, lineHeight = 24.sp, color = c.text)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        for (b in blocks) {
            when (b) {
                is MdBlock.Heading -> Text(
                    inline(b.text, c),
                    style = body.copy(
                        fontSize = when (b.level) { 1 -> TypeScale.title; 2 -> 19.sp; else -> TypeScale.body },
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 28.sp,
                        letterSpacing = if (b.level == 1) (-0.3).sp else 0.sp,
                    ),
                    modifier = Modifier.padding(top = Spacing.sm, bottom = 2.dp),
                )
                is MdBlock.Paragraph -> Text(inline(b.text, c), style = body)
                is MdBlock.Bullet -> ListLine(b.indent, "•", b.text, body, c)
                is MdBlock.Numbered -> ListLine(b.indent, "${b.number}.", b.text, body, c)
                is MdBlock.Check -> Row(
                    Modifier.fillMaxWidth().padding(start = (b.indent * 20).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CheckCircle(checked = b.checked, onToggle = { onToggle?.invoke(b.line) }, contentDescription = b.text, size = 22.dp)
                    Text(
                        inline(b.text, c),
                        style = body.copy(
                            color = if (b.checked) c.textMuted else c.text,
                            textDecoration = if (b.checked) TextDecoration.LineThrough else null,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.Quote -> Row(Modifier.padding(vertical = 2.dp)) {
                    Box(Modifier.width(3.dp).height(24.dp).background(c.border))
                    Spacer(Modifier.width(Spacing.md))
                    Text(inline(b.text, c), style = body.copy(color = c.textMuted, fontStyle = FontStyle.Italic))
                }
                is MdBlock.Code -> Text(
                    b.text,
                    style = body.copy(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth().background(c.surfaceAlt, RoundedCornerShape(Radius.sm)).padding(Spacing.md),
                )
                MdBlock.Rule -> HDivider(Modifier.padding(vertical = Spacing.md))
                MdBlock.Blank -> Spacer(Modifier.height(Spacing.sm))
            }
        }
    }
}

@Composable
private fun ListLine(indent: Int, marker: String, text: String, style: TextStyle, c: Palette) {
    Row(Modifier.padding(start = (indent * 20 + 4).dp)) {
        Text(marker, style = style.copy(color = c.textMuted, fontWeight = FontWeight.Bold), modifier = Modifier.width(22.dp))
        Text(inline(text, c), style = style)
    }
}

private val inlineToken = Regex("""(\*\*|__)(.+?)\1|~~(.+?)~~|`([^`]+)`|\[([^]]+)]\(([^)\s]+)\)|(?<![\w*])[*_]([^*_\n]+)[*_](?![\w*])|(https?://[^\s)]+)""")

/** **bold**, _italic_, ~~strike~~, `code`, [links](url) and bare URLs. */
fun inline(text: String, c: Palette): AnnotatedString = buildAnnotatedString {
    val linkStyle = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, fontWeight = FontWeight.SemiBold))
    var pos = 0
    for (m in inlineToken.findAll(text)) {
        append(text.substring(pos, m.range.first))
        val g = m.groupValues
        when {
            g[2].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(g[2]) }
            g[3].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = c.textMuted)) { append(g[3]) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = c.surfaceAlt)) { append(g[4]) }
            g[5].isNotEmpty() -> withLink(LinkAnnotation.Url(g[6], linkStyle)) { append(g[5]) }
            g[7].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[7]) }
            g[8].isNotEmpty() -> withLink(LinkAnnotation.Url(g[8], linkStyle)) { append(g[8]) }
            else -> append(m.value)
        }
        pos = m.range.last + 1
    }
    append(text.substring(pos))
}
