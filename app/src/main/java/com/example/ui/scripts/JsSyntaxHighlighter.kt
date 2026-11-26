package com.example.ui.scripts

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Lightweight deterministic JavaScript syntax highlighter for Compose BasicTextField.
 */
class JsSyntaxHighlighter(private val darkTheme: Boolean = true) : VisualTransformation {

    private val keywordColor = if (darkTheme) Color(0xFFC084FC) else Color(0xFF7C3AED)
    private val stringColor = if (darkTheme) Color(0xFF86EFAC) else Color(0xFF15803D)
    private val numberColor = if (darkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
    private val commentColor = if (darkTheme) Color(0xFF64748B) else Color(0xFF6B7280)
    private val apiColor = if (darkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1)

    private val tokenRegex = Regex(
        """(//[^\n]*|/\*[\s\S]*?\*/)|("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`)|\b(export|default|const|let|var|function|return|if|else|for|while|switch|case|break|continue|new|true|false|null|undefined|typeof|of|in)\b|\b(ctx|canvas|width|height|params|seed|random|noise|utils|transparent|p|Math|Array|Object)\b|\b(\d+(?:\.\d+)?)\b"""
    )

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val highlighted = buildAnnotatedString {
            append(raw)
            tokenRegex.findAll(raw).forEach { match ->
                val style = when {
                    match.groups[1] != null -> SpanStyle(color = commentColor)
                    match.groups[2] != null -> SpanStyle(color = stringColor)
                    match.groups[3] != null -> SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                    match.groups[4] != null -> SpanStyle(color = apiColor, fontWeight = FontWeight.Medium)
                    match.groups[5] != null -> SpanStyle(color = numberColor)
                    else -> null
                }
                if (style != null) {
                    addStyle(style, match.range.first, match.range.last + 1)
                }
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    companion object {
        /**
         * Preserves current line indentation and adds 2 spaces after '{' when pressing Enter.
         */
        fun applyAutoIndent(oldValue: TextFieldValue, newValue: TextFieldValue): TextFieldValue {
            if (newValue.text.length != oldValue.text.length + 1) return newValue
            val cursor = newValue.selection.start
            if (cursor <= 0 || newValue.text.getOrNull(cursor - 1) != '\n') return newValue

            val beforeNewline = newValue.text.substring(0, cursor - 1)
            val prevLineStart = beforeNewline.lastIndexOf('\n') + 1
            val prevLine = beforeNewline.substring(prevLineStart)
            val baseIndent = prevLine.takeWhile { it == ' ' || it == '\t' }
            val extraIndent = if (prevLine.trimEnd().endsWith("{")) "  " else ""
            val indent = baseIndent + extraIndent
            if (indent.isEmpty()) return newValue

            val updatedText = newValue.text.substring(0, cursor) + indent + newValue.text.substring(cursor)
            val newCursor = cursor + indent.length
            return newValue.copy(
                text = updatedText,
                selection = androidx.compose.ui.text.TextRange(newCursor)
            )
        }
    }
}
