// Copyright 2023, Christopher Banes and the Haze project contributors
// SPDX-License-Identifier: Apache-2.0

package dev.chrisbanes.haze

import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.DisposableHandle

// The same as upstream's macOS target.

@Suppress("NOTHING_TO_INLINE")
internal actual inline fun platformLog(tag: String, message: String) {
  println("[$tag] $message")
}

internal actual fun registerTrimMemoryCallback(
  context: PlatformContext,
  lifecycle: Lifecycle?,
  callback: (TrimMemoryLevel) -> Unit,
): DisposableHandle = registerLifecycleTrimMemoryCallback(lifecycle, callback)

internal actual fun CompositionLocalConsumerModifierNode.getWindowId(): Any? = null
