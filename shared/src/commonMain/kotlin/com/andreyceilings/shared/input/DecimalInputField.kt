package com.andreyceilings.shared.input

import org.jetbrains.compose.resources.stringResource
import com.andreyceilings.shared.resources.*
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreyceilings.shared.localization.LocalRegionalFormat

/** Initial separators gain a display zero; domain validation never rewrites the editor state. */
@Composable
fun DecimalInputField(
    value: String, onValueChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier, enabled: Boolean = true, isError: Boolean = false,
    signed: Boolean = false, allowDecimalSeparator: Boolean = true,
    onNext: (() -> Unit)? = null,
    compact: Boolean = false,
    dense: Boolean = false,
    selectAllOnFocus: Boolean = false,
    zeroWhenBlankOnBlur: Boolean = false,
    centerValue: Boolean = false,
    externalFocusRequester: FocusRequester? = null,
    compactHorizontalPadding: Dp? = null,
    formatUnfocusedValue: ((String) -> String)? = null
) {
    val internalRequester = remember { FocusRequester() }
    val requester = externalFocusRequester ?: internalRequester
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    LaunchedEffect(value) {
        if (field.text != value) field = TextFieldValue(value, TextRange(
            field.selection.start.coerceIn(0, value.length), field.selection.end.coerceIn(0, value.length)))
    }
    fun update(next: TextFieldValue) {
        val edited = filterNumericEdit(field, next, signed, allowDecimalSeparator)
        val changed = edited.text != field.text
        field = edited
        if (changed) onValueChange(edited.text)
    }
    val signLabel = stringResource(Res.string.input_toggle_sign)
    val signIcon: (@Composable () -> Unit)? = if (signed) ({
        IconButton(enabled = enabled, onClick = {
            val removing = field.text.startsWith('-')
            val text = if (removing) field.text.drop(1) else "-${field.text}"
            val delta = if (removing) -1 else 1
            update(TextFieldValue(text, TextRange(
                (field.selection.start + delta).coerceIn(0, text.length),
                (field.selection.end + delta).coerceIn(0, text.length)),
                field.composition?.let { range -> TextRange(
                    (range.start + delta).coerceIn(0, text.length),
                    (range.end + delta).coerceIn(0, text.length)) }))
            requester.requestFocus()
        }, modifier = Modifier.semantics { contentDescription = signLabel }) { Text("±") }
    }) else null
    var focused by remember { mutableStateOf(false) }
    val inputModifier = modifier.fillMaxWidth().focusRequester(requester).onFocusChanged {
        if (selectAllOnFocus && it.isFocused && !focused) {
            field = field.copy(selection = TextRange(0, field.text.length))
        }
        if (zeroWhenBlankOnBlur && focused && !it.isFocused && field.text.isEmpty()) {
            update(TextFieldValue("0", TextRange(1)))
        }
        focused = it.isFocused
    }
    // Only the presentation changes: no onValueChange, no draft/fingerprint
    // rewrite and no cursor interference during active input.
    val region = LocalRegionalFormat.current
    val transformation = if (!focused && (allowDecimalSeparator || formatUnfocusedValue != null)) VisualTransformation { original ->
        val formatted = formatUnfocusedValue?.invoke(original.text) ?: original.text
        val display = if (allowDecimalSeparator) region.decimal(formatted) else formatted
        if (display == original.text) TransformedText(original, OffsetMapping.Identity)
        else TransformedText(AnnotatedString(display), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                if (offset == original.length) display.length else offset.coerceAtMost(display.length)
            override fun transformedToOriginal(offset: Int): Int =
                if (offset == display.length) original.length else offset.coerceAtMost(original.length)
        })
    } else VisualTransformation.None
    val options = KeyboardOptions(
        keyboardType = if (allowDecimalSeparator) KeyboardType.Decimal else KeyboardType.Number,
        imeAction = if (onNext == null) ImeAction.Done else ImeAction.Next
    )
    val actions = KeyboardActions(onNext = onNext?.let { next -> { next() } })
    val valueStyle = MaterialTheme.typography.bodyLarge.let { if (centerValue) it.copy(textAlign = TextAlign.Center) else it }
    if (compact || dense) {
        CompactOutlinedField(field, ::update, label, modifier = inputModifier,
            enabled = enabled, isError = isError, keyboardOptions = options,
            keyboardActions = actions, leadingIcon = signIcon, dense = dense, textStyle = valueStyle,
            horizontalContentPadding = compactHorizontalPadding, visualTransformation = transformation)
    } else {
        OutlinedTextField(field, ::update, label = { Text(label) },
            modifier = inputModifier.then(formFieldFocusModifier()), enabled = enabled, singleLine = true,
            isError = isError, keyboardOptions = options, keyboardActions = actions,
            leadingIcon = signIcon, textStyle = if (centerValue) valueStyle else LocalTextStyle.current,
            visualTransformation = transformation)
    }
}

/** Replace the current selection, never append behind the caret or insert a second separator. */
fun insertDecimalSeparator(field: TextFieldValue): TextFieldValue? {
    val a = field.selection.min
    val b = field.selection.max
    val remaining = field.text.removeRange(a, b)
    if ('.' in remaining || ',' in remaining) return null
    fun map(offset: Int) = when {
        offset <= a -> offset
        offset < b -> a + 1
        else -> offset + 1 - (b - a)
    }
    return TextFieldValue(field.text.replaceRange(a, b, ","), TextRange(a + 1),
        field.composition?.let {
            val start = if (a == b && it.start == a && it.end > a) a + 1 else map(it.start)
            TextRange(start, map(it.end))
        })
}
