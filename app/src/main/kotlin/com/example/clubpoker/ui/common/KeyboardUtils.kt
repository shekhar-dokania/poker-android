package com.example.clubpoker.ui.common

import android.content.Context
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView

/**
 * Reliable keyboard + focus dismissal for Compose sheets (including Material 3
 * [ModalBottomSheet] dialog windows on Samsung One UI).
 */
@Composable
fun rememberKeyboardDismisser(): () -> Unit {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    return remember(focusManager, keyboardController, view) {
        {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
            val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(view.windowToken, 0)
            view.clearFocus()
        }
    }
}

fun Modifier.dismissKeyboardOnTap(onDismiss: () -> Unit): Modifier =
    this.pointerInput(onDismiss) {
        detectTapGestures(onTap = { onDismiss() })
    }
