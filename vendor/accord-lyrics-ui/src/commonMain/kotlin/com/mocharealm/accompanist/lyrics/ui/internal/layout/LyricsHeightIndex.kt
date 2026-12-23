package com.mocharealm.accompanist.lyrics.ui.internal.layout


internal class LyricsHeightIndex(heights: IntArray, spacingAfter: IntArray) {
    constructor(heights: IntArray, spacing: Int) : this(
        heights,
        IntArray(heights.size) { if (it < heights.lastIndex) spacing else 0 },
    )

    private val values = heights.copyOf()
    private val spacings = spacingAfter.copyOf().also {
        require(it.size == heights.size) { "Spacing array must match the item count" }
    }
    private val tree = DoubleArray(values.size + 1)
    val size
        get() = values.size

    private var totalExtent = 0.0
    private val highestBit = if (values.isEmpty()) 0 else 1 shl (31 - values.size.countLeadingZeroBits())

    init {
        for (i in values.indices) {
            val value = extent(i)
            totalExtent += value
            tree[i + 1] += value
            val parent = (i + 1) + ((i + 1) and -(i + 1))
            if (parent < tree.size) tree[parent] += tree[i + 1]
        }
    }

    private fun extent(index: Int) = values[index].toDouble() + spacings[index]

    fun spacingAfter(index: Int) = spacings[index]

    fun height(index: Int) = values[index]

    fun update(index: Int, height: Int) {
        val delta = height.toDouble() - values[index]
        if (delta == 0.0) return
        values[index] = height
        addExtentDelta(index, delta)
    }

    private fun addExtentDelta(index: Int, delta: Double) {
        totalExtent += delta
        var i = index + 1
        while (i < tree.size) {
            tree[i] += delta
            i += i and -i
        }
    }

    fun top(index: Int): Double {
        var i = index.coerceIn(0, size)
        var sum = 0.0
        while (i > 0) {
            sum += tree[i]
            i -= i and -i
        }
        return sum
    }

    val total
        get() = totalExtent

    fun itemAt(position: Double): Int {
        if (size == 0) return 0
        var index = 0
        var sum = 0.0
        var bit = highestBit
        while (bit != 0) {
            val next = index + bit
            if (next <= size && sum + tree[next] <= position) {
                sum += tree[next]
                index = next
            }
            bit = bit shr 1
        }
        var result = index.coerceAtMost(size - 1)
        // A zero-height timeline row (such as a collapsed interlude) still needs to be
        // selectable when it sits exactly at the viewport origin. Otherwise prefix-search
        // skips it and the lazy list never composes it when auto-follow targets that row.
        while (
            result > 0 &&
                extent(result - 1) == 0.0 &&
                kotlin.math.abs(top(result) - position) < 0.0001
        ) result--
        return result
    }
}
