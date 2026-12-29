package com.saurav.pixelmusic.utils

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.saurav.pixelmusic.data.model.Song
import kotlinx.coroutines.yield
import kotlin.random.Random

object QueueUtils {

    /**
     * Batch size for yielding during shuffle of very large collections.
     * Every [SHUFFLE_YIELD_BATCH] swaps we yield to avoid blocking the caller coroutine.
     */
    private const val SHUFFLE_YIELD_BATCH = 512

    fun <T> fisherYatesCopy(source: List<T>, random: Random = Random.Default): List<T> {
        if (source.size <= 1) return source.toList()
        val mutable = source.toMutableList()
        for (i in mutable.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            if (i != j) {
                val tmp = mutable[i]
                mutable[i] = mutable[j]
                mutable[j] = tmp
            }
        }
        return mutable
    }

    private fun generateShuffleOrder(size: Int, anchorIndex: Int, random: Random = Random.Default): IntArray {
        if (size <= 1) return IntArray(size) { it }

        val clampedAnchor = anchorIndex.coerceIn(0, size - 1)
        val pool = IntArray(size - 1)
        var cursor = 0
        for (i in 0 until size) {
            if (i != clampedAnchor) {
                pool[cursor++] = i
            }
        }

        for (i in pool.lastIndex downTo 1) {
            val swapIndex = random.nextInt(i + 1)
            if (i != swapIndex) {
                val tmp = pool[i]
                pool[i] = pool[swapIndex]
                pool[swapIndex] = tmp
            }
        }

        val order = IntArray(size)
        var poolIndex = 0
        for (i in 0 until size) {
            order[i] = if (i == clampedAnchor) clampedAnchor else pool[poolIndex++]
        }
        return order
    }

    /**
     * Suspendable version of [generateShuffleOrder] that yields periodically for large queues.
     * This prevents ANR when shuffling 10,000+ songs by cooperating with the coroutine dispatcher.
     */
    private suspend fun generateShuffleOrderSuspending(
        size: Int,
        anchorIndex: Int,
        random: Random = Random.Default
    ): IntArray {
        if (size <= 1) return IntArray(size) { it }

        val clampedAnchor = anchorIndex.coerceIn(0, size - 1)
        val pool = IntArray(size - 1)
        var cursor = 0
        var workSinceYield = 0
        for (i in 0 until size) {
            if (i != clampedAnchor) {
                pool[cursor++] = i
            }
            workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }

        // Fisher-Yates with periodic yield for very large pools
        for (i in pool.lastIndex downTo 1) {
            val swapIndex = random.nextInt(i + 1)
            if (i != swapIndex) {
                val tmp = pool[i]
                pool[i] = pool[swapIndex]
                pool[swapIndex] = tmp
            }
            workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }

        val order = IntArray(size)
        var poolIndex = 0
        for (i in 0 until size) {
            order[i] = if (i == clampedAnchor) clampedAnchor else pool[poolIndex++]
            workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }
        return order
    }

    fun buildAnchoredShuffleQueue(
        currentQueue: List<Song>,
        anchorIndex: Int,
        random: Random = Random.Default
    ): List<Song> {
        if (currentQueue.size <= 1) return currentQueue.toList()
        val order = generateShuffleOrder(currentQueue.size, anchorIndex, random)
        return List(order.size) { idx -> currentQueue[order[idx]] }
    }

    /**
     * Suspendable shuffle that yields periodically for large queues (10,000+).
     * Maintains O(n) Fisher-Yates complexity with uniform randomness.
     */
    suspend fun buildAnchoredShuffleQueueSuspending(
        currentQueue: List<Song>,
        anchorIndex: Int,
        startAtZero: Boolean = false,
        random: Random = Random.Default
    ): List<Song> {
        if (currentQueue.size <= 1) return currentQueue.toList()
        
        val order = if (startAtZero) {
             generateShuffleOrderStartAtZero(currentQueue.size, anchorIndex, random)
        } else {
             generateShuffleOrderSuspending(currentQueue.size, anchorIndex, random)
        }
        return List(order.size) { idx -> currentQueue[order[idx]] }
    }

    private suspend fun generateShuffleOrderStartAtZero(
        size: Int,
        anchorIndex: Int,
        random: Random = Random.Default
    ): IntArray {
        if (size <= 1) return IntArray(size) { it }
        val clampedAnchor = anchorIndex.coerceIn(0, size - 1)
        val pool = IntArray(size - 1)
        var cursor = 0
        var workSinceYield = 0
        
        // Fill pool with everything EXCEPT the anchor
        for (i in 0 until size) {
            if (i != clampedAnchor) {
                pool[cursor++] = i
            }
            workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }
        
        // Fisher-Yates shuffle the pool
        for (i in pool.lastIndex downTo 1) {
            val swapIndex = random.nextInt(i + 1)
            if (i != swapIndex) {
                val tmp = pool[i]
                pool[i] = pool[swapIndex]
                pool[swapIndex] = tmp
            }
            workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }
        
        // Construct final order: Anchor is ALWAYS at 0, followed by shuffled pool
        val order = IntArray(size)
        order[0] = clampedAnchor
        
        for (i in 0 until pool.size) {
            order[i + 1] = pool[i]
             workSinceYield++
            if (workSinceYield >= SHUFFLE_YIELD_BATCH) {
                workSinceYield = 0
                yield()
            }
        }
        
        return order
    }

    /**
     * Counts how many items will play after the current item (respecting shuffle mode),
     * capped at [limit]. Must be called on the player's application looper (Main thread).
     */
    fun upcomingItemCount(player: Player, limit: Int): Int {
        val timeline = player.currentTimeline
        if (timeline.isEmpty || player.mediaItemCount == 0) return 0
        var index = player.currentMediaItemIndex
        if (index == C.INDEX_UNSET) return 0
        var count = 0
        while (count < limit) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, player.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) break
            count++
        }
        return count
    }

    /**
     * Returns all upcoming manually queued items in playback order so they can be
     * carried over across new queue loads or shuffle toggles. Must be called on Main thread.
     */
    fun upcomingManualItems(player: Player): List<MediaItem> {
        val timeline = player.currentTimeline
        if (timeline.isEmpty || player.mediaItemCount == 0) return emptyList()
        var index = player.currentMediaItemIndex
        if (index == C.INDEX_UNSET) return emptyList()
        val shuffle = player.shuffleModeEnabled
        val found = ArrayList<MediaItem>()
        var steps = 0
        while (steps++ < timeline.windowCount) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
            if (index == C.INDEX_UNSET) break
            val item = player.getMediaItemAt(index)
            if (item.isManualQueued && !item.isAutoplayItem) {
                found += item
            }
        }
        return found
    }

    /**
     * Returns the index of the last consecutive manually queued item right after the
     * currently playing song (or currentMediaItemIndex if none), so "Add to Queue"
     * appends FIFO to the manual block ahead of the rest of the queue and autoplay.
     */
    fun manualQueueAnchorIndex(player: Player): Int {
        val timeline = player.currentTimeline
        var anchor = player.currentMediaItemIndex
        if (timeline.isEmpty || anchor == C.INDEX_UNSET) return anchor
        val shuffle = player.shuffleModeEnabled
        var index = anchor
        var steps = 0
        while (steps++ < timeline.windowCount) {
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
            if (index == C.INDEX_UNSET) break
            val item = player.getMediaItemAt(index)
            if (!item.isManualQueued || item.isAutoplayItem) break
            anchor = index
        }
        return anchor
    }

    /**
     * Returns the index of the first upcoming autoplay item, or mediaItemCount if none.
     */
    fun upcomingAutoplayStartIndex(player: Player): Int {
        val count = player.mediaItemCount
        val start = (player.currentMediaItemIndex + 1).coerceAtLeast(0)
        for (i in start until count) {
            if (player.getMediaItemAt(i).isAutoplayItem) return i
        }
        return count
    }

    /**
     * Removes all upcoming autoplay items after the current song in contiguous runs.
     * Must be called on Main thread.
     */
    fun removeUpcomingAutoplayItems(player: Player) {
        val current = player.currentMediaItemIndex
        if (current == C.INDEX_UNSET) return
        var end = player.mediaItemCount - 1
        while (end > current) {
            if (!player.getMediaItemAt(end).isAutoplayItem) {
                end--
                continue
            }
            var start = end
            while (start - 1 > current && player.getMediaItemAt(start - 1).isAutoplayItem) {
                start--
            }
            player.removeMediaItems(start, end + 1)
            end = start - 1
        }
    }

    /**
     * Removes everything after the current song except manually queued items.
     * Must be called on Main thread.
     */
    fun removeUpcomingExceptManualItems(player: Player) {
        val current = player.currentMediaItemIndex
        if (current == C.INDEX_UNSET) return
        var end = player.mediaItemCount - 1
        while (end > current) {
            if (player.getMediaItemAt(end).isManualQueued) {
                end--
                continue
            }
            var start = end
            while (start - 1 > current && !player.getMediaItemAt(start - 1).isManualQueued) {
                start--
            }
            player.removeMediaItems(start, end + 1)
            end = start - 1
        }
    }

    /**
     * Builds a smart shuffled MediaItem list following PixelMusic's pinning rules:
     * - When [keepHistory] is true (toggling shuffle on mid-queue), already-played items
     *   before [currentIndex] stay in front in order.
     * - The currently playing item stays pinned at its anchor.
     * - Manually queued upcoming items stay pinned right after current in FIFO order.
     * - Regular upcoming queue items are Fisher-Yates shuffled.
     * - Autoplay items stay pinned at the tail in their radio order.
     *
     * Returns Pair(reorderedMediaItems, newCurrentIndex).
     */
    fun buildSmartShuffledMediaItems(
        items: List<MediaItem>,
        currentIndex: Int,
        keepHistory: Boolean = true,
        random: Random = Random.Default
    ): Pair<List<MediaItem>, Int> {
        if (items.size <= 1) return items to currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val safeCurrent = currentIndex.coerceIn(0, items.lastIndex)
        val currentItem = items[safeCurrent]

        val history = if (keepHistory && safeCurrent > 0) {
            items.subList(0, safeCurrent)
        } else {
            emptyList()
        }

        val manual = ArrayList<MediaItem>()
        val regular = ArrayList<MediaItem>()
        val autoplay = ArrayList<MediaItem>()

        val startScan = if (keepHistory) safeCurrent + 1 else 0
        for (i in startScan until items.size) {
            if (i == safeCurrent) continue
            val item = items[i]
            when {
                item.isAutoplayItem -> autoplay += item
                i > safeCurrent && item.isManualQueued -> manual += item
                else -> regular += item
            }
        }

        val shuffledRegular = fisherYatesCopy(regular, random)
        val result = ArrayList<MediaItem>(items.size)
        result.addAll(history)
        val newCurrentIndex = result.size
        result.add(currentItem)
        result.addAll(manual)
        result.addAll(shuffledRegular)
        result.addAll(autoplay)
        return result to newCurrentIndex
    }
}
