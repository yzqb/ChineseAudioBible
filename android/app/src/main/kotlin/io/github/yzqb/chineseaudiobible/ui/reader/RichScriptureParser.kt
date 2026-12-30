package io.github.yzqb.chineseaudiobible.ui.reader

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

enum class RichSegmentType {
    PLAIN,
    PROPER_NAME,
    SELAH,
    FOOTNOTE_REF
}

data class RichSegment(
    val type: RichSegmentType,
    val text: String,
    val footnoteIndex: Int? = null
)

object RichScriptureParser {

    // Added-word markers [[...]] are unwrapped so added words display identically to normal body text,
    // while nested {{proper_name}} inside [[...]] is preserved cleanly.
    private val TOKEN_REGEX = Regex(
        """\{\{(.*?)\}\}|<<(.*?)>>|\[f:(\d+)\]"""
    )

    fun parseSegments(rich: String, isTraditional: Boolean = false): List<RichSegment> {
        val normalized = rich.replace("[[", "").replace("]]", "")
        val matches = TOKEN_REGEX.findAll(normalized).toList()
        val totalFootnotes = matches.count { it.groups[3] != null }
        val result = mutableListOf<RichSegment>()
        var cursor = 0
        for (m in matches) {
            if (m.range.first > cursor) {
                result.add(RichSegment(RichSegmentType.PLAIN, normalized.substring(cursor, m.range.first)))
            }
            when {
                m.groups[1] != null -> {
                    result.add(RichSegment(RichSegmentType.PROPER_NAME, m.groupValues[1]))
                }
                m.groups[2] != null -> {
                    result.add(RichSegment(RichSegmentType.SELAH, m.groupValues[2]))
                }
                m.groups[3] != null -> {
                    val idx = m.groupValues[3].toIntOrNull() ?: 0
                    val prefix = if (isTraditional) "註" else "注"
                    val label = if (totalFootnotes <= 1) prefix else "$prefix${idx + 1}"
                    result.add(RichSegment(RichSegmentType.FOOTNOTE_REF, label, idx))
                }
            }
            cursor = m.range.last + 1
        }
        if (cursor < normalized.length) {
            result.add(RichSegment(RichSegmentType.PLAIN, normalized.substring(cursor)))
        }
        return result
    }

    fun buildVerseAnnotatedString(
        rich: String,
        showProperNameUnderline: Boolean,
        selahColor: Color,
        footnoteColor: Color,
        isTraditional: Boolean = false
    ): AnnotatedString {
        val segments = parseSegments(rich, isTraditional = isTraditional)
        return buildAnnotatedString {
            for (seg in segments) {
                when (seg.type) {
                    RichSegmentType.PLAIN -> append(seg.text)
                    RichSegmentType.PROPER_NAME -> {
                        if (showProperNameUnderline) {
                            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                                append(seg.text)
                            }
                        } else {
                            append(seg.text)
                        }
                    }
                    RichSegmentType.SELAH -> {
                        withStyle(
                            SpanStyle(
                                color = selahColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        ) {
                            append(" ${seg.text}")
                        }
                    }
                    RichSegmentType.FOOTNOTE_REF -> {
                        withStyle(
                            SpanStyle(
                                color = footnoteColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                baselineShift = BaselineShift.Superscript
                            )
                        ) {
                            append("[${seg.text}]")
                        }
                    }
                }
            }
        }
    }
}
