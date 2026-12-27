package io.github.kimi224.musicshield.model

data class WindowSnapshot(
    val windowId: Int,
    val packageName: String,
    val windowType: Int,
    val isActive: Boolean,
    val isFocused: Boolean,
    val activityClass: String?,
    val nodes: List<NodeData>,
)

data class ScreenSize(val width: Int, val height: Int)
