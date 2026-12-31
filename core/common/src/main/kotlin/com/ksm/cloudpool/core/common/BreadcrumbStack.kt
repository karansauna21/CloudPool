package com.ksm.cloudpool.core.common

/**
 * Pure Kotlin breadcrumb entry and safe stack operations for Drive / SAF folder navigation.
 */
data class BreadcrumbNode(
    val id: String,
    val name: String,
)

object BreadcrumbStack {

    /**
     * Opens [targetFolder] on top of [current], ensuring a valid root node exists first.
     * If [switchedAccount] is true or [current] is empty, starts fresh from [rootNode].
     */
    fun pushFolder(
        current: List<BreadcrumbNode>,
        rootNode: BreadcrumbNode,
        targetFolder: BreadcrumbNode,
        switchedAccount: Boolean = false,
        ancestorChain: List<BreadcrumbNode> = emptyList(),
    ): List<BreadcrumbNode> {
        if (targetFolder.id == rootNode.id) {
            return listOf(rootNode)
        }
        if (ancestorChain.isNotEmpty()) {
            val normalized = buildList {
                add(rootNode)
                ancestorChain.forEach { node ->
                    if (node.id != rootNode.id && none { it.id == node.id }) {
                        add(node)
                    }
                }
                if (none { it.id == targetFolder.id }) {
                    add(targetFolder)
                }
            }
            return normalized
        }
        val base = when {
            switchedAccount || current.isEmpty() -> listOf(rootNode)
            current.first().id != rootNode.id -> listOf(rootNode) + current
            else -> current
        }
        val existingIndex = base.indexOfFirst { it.id == targetFolder.id }
        return if (existingIndex >= 0) {
            base.subList(0, existingIndex + 1)
        } else {
            base + targetFolder
        }
    }

    /**
     * Steps up exactly 1 folder level when inside a subfolder.
     * Returns the updated stack and whether navigation was consumed internally.
     */
    fun popOne(current: List<BreadcrumbNode>): Pair<List<BreadcrumbNode>, Boolean> {
        return if (current.size > 1) {
            current.dropLast(1) to true
        } else {
            current to false
        }
    }

    fun jumpTo(current: List<BreadcrumbNode>, index: Int): List<BreadcrumbNode> {
        return if (index in current.indices) current.subList(0, index + 1) else current
    }
}
