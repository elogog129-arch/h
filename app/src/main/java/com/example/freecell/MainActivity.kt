package com.example.freecell

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.freecell.ui.GameView

class MainActivity : AppCompatActivity() {

    private lateinit var gameView: GameView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        gameView = findViewById(R.id.game_view)

        val gameNumberLabel = findViewById<TextView>(R.id.game_number)
        gameView.onGameChanged = { number ->
            gameNumberLabel.text = getString(R.string.game_number, number)
        }
        gameView.onWin = { showWinDialog() }

        findViewById<Button>(R.id.btn_new).setOnClickListener { confirmNewGame() }
        findViewById<Button>(R.id.btn_undo).setOnClickListener { gameView.undo() }
        findViewById<Button>(R.id.btn_auto).setOnClickListener { gameView.autoPlay() }

        val restored = savedInstanceState?.getLong(KEY_GAME_NUMBER)
        if (restored != null && restored > 0) {
            gameView.newGame(restored)
        } else {
            gameView.newGame()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(KEY_GAME_NUMBER, gameView.currentGameNumber)
    }

    private fun confirmNewGame() {
        AlertDialog.Builder(this)
            .setTitle(R.string.new_game)
            .setMessage(R.string.new_game_confirm)
            .setPositiveButton(R.string.yes) { _, _ -> gameView.newGame() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showWinDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.app_name)
            .setMessage(getString(R.string.you_won, gameView.currentGameNumber))
            .setPositiveButton(R.string.play_again) { _, _ -> gameView.newGame() }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private companion object {
        const val KEY_GAME_NUMBER = "game_number"
    }
}
