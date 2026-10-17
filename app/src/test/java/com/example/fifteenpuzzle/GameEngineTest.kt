package com.example.fifteenpuzzle

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class GameEngineTest {
    private fun nearWin(size: Int = 4) = GameEngine(Random(3)).apply {
        val cells = IntArray(size * size) { if (it == size * size - 1) 0 else it + 1 }
        cells[cells.lastIndex] = cells[cells.lastIndex - 1]; cells[cells.lastIndex - 1] = 0
        assertTrue(restore(PuzzleState(size, cells, 0)))
    }
    @Test fun shuffleAlwaysHasOneBlankEveryNumberAndSolvableParity() {
        for (size in 3..5) repeat(60) { seed ->
            val g = GameEngine(Random(seed)); g.reset(size)
            assertEquals((0 until size * size).toList(), g.board.sorted())
            assertTrue(GameEngine.isSolvable(g.board, size)); assertFalse(g.won)
            assertEquals(0, g.moves); assertFalse(g.canUndo)
        }
    }
    @Test fun horizontalAndVerticalNeighborsCanMove() {
        val g = nearWin()
        assertTrue(g.canMove(13)); assertTrue(g.canMove(15)); assertTrue(g.canMove(10))
        assertFalse(g.canMove(14)); assertFalse(g.canMove(9)); assertFalse(g.canMove(0))
    }
    @Test fun rowBoundaryIsNotAdjacent() {
        val g = GameEngine(Random(2))
        val cells = intArrayOf(1,2,0,4,5,3,7,8,6)
        assertTrue(g.restore(PuzzleState(3, cells, 0)))
        assertFalse(g.canMove(3)); assertTrue(g.canMove(5)); assertTrue(g.canMove(1))
    }
    @Test fun invalidMovesDoNotChangeBoardCountOrHistory() {
        val g = nearWin(); val before = g.board.copyOf()
        for (index in listOf(-1,16,0,14,9)) assertNull(g.move(index))
        assertArrayEquals(before, g.board); assertEquals(0, g.moves); assertFalse(g.canUndo)
    }
    @Test fun winningMoveCountsOnceAndStopsFurtherMoves() {
        for (size in 3..5) {
            val g = nearWin(size)
            val movement = g.move(g.board.lastIndex)
            assertNotNull(movement); assertTrue(g.won); assertEquals(1, g.moves)
            assertNull(g.move(g.board.lastIndex - 1)); assertEquals(1, g.moves)
        }
    }
    @Test fun undoVictoryRestoresBoardAndCounter() {
        val g = nearWin(); val before = g.board.copyOf()
        val forward = g.move(15)!!
        val backward = g.undo()!!
        assertEquals(forward.from, backward.to); assertEquals(forward.to, backward.from)
        assertArrayEquals(before, g.board); assertFalse(g.won); assertEquals(0, g.moves)
        assertNull(g.undo())
    }
    @Test fun multipleUndosRestoreExactStartingState() {
        val g = nearWin(); val before = g.board.copyOf()
        g.move(10); g.move(9); g.move(13)
        assertEquals(3, g.moves)
        repeat(3) { assertNotNull(g.undo()) }
        assertArrayEquals(before, g.board); assertEquals(0, g.moves)
    }
    @Test fun resetChangesSizeAndClearsMovesAndHistory() {
        val g = nearWin(); g.move(10); g.reset(5)
        assertEquals(25, g.board.size); assertEquals(0, g.moves); assertFalse(g.canUndo); assertFalse(g.won)
    }
    @Test fun rejectsUnsolvableOrMalformedRestoration() {
        val g = nearWin(); val before = g.board.copyOf()
        val invalid = IntArray(16) { if (it == 15) 0 else it + 1 }; invalid[0] = 2; invalid[1] = 1
        assertFalse(g.restore(PuzzleState(4, invalid, 0)))
        assertFalse(g.restore(PuzzleState(4, IntArray(16), 0)))
        assertFalse(g.restore(PuzzleState(4, before, -1)))
        assertArrayEquals(before, g.board)
    }
    @Test fun snapshotIsIndependentAndRestoreCopiesCells() {
        val g = nearWin(); val state = g.snapshot()
        val restored = GameEngine(Random(4)); assertTrue(restored.restore(state))
        state.cells.fill(0)
        assertArrayEquals(g.board, restored.board)
    }
    @Test fun statisticsCountEachPuzzleOnceDespiteUndoAndRewin() {
        val stats = GameStatistics()
        stats.startGame(); assertTrue(stats.recordWin(20)); assertFalse(stats.recordWin(18))
        stats.startGame(); assertTrue(stats.recordWin(30))
        stats.startGame()
        assertEquals(3, stats.played); assertEquals(2, stats.wins)
        assertEquals(50L, stats.totalWinningMoves); assertEquals(25.0, stats.averageMoves, 0.001)
    }
    @Test fun noWinsHaveZeroAverage() { assertEquals(0.0, GameStatistics().averageMoves, 0.001) }
}
