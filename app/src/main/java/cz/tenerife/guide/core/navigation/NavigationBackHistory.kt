package cz.tenerife.guide.core.navigation

/**
 * Lightweight, unit-testable navigation history stack for top-level tab switching.
 * Ensures the Back button walks back through visited tabs cleanly and never exits the app.
 */
class NavigationBackHistory<T : Any>(
    initial: T,
    private val maxSize: Int = 40
) {
    private val stack = ArrayDeque<T>().apply { addLast(initial) }

    val current: T
        get() = stack.last()

    val canGoBack: Boolean
        get() = stack.size > 1

    val size: Int
        get() = stack.size

    fun push(destination: T) {
        if (stack.lastOrNull() == destination) return
        stack.addLast(destination)
        while (stack.size > maxSize && stack.size > 1) {
            stack.removeFirst()
        }
    }

    /**
     * Pops the current destination and returns the previous destination to navigate back to,
     * or returns `null` when already at the root entry without popping it.
     */
    fun popBack(): T? {
        if (stack.size <= 1) return null
        stack.removeLast()
        return stack.last()
    }

    fun resetTo(destination: T) {
        stack.clear()
        stack.addLast(destination)
    }
}
