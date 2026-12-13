package com.example.snakey

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SnakeGameEngineTest {

    private lateinit var engine: SnakeGameEngine

    @Before
    fun setUp() {
        engine = SnakeGameEngine()
    }

    @Test
    fun initialState_isCorrect() {
        val state = engine.state
        assertEquals(3, state.snake.size)
        assertEquals(0, state.score)
        assertFalse(state.isGameOver)
        assertFalse(state.isGameWon)

        // Verify food is within grid bounds
        assertTrue(state.food.x in 0 until SnakeGameEngine.COLUMNS)
        assertTrue(state.food.y in 0 until SnakeGameEngine.ROWS)

        // Verify food is not on top of snake
        assertFalse(state.snake.contains(state.food))
    }

    @Test
    fun move_movesSnakeInCurrentDirection() {
        val initialHead = engine.state.snake.first()
        engine.move()
        val newHead = engine.state.snake.first()

        // Moving RIGHT initially: x should increase by 1, y stays same
        assertEquals(initialHead.x + 1, newHead.x)
        assertEquals(initialHead.y, newHead.y)
    }

    @Test
    fun changeDirection_preventsDirect180DegreeTurn() {
        // Initial direction is RIGHT. Changing directly to LEFT should be ignored.
        engine.changeDirection(Direction.LEFT)
        assertEquals(Direction.RIGHT, engine.nextDirection)

        engine.move()
        assertEquals(Direction.RIGHT, engine.currentDirection)
    }

    @Test
    fun changeDirection_allowsValidTurns() {
        // Initial direction is RIGHT. Turn UP.
        engine.changeDirection(Direction.UP)
        assertEquals(Direction.UP, engine.nextDirection)

        engine.move()
        assertEquals(Direction.UP, engine.currentDirection)
    }

    @Test
    fun changeDirection_preventsRapidDoubleTurn180Crash() {
        // Moving RIGHT. Rapidly press DOWN then LEFT before move() ticks.
        engine.changeDirection(Direction.DOWN)
        // At this point nextDirection is DOWN, lastExecutedDirection is RIGHT.
        // Second rapid keypress LEFT: LEFT is opposite to lastExecutedDirection (RIGHT), so it must be rejected!
        engine.changeDirection(Direction.LEFT)

        assertEquals(Direction.DOWN, engine.nextDirection)

        engine.move()
        assertEquals(Direction.DOWN, engine.currentDirection)
        assertFalse(engine.state.isGameOver)
    }

    @Test
    fun wallCollision_causesGameOver() {
        // Move RIGHT until hitting right boundary
        val stepsToRightWall = SnakeGameEngine.COLUMNS - (engine.state.snake.first().x + 1) + 1
        repeat(stepsToRightWall) {
            engine.move()
        }

        assertTrue(engine.state.isGameOver)
    }

    @Test
    fun reset_restoresInitialState() {
        engine.move()
        engine.move()
        engine.reset()

        val state = engine.state
        assertEquals(3, state.snake.size)
        assertEquals(0, state.score)
        assertFalse(state.isGameOver)
        assertEquals(Direction.RIGHT, engine.currentDirection)
    }
}
