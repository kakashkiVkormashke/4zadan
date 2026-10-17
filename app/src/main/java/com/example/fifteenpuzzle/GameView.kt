package com.example.fifteenpuzzle

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs
import kotlin.math.min
import java.util.Locale

class GameView(context: Context, attrs: AttributeSet?) : View(context, attrs) {
    private val game = GameEngine()
    private val prefs = context.getSharedPreferences("fifteen", Context.MODE_PRIVATE)
    val statistics = GameStatistics(prefs.getInt("played", 0), prefs.getInt("wins", 0), prefs.getLong("total_moves", 0))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animation: ValueAnimator? = null
    private var moving: TileMove? = null
    private var progress = 1f
    private var active = false
    private var elapsedMillis = 0L
    private var lastTick = 0L
    private var touchX = 0f
    private var touchY = 0f
    private var downCell = -1
    private val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
    var onStateChanged: (() -> Unit)? = null
    val gridSize get() = game.size
    val moves get() = game.moves
    val canUndo get() = game.canUndo && animation == null
    val best get() = prefs.getInt("best_${game.size}", 0)
    val formattedTime: String get() {
        val seconds = elapsedMillis / 1000
        return String.format(Locale.getDefault(), "%02d:%02d", seconds / 60, seconds % 60)
    }
    private val timer = object : Runnable {
        override fun run() {
            tick(); onStateChanged?.invoke()
            if (active && !game.won) postDelayed(this, 200)
        }
    }

    init { statistics.startGame(); saveStats() }

    private fun saveStats() {
        prefs.edit().putInt("played", statistics.played).putInt("wins", statistics.wins)
            .putLong("total_moves", statistics.totalWinningMoves).apply()
    }
    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (active && !game.won) elapsedMillis += (now - lastTick).coerceAtLeast(0)
        lastTick = now
    }
    fun resume() { if (!active) { active = true; lastTick = SystemClock.elapsedRealtime(); removeCallbacks(timer); post(timer) } }
    fun pause() { tick(); active = false; removeCallbacks(timer); stopAnimation(); saveStats() }
    fun resetGame(size: Int = game.size) {
        stopAnimation(); game.reset(size); statistics.startGame(); saveStats()
        elapsedMillis = 0; lastTick = SystemClock.elapsedRealtime()
        if (active) { removeCallbacks(timer); post(timer) }
        changed()
    }
    fun undoMove() {
        if (animation != null) return
        tick()
        val move = game.undo() ?: return
        lastTick = SystemClock.elapsedRealtime()
        if (active) { removeCallbacks(timer); post(timer) }
        animate(move); changed()
    }
    private fun makeMove(index: Int) {
        if (animation != null) return
        tick()
        val move = game.move(index) ?: return
        if (game.won) {
            statistics.recordWin(game.moves)
            if (best == 0 || game.moves < best) prefs.edit().putInt("best_${game.size}", game.moves).apply()
            saveStats(); removeCallbacks(timer)
        }
        animate(move); changed()
    }
    private fun changed() { invalidate(); onStateChanged?.invoke() }
    private fun stopAnimation() {
        animation?.removeAllListeners(); animation?.cancel(); animation = null; moving = null; progress = 1f
        invalidate()
    }
    private fun animate(move: TileMove) {
        moving = move; progress = 0f
        animation = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 150
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animator: Animator) { animation = null; moving = null; changed() }
            })
            start()
        }
    }
    private val fieldSize get() = min(width, height).toFloat()
    private val left get() = (width - fieldSize) / 2
    private val top get() = (height - fieldSize) / 2
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val field = fieldSize
        if (field <= 0) return
        val cell = field / game.size
        paint.color = Color.parseColor("#BBADA0")
        canvas.drawRoundRect(left, top, left + field, top + field, 12f, 12f, paint)
        game.board.forEachIndexed { index, value ->
            if (value != 0 && index != moving?.to) drawTile(canvas, value, index % game.size.toFloat(), (index / game.size).toFloat(), index, cell)
        }
        moving?.let {
            val x = it.from % game.size + (it.to % game.size - it.from % game.size) * progress
            val y = it.from / game.size + (it.to / game.size - it.from / game.size) * progress
            drawTile(canvas, it.value, x, y, if (progress >= 1f) it.to else -1, cell)
        }
        if (game.won && animation == null) {
            paint.color = 0xCC000000.toInt()
            canvas.drawRoundRect(left, top + field * 0.35f, left + field, top + field * 0.65f, 12f, 12f, paint)
            paint.color = Color.parseColor("#76FF03"); paint.textAlign = Paint.Align.CENTER
            paint.textSize = field * 0.11f; paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText("ПОБЕДА!", left + field / 2, top + field / 2 - (paint.ascent() + paint.descent()) / 2, paint)
        }
    }
    private fun drawTile(canvas: Canvas, value: Int, column: Float, row: Float, index: Int, cell: Float) {
        val padding = cell * 0.045f
        val x = left + column * cell; val y = top + row * cell
        paint.color = Color.parseColor(if (value == index + 1) "#00C853" else "#4E79A7")
        canvas.drawRoundRect(x + padding, y + padding, x + cell - padding, y + cell - padding, cell * 0.07f, cell * 0.07f, paint)
        paint.color = Color.WHITE; paint.textSize = cell * 0.42f
        paint.typeface = Typeface.DEFAULT_BOLD; paint.textAlign = Paint.Align.CENTER
        canvas.drawText(value.toString(), x + cell / 2, y + cell / 2 - (paint.ascent() + paint.descent()) / 2, paint)
    }
    private fun hit(x: Float, y: Float): Int {
        val field = fieldSize
        if (field <= 0 || x < left || x >= left + field || y < top || y >= top + field) return -1
        val cell = field / game.size
        return ((y - top) / cell).toInt() * game.size + ((x - left) / cell).toInt()
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { touchX = event.x; touchY = event.y; downCell = hit(event.x, event.y) }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> downCell = -1
            MotionEvent.ACTION_UP -> {
                val index = hit(event.x, event.y)
                if (index >= 0 && index == downCell && abs(event.x - touchX) <= slop && abs(event.y - touchY) <= slop) {
                    performClick(); makeMove(index)
                }
                downCell = -1
            }
        }
        return true
    }
    override fun performClick(): Boolean { super.performClick(); return true }
}
