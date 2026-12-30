package com.shieldstream.tv.ui.component

import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

const val LOOP_MIN_ITEMS = 8

fun shouldLoop(size: Int): Boolean = size >= LOOP_MIN_ITEMS

fun loopStartIndex(size: Int): Int {
    if (size <= 0) return 0
    val middle = Int.MAX_VALUE / 2
    return middle - middle % size
}

fun firstVirtualIndex(size: Int): Int = if (shouldLoop(size)) loopStartIndex(size) else 0

@Composable
// Prefetch only the next couple of nested cards: seven causes excessive composition and image work on low-power boxes.
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun rememberLoopingRowState(size: Int): LazyListState {
    // Con remember: rememberLazyListState crea otra posición si le llega otra estrategia, y la fila volvía al principio
    // cada vez que se redibujaba (al quitar un título de «Seguir viendo» el cursor se perdía).
    val prefetch = remember { androidx.compose.foundation.lazy.LazyListPrefetchStrategy(nestedPrefetchItemCount = 7) }
    return rememberLazyListState(initialFirstVisibleItemIndex = firstVirtualIndex(size), prefetchStrategy = prefetch)
}

fun <T> LazyListScope.loopingItems(
    items: List<T>,
    content: @Composable LazyItemScope.(virtualIndex: Int, index: Int, item: T) -> Unit,
) {
    val size = items.size
    if (size == 0) return
    val count = if (shouldLoop(size)) Int.MAX_VALUE else size
    items(count = count, key = { it }) { virtual ->
        val index = virtual % size
        content(virtual, index, items[index])
    }
}
