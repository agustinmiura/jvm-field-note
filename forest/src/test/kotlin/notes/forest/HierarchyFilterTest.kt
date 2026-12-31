package notes.forest

import kotlin.rem
import kotlin.test.Test
import kotlin.test.assertEquals

class HierarchyFilterTest {
    @Test
    fun testFilter() {
        val unfiltered = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11),
            intArrayOf(0, 1, 2, 3, 1, 0, 1, 0, 1, 1, 2),
        )
        val filteredActual = unfiltered.filter { nodeId -> nodeId % 3 != 0 }
        val filteredExpected = ArrayBasedHierarchy(
            intArrayOf(1, 2, 5, 8, 10, 11),
            intArrayOf(0, 1, 1, 0, 1, 2),
        )

        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun testEmptyHierarchy() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(),
            intArrayOf()
        )
        val filteredActual: Hierarchy = unfiltered.filter { nodeId -> nodeId % 3 != 0 }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(),
            intArrayOf()
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun testSingleNodeKept() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1),
            intArrayOf(0)
        )
        val filteredActual: Hierarchy = unfiltered.filter { nodeId -> nodeId % 3 != 0 }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1),
            intArrayOf(0)
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())

    }

    @Test
    fun testSingleNodeFailure() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1),
            intArrayOf(0)
        )
        val filteredActual: Hierarchy = unfiltered.filter { nodeId -> false }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(),
            intArrayOf()
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun keepAll() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4),
            intArrayOf(0, 1, 2, 3)
        )
        val filteredActual: Hierarchy = unfiltered.filter { true }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4),
            intArrayOf(0, 1, 2, 3)
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun allRemoved() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(1, 2, 3, 4),
            intArrayOf(0, 1, 2, 3)
        )
        val filteredActual: Hierarchy = unfiltered.filter { false }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(),
            intArrayOf()
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    @Test
    fun nestedFailuresAndBigIds() {
        val unfiltered: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(100,200,300,400,500,600),
            intArrayOf(0,1,2,3,4,1)
        )
        val filteredActual: Hierarchy = unfiltered.filter { it != 200 && it != 500  }
        val filteredExpected: Hierarchy = ArrayBasedHierarchy(
            intArrayOf(100, 600),
            intArrayOf(0, 1)
        )
        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

    /**
     * A Hierarchy backed by a List<Pair<Int, Int>> instead of two IntArrays.
     * Each pair is (nodeId, depth).
     */
    private class ListBackedHierarchy(
        private val nodes: List<Pair<Int, Int>>,
    ) : Hierarchy {
        override val size: Int get() = nodes.size
        override fun nodeId(index: Int): Int = nodes[index].first
        override fun depth(index: Int): Int = nodes[index].second
    }

    @Test
    fun filterWorksWithAnyHierarchyImplementation() {
        val custom = ListBackedHierarchy(
            listOf(
                1 to 0, 2 to 1, 3 to 2, 4 to 3, 5 to 1,
                6 to 0, 7 to 1, 8 to 0, 9 to 1, 10 to 1, 11 to 2
            )
        )

        val filteredActual = custom.filter { nodeId -> nodeId % 3 != 0 }

        val filteredExpected = ArrayBasedHierarchy(
            intArrayOf(1, 2, 5, 8, 10, 11),
            intArrayOf(0, 1, 1, 0, 1, 2)
        )

        assertEquals(filteredExpected.formatString(), filteredActual.formatString())
    }

}

