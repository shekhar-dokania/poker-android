package com.example.clubpoker.ui.common

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Numeric [OutlinedTextField] that filters to digits and places the cursor
 * at the end of the text when gaining focus (including via ImeAction.Next).
 */
@Composable
fun NumericOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    maxLength: Int? = null,
) {
    var tfv by remember {
        mutableStateOf(TextFieldValue(text = value, selection = TextRange(value.length)))
    }
    LaunchedEffect(value) {
        if (tfv.text != value) {
            tfv = TextFieldValue(text = value, selection = TextRange(value.length))
        }
    }
    OutlinedTextField(
        value = tfv,
        onValueChange = { incoming ->
            val digits = incoming.text.filter { it.isDigit() }.let {
                if (maxLength != null) it.take(maxLength) else it
            }
            val newCursor = incoming.selection.end.coerceIn(0, digits.length)
            tfv = incoming.copy(
                text = digits,
                selection = if (digits == incoming.text) incoming.selection else TextRange(newCursor),
            )
            onValueChange(digits)
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = imeAction,
        ),
        keyboardActions = if (onDone != null) {
            KeyboardActions(onDone = { onDone() })
        } else {
            KeyboardActions.Default
        },
        modifier = modifier.onFocusChanged { state ->
            if (state.isFocused && tfv.selection.end != tfv.text.length) {
                tfv = tfv.copy(selection = TextRange(tfv.text.length))
            }
        },
    )
}
