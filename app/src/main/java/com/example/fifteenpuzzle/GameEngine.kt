package com.example.fifteenpuzzle

import kotlin.math.abs
import kotlin.random.Random

data class PuzzleState(val size: Int, val cells: IntArray, val moves: Int)
data class TileMove(val value: Int, val from: Int, val to: Int)

class GameEngine(private val random: Random = Random.Default) {
    var size = 4; private set
    var board = IntArray(16); private set
    var emptyIndex = 15; private set
    var moves = 0; private set
    val won get() = board.indices.all { board[it] == if (it == board.lastIndex) 0 else it + 1 }
    private val history = ArrayDeque<TileMove>()
    val canUndo get() = history.isNotEmpty()

    init { reset() }

    fun reset(newSize: Int = size) {
        require(newSize in 3..5)
        size = newSize; board = IntArray(size * size) { if (it == size * size - 1) 0 else it + 1 }
        emptyIndex = board.lastIndex; moves = 0; history.clear()
        var previousEmpty = -1
        repeat(size * size * size * 10) {
            val options = board.indices.filter { canMove(it) && it != previousEmpty }
            val selected = options.random(random)
            previousEmpty = emptyIndex
            swap(selected)
        }
        if (won) swap(board.lastIndex - 1)
    }

    fun canMove(index: Int): Boolean = index in board.indices &&
        abs(index / size - emptyIndex / size) + abs(index % size - emptyIndex % size) == 1

    fun move(index: Int): TileMove? {
        if (won || !canMove(index)) return null
        val movement = TileMove(board[index], index, emptyIndex)
        swap(index); moves++; history.addLast(movement)
        return movement
    }

    fun undo(): TileMove? {
        if (history.isEmpty()) return null
        val movement = history.removeLast()
        swap(movement.to); moves--
        return TileMove(movement.value, movement.to, movement.from)
    }

    private fun swap(index: Int) {
        board[emptyIndex] = board[index]; board[index] = 0; emptyIndex = index
    }

    fun snapshot() = PuzzleState(size, board.copyOf(), moves)

    fun restore(state: PuzzleState): Boolean {
        if (state.size !in 3..5 || state.moves < 0 || state.cells.size != state.size * state.size ||
            state.cells.sorted() != (state.cells.indices).toList() || !isSolvable(state.cells, state.size)) return false
        size = state.size; board = state.cells.copyOf(); moves = state.moves
        emptyIndex = board.indexOf(0); history.clear()
        return true
    }

    companion object {
        fun isSolvable(cells: IntArray, size: Int): Boolean {
            if (size !in 3..5 || cells.size != size * size || cells.sorted() != cells.indices.toList()) return false
            var inversions = 0
            for (i in cells.indices) for (j in i + 1 until cells.size) {
                if (cells[i] != 0 && cells[j] != 0 && cells[i] > cells[j]) inversions++
            }
            val rowFromBottom = size - cells.indexOf(0) / size
            return if (size % 2 == 1) inversions % 2 == 0 else (inversions + rowFromBottom) % 2 == 1
        }
    }
}

/** A win is recorded once per puzzle, even if the player undoes and wins again. */
class GameStatistics(var played: Int = 0, var wins: Int = 0, var totalWinningMoves: Long = 0) {
    private var recorded = false
    fun startGame() { played++; recorded = false }
    fun recordWin(moves: Int): Boolean {
        if (recorded) return false
        wins++; totalWinningMoves += moves; recorded = true
        return true
    }
    val averageMoves get() = if (wins == 0) 0.0 else totalWinningMoves.toDouble() / wins
}
