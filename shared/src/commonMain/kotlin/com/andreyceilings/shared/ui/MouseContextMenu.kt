package com.andreyceilings.shared.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/** Mouse-only alternate admission to the same guarded overflow menu.
 * Touch/stylus long press, scroll and ordinary primary click are unchanged. */
internal fun Modifier.mouseContextMenu(onOpen: () -> Unit): Modifier = composed {
    val latestOpen by rememberUpdatedState(onOpen)
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press &&
                    event.buttons.isSecondaryPressed && !event.buttons.isPrimaryPressed &&
                    event.changes.any { it.type == PointerType.Mouse && !it.isConsumed }) {
                    event.changes.forEach { if (it.type == PointerType.Mouse) it.consume() }
                    latestOpen()
                }
            }
        }
    }
}
