package com.example.snakey

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import kotlin.random.Random

enum class Direction {
    UP, DOWN, LEFT, RIGHT
}

data class Cell(val x: Int, val y: Int)

data class GameState(
    val snake: List<Cell>,
    val food: Cell,
    val score: Int = 0,
    val isGameOver: Boolean = false,
    val isGameWon: Boolean = false
)

class SnakeGameEngine(
    initialDirection: Direction = Direction.RIGHT,
    initialState: GameState? = null
) {

    companion object {
        const val COLUMNS = 18
        const val ROWS = 21

        /**
         * Custom Saver for rememberSaveable to preserve SnakeGameEngine state across
         * configuration changes (e.g. screen rotation) and process recreation.
         */
        val Saver: Saver<SnakeGameEngine, Any> = listSaver(
            save = { engine ->
                val state = engine.state
                val snakeFlatList = state.snake.flatMap { listOf(it.x, it.y) }
                listOf(
                    snakeFlatList,
                    listOf(state.food.x, state.food.y),
                    state.score,
                    state.isGameOver,
                    state.isGameWon,
                    engine.currentDirection.name,
                    engine.nextDirection.name,
                    engine.lastExecutedDirection.name
                )
            },
            restore = { list ->
                @Suppress("UNCHECKED_CAST")
                val snakeFlatList = list[0] as List<Int>
                val snakeCells = snakeFlatList.chunked(2).map { Cell(it[0], it[1]) }
                @Suppress("UNCHECKED_CAST")
                val foodCoords = list[1] as List<Int>
                val foodCell = Cell(foodCoords[0], foodCoords[1])
                val score = list[2] as Int
                val isGameOver = list[3] as Boolean
                val isGameWon = list[4] as Boolean
                val currentDirection = Direction.valueOf(list[5] as String)
                val nextDirection = Direction.valueOf(list[6] as String)
                val lastExecutedDirection = Direction.valueOf(list[7] as String)

                val restoredState = GameState(
                    snake = snakeCells,
                    food = foodCell,
                    score = score,
                    isGameOver = isGameOver,
                    isGameWon = isGameWon
                )

                SnakeGameEngine(initialDirection = currentDirection, initialState = restoredState).apply {
                    this.nextDirection = nextDirection
                    this.lastExecutedDirection = lastExecutedDirection
                }
            }
        )
    }

    var currentDirection: Direction = initialDirection
        private set
    var nextDirection: Direction = initialDirection
        private set
    var lastExecutedDirection: Direction = initialDirection
        private set

    var state: GameState by mutableStateOf(initialState ?: createInitialState())
        private set

    private fun createInitialState(): GameState {
        val initialSnake = listOf(
            Cell(COLUMNS / 2, ROWS / 2),
            Cell(COLUMNS / 2 - 1, ROWS / 2),
            Cell(COLUMNS / 2 - 2, ROWS / 2)
        )
        val food = generateFood(initialSnake) ?: Cell(0, 0)
        return GameState(
            snake = initialSnake,
            food = food,
            score = 0,
            isGameOver = false,
            isGameWon = false
        )
    }

    private fun generateFood(snake: List<Cell>): Cell? {
        val snakeSet = snake.toSet()
        val emptyCells = ArrayList<Cell>(COLUMNS * ROWS - snake.size)
        for (x in 0 until COLUMNS) {
            for (y in 0 until ROWS) {
                val cell = Cell(x, y)
                if (cell !in snakeSet) {
                    emptyCells.add(cell)
                }
            }
        }
        if (emptyCells.isEmpty()) return null
        return emptyCells[Random.nextInt(emptyCells.size)]
    }

    /**
     * Updates the requested direction for the next tick.
     * Checks against [lastExecutedDirection] to prevent rapid multi-keypress 180° self-collisions.
     */
    fun changeDirection(newDirection: Direction) {
        val isOpposite = when (newDirection) {
            Direction.UP -> lastExecutedDirection == Direction.DOWN
            Direction.DOWN -> lastExecutedDirection == Direction.UP
            Direction.LEFT -> lastExecutedDirection == Direction.RIGHT
            Direction.RIGHT -> lastExecutedDirection == Direction.LEFT
        }
        if (!isOpposite) {
            nextDirection = newDirection
        }
    }

    fun move() {
        if (state.isGameOver) return

        currentDirection = nextDirection
        lastExecutedDirection = currentDirection

        val head = state.snake.first()
        val newHead = when (currentDirection) {
            Direction.UP -> Cell(head.x, head.y - 1)
            Direction.DOWN -> Cell(head.x, head.y + 1)
            Direction.LEFT -> Cell(head.x - 1, head.y)
            Direction.RIGHT -> Cell(head.x + 1, head.y)
        }

        // Check boundary collision
        if (newHead.x !in 0 until COLUMNS || newHead.y !in 0 until ROWS) {
            state = state.copy(isGameOver = true)
            return
        }

        // Check self collision (ignoring tail if tail is moving away unless food was just eaten)
        val isEatingFood = (newHead == state.food)
        val bodyToCheck = if (isEatingFood) state.snake else state.snake.dropLast(1)
        if (bodyToCheck.contains(newHead)) {
            state = state.copy(isGameOver = true)
            return
        }

        val newSnake = mutableListOf(newHead)
        var newScore = state.score
        var newFood = state.food

        if (isEatingFood) {
            newSnake.addAll(state.snake)
            newScore += 1
            val nextFood = generateFood(newSnake)
            if (nextFood == null) {
                // Snake filled the entire board - Victory!
                state = state.copy(
                    snake = newSnake,
                    score = newScore,
                    isGameOver = true,
                    isGameWon = true
                )
                return
            }
            newFood = nextFood
        } else {
            newSnake.addAll(state.snake.dropLast(1))
        }

        state = state.copy(
            snake = newSnake,
            food = newFood,
            score = newScore
        )
    }

    fun reset() {
        currentDirection = Direction.RIGHT
        nextDirection = Direction.RIGHT
        lastExecutedDirection = Direction.RIGHT
        state = createInitialState()
    }
}
