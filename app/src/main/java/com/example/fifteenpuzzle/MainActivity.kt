package com.example.fifteenpuzzle

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var game: GameView
    private var resumed = false
    private var statisticsOpen = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val padding = (12 * resources.displayMetrics.density).toInt()
        findViewById<View>(R.id.root).setOnApplyWindowInsetsListener { view, insets ->
            @Suppress("DEPRECATION")
            view.setPadding(padding + insets.systemWindowInsetLeft, padding + insets.systemWindowInsetTop,
                padding + insets.systemWindowInsetRight, padding + insets.systemWindowInsetBottom)
            insets
        }
        game = findViewById(R.id.gameView)
        val undo = findViewById<Button>(R.id.btnUndo)
        val update = {
            findViewById<TextView>(R.id.status).text = getString(R.string.status, game.moves, game.formattedTime)
            findViewById<TextView>(R.id.best).text = getString(R.string.best, game.gridSize, if (game.best == 0) "—" else game.best.toString())
            undo.isEnabled = game.canUndo
        }
        game.onStateChanged = update; update()
        undo.setOnClickListener { game.undoMove() }
        findViewById<Button>(R.id.btnReset).setOnClickListener { game.resetGame() }
        findViewById<RadioGroup>(R.id.sizes).setOnCheckedChangeListener { _, checked ->
            val size = when (checked) { R.id.size3 -> 3; R.id.size5 -> 5; else -> 4 }
            if (size != game.gridSize) game.resetGame(size)
        }
        findViewById<Button>(R.id.btnStats).setOnClickListener {
            val stats = game.statistics
            statisticsOpen = true; game.pause()
            AlertDialog.Builder(this).setTitle(R.string.statistics)
                .setMessage(getString(R.string.stats_format, stats.played, stats.wins, stats.averageMoves))
                .setPositiveButton(R.string.close, null).setOnDismissListener { statisticsOpen = false; if (resumed && !isFinishing) game.resume() }.show()
        }
    }
    override fun onResume() { super.onResume(); resumed = true; if (!statisticsOpen) game.resume() }
    override fun onPause() { resumed = false; game.pause(); super.onPause() }
}
