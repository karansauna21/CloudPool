package com.ksm.cloudpool.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreadcrumbStackTest {

    private val root = BreadcrumbNode("root-1", "myaccount")

    @Test
    fun pushFolderAlwaysSeedsRootAndStepsBackOneLevel() {
        val afterFirst = BreadcrumbStack.pushFolder(emptyList(), root, BreadcrumbNode("f1", "Photos"))
        assertEquals(listOf(root, BreadcrumbNode("f1", "Photos")), afterFirst)

        val afterSecond = BreadcrumbStack.pushFolder(afterFirst, root, BreadcrumbNode("f2", "2026"))
        assertEquals(3, afterSecond.size)

        val (popped1, consumed1) = BreadcrumbStack.popOne(afterSecond)
        assertTrue(consumed1)
        assertEquals(listOf(root, BreadcrumbNode("f1", "Photos")), popped1)

        val (popped2, consumed2) = BreadcrumbStack.popOne(popped1)
        assertTrue(consumed2)
        assertEquals(listOf(root), popped2)

        val (popped3, consumed3) = BreadcrumbStack.popOne(popped2)
        assertFalse(consumed3)
        assertEquals(listOf(root), popped3)
    }

    @Test
    fun pushFolderWithAncestorChainBuildsCleanPathOnJump() {
        val chain = listOf(
            BreadcrumbNode("parent", "CloudPool Backup"),
            BreadcrumbNode("child", "Images"),
        )
        val jumped = BreadcrumbStack.pushFolder(
            current = listOf(BreadcrumbNode("other-root", "old"), BreadcrumbNode("x", "Temp")),
            rootNode = root,
            targetFolder = BreadcrumbNode("deep", "Vacation"),
            switchedAccount = true,
            ancestorChain = chain,
        )
        assertEquals(
            listOf("root-1", "parent", "child", "deep"),
            jumped.map { it.id },
        )
    }

    @Test
    fun jumpToSlicesStackCleanly() {
        val stack = listOf(root, BreadcrumbNode("a", "A"), BreadcrumbNode("b", "B"), BreadcrumbNode("c", "C"))
        assertEquals(listOf(root, BreadcrumbNode("a", "A")), BreadcrumbStack.jumpTo(stack, 1))
        assertEquals(stack, BreadcrumbStack.jumpTo(stack, 99))
    }
}
