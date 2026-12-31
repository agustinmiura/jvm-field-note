package notes.forest

/**
 * A `Hierarchy` stores an arbitrary _forest_ (an ordered collection of ordered trees)
 * as an array of node IDs in the order of DFS traversal, combined with a parallel array
 * of node depths.
 *
 * Parent-child relationships are identified by the position in the array and the associated
 * depth. Each tree root has depth 0, its children have depth 1 and follow it in the array,
 * their children have depth 2 and follow them, etc.
 *
 * Example:
 * ```
 * nodeIds: 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
 * depths:  0, 1, 2, 3, 1, 0, 1, 0, 1, 1, 2
 * ```
 *
 * The forest can be visualized as:
 * ```
 * 1
 * - 2
 * - - 3
 * - - - 4
 * - 5
 * 6
 * - 7
 * 8
 * - 9
 * - 10
 * - - 11
 * ```
 *
 * Invariants on the depths array:
 *  * The depth of the first element is 0.
 *  * If the depth of a node is `D`, the depth of the next node in the array can be:
 *      * `D + 1` if the next node is a child of this node;
 *      * `D` if the next node is a sibling of this node;
 *      * `d < D` - in this case the next node is not related to this node.
 */
interface Hierarchy {
    /** The number of nodes in the hierarchy. */
    val size: Int

    /**
     * Returns the unique ID of the node identified by the hierarchy index.
     * The depth for this node will be `depth(index)`.
     *
     * @param index must be non-negative and less than [size]
     */
    fun nodeId(index: Int): Int

    /**
     * Returns the depth of the node identified by the hierarchy index.
     * The unique ID for this node will be `nodeId(index)`.
     *
     * @param index must be non-negative and less than [size]
     */
    fun depth(index: Int): Int

    fun formatString(): String {
        return (0 until size).joinToString(
            separator = ", ",
            prefix = "[",
            postfix = "]",
        ) { i -> "${nodeId(i)}:${depth(i)}" }
    }
}

/**
 * A node is present in the filtered hierarchy iff its node ID passes the predicate
 * and all of its ancestors pass it as well.
 */
fun Hierarchy.filter(nodeIdPredicate: (Int) -> Boolean): Hierarchy {

    val conditions = BooleanArray(size)
    for (i in 0 until size) {
        conditions[i] = nodeIdPredicate(nodeId(i))
    }

    val rootIndices = mutableListOf<Int>()
    for (i in 0 until size) {
        if (depth(i) == 0) {
            rootIndices.add(i)
        }
    }

    val filteredIds = mutableListOf<Int>()
    val filteredDepths = mutableListOf<Int>()

    for (rootIndex in rootIndices) {
        if (!conditions[rootIndex]) {
            continue // a failing root removes its whole tree
        }

        filteredIds.add(nodeId(rootIndex))
        filteredDepths.add(depth(rootIndex))

        /*
        * Depth of the paths that failed .
        * */
        val failedDepths = ArrayDeque<Int>()

        /*
        * Navigate the tree
        * */
        var index = rootIndex + 1
        while (index < size && depth(index) != 0) {
            val d = depth(index)

            /*
            * Clean the depths if we moved to another tree
            * */
            while (failedDepths.isNotEmpty() && failedDepths.last() >= d) {
                failedDepths.removeLast()
            }

            if (!conditions[index]) {
                /**
                 * This node has a condition that failed so all the children must be prunned
                 */
                failedDepths.addLast(d)
            } else if (failedDepths.isEmpty()) {
                /**
                 * Node is working add it .
                 */
                filteredIds.add(nodeId(index))
                filteredDepths.add(d)
            }
            /*
            * Node is ok in this case but the parent failed or other node .
            * Not adding it
            * */
            index++
        }
    }

    return ArrayBasedHierarchy(filteredIds.toIntArray(), filteredDepths.toIntArray())
}

class ArrayBasedHierarchy(
    private val myNodeIds: IntArray,
    private val myDepths: IntArray,
) : Hierarchy {
    override val size: Int = myDepths.size

    override fun nodeId(index: Int): Int = myNodeIds[index]

    override fun depth(index: Int): Int = myDepths[index]
}

