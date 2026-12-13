package com.example.freecell.game

import kotlin.random.Random

class GameEngine {

    val cascades: Array<MutableList<Card>> = Array(8) { mutableListOf() }
    val freeCells: Array<Card?> = arrayOfNulls(4)
    val foundations: Array<MutableList<Card>> = Array(4) { mutableListOf() }
    private val history = mutableListOf<Move>()

    var gameNumber: Long = 1
        private set

    fun newGame(seed: Long = Random.nextLong(1, 1_000_000)) {
        gameNumber = seed.coerceAtLeast(1)
        deal(gameNumber)
    }

    private fun deal(seed: Long) {
        cascades.forEach { it.clear() }
        freeCells.fill(null)
        foundations.forEach { it.clear() }
        history.clear()

        val cards = (51 downTo 0)
            .map { id -> Card(Suit.entries[id / 13], id % 13 + 1) }
            .toMutableList()

        var rnd = seed
        for (pore in 0 until 52) {
            rnd = (214013L * rnd + 2531011L) and 0x7FFFFFFFL
            val ind = ((rnd shr 16) % (52 - pore)).toInt()
            val tmp = cards[pore]
            cards[pore] = cards[pore + ind]
            cards[pore + ind] = tmp
        }

        for (i in 0 until 52) cascades[i % 8].add(cards[i])
    }

    fun isWon(): Boolean = foundations.all { it.size == 13 }

    fun movableRun(from: PileType, fromIndex: Int, cardIndex: Int): List<Card>? {
        return when (from) {
            PileType.CASCADE -> {
                val list = cascades.getOrNull(fromIndex) ?: return null
                if (cardIndex < 0 || cardIndex >= list.size) return null
                val run = list.subList(cardIndex, list.size)
                for (i in 0 until run.size - 1) {
                    val above = run[i]
                    val below = run[i + 1]
                    if (above.rank != below.rank + 1 || above.suit.isRed == below.suit.isRed) {
                        return null
                    }
                }
                run.toList()
            }
            PileType.FREE_CELL -> {
                val card = freeCells.getOrNull(fromIndex) ?: return null
                if (cardIndex != 0) return null
                listOf(card)
            }
            PileType.FOUNDATION -> {
                val pile = foundations.getOrNull(fromIndex) ?: return null
                if (pile.isEmpty() || cardIndex != pile.size - 1) return null
                listOf(pile.last())
            }
        }
    }

    fun canMove(from: PileType, fromIndex: Int, cardIndex: Int, to: PileType, toIndex: Int): Boolean {
        if (from == to && fromIndex == toIndex) return false
        val run = movableRun(from, fromIndex, cardIndex) ?: return false
        return when (to) {
            PileType.FREE_CELL -> run.size == 1 && freeCells.getOrNull(toIndex) == null
            PileType.FOUNDATION -> run.size == 1 && canPlaceOnFoundation(run[0], toIndex)
            PileType.CASCADE -> run.size <= maxMovable(toIndex) && canPlaceOnCascade(run[0], cascades[toIndex])
        }
    }

    private fun canPlaceOnFoundation(card: Card, foundationIndex: Int): Boolean {
        if (card.suit.ordinal != foundationIndex) return false
        val pile = foundations[foundationIndex]
        return if (pile.isEmpty()) card.rank == 1 else pile.last().rank == card.rank - 1
    }

    private fun canPlaceOnCascade(card: Card, pile: List<Card>): Boolean {
        if (pile.isEmpty()) return true
        val top = pile.last()
        return top.rank == card.rank + 1 && top.suit.isRed != card.suit.isRed
    }

    fun maxMovable(destinationIndex: Int): Int {
        val freeCount = freeCells.count { it == null }
        val emptyCascades = cascades.count { it.isEmpty() }
            .let { if (cascades.getOrNull(destinationIndex)?.isEmpty() == true) it - 1 else it }
        return (freeCount + 1) * (1 shl emptyCascades)
    }

    fun doMove(from: PileType, fromIndex: Int, cardIndex: Int, to: PileType, toIndex: Int): Boolean {
        if (!canMove(from, fromIndex, cardIndex, to, toIndex)) return false
        val run = movableRun(from, fromIndex, cardIndex) ?: return false
        removeFrom(from, fromIndex, run.size)
        addTo(to, toIndex, run)
        history.add(Move(from, fromIndex, run.size, to, toIndex))
        return true
    }

    private fun removeFrom(from: PileType, fromIndex: Int, count: Int) {
        when (from) {
            PileType.CASCADE -> repeat(count) { cascades[fromIndex].removeAt(cascades[fromIndex].lastIndex) }
            PileType.FREE_CELL -> freeCells[fromIndex] = null
            PileType.FOUNDATION -> foundations[fromIndex].removeAt(foundations[fromIndex].lastIndex)
        }
    }

    private fun addTo(to: PileType, toIndex: Int, run: List<Card>) {
        when (to) {
            PileType.CASCADE -> cascades[toIndex].addAll(run)
            PileType.FREE_CELL -> freeCells[toIndex] = run[0]
            PileType.FOUNDATION -> foundations[toIndex].addAll(run)
        }
    }

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val move = history.removeAt(history.lastIndex)
        val run: List<Card> = when (move.to) {
            PileType.CASCADE -> {
                val pile = cascades[move.toIndex]
                val taken = pile.subList(pile.size - move.count, pile.size).toList()
                repeat(move.count) { pile.removeAt(pile.lastIndex) }
                taken
            }
            PileType.FREE_CELL -> {
                val card = freeCells[move.toIndex] ?: return false
                freeCells[move.toIndex] = null
                listOf(card)
            }
            PileType.FOUNDATION -> {
                val pile = foundations[move.toIndex]
                val card = pile.removeAt(pile.lastIndex)
                listOf(card)
            }
        }
        addTo(move.from, move.fromIndex, run)
        return true
    }

    fun autoMoveToFoundations(): Int {
        var moved = 0
        var progress = true
        while (progress) {
            progress = false
            for (i in 0 until 4) {
                val card = freeCells[i] ?: continue
                val f = card.suit.ordinal
                if (canPlaceOnFoundation(card, f)) {
                    freeCells[i] = null
                    foundations[f].add(card)
                    history.add(Move(PileType.FREE_CELL, i, 1, PileType.FOUNDATION, f))
                    moved++
                    progress = true
                }
            }
            for (col in 0 until 8) {
                val card = cascades[col].lastOrNull() ?: continue
                val f = card.suit.ordinal
                if (canPlaceOnFoundation(card, f)) {
                    cascades[col].removeAt(cascades[col].lastIndex)
                    foundations[f].add(card)
                    history.add(Move(PileType.CASCADE, col, 1, PileType.FOUNDATION, f))
                    moved++
                    progress = true
                }
            }
        }
        return moved
    }

    fun canUndo(): Boolean = history.isNotEmpty()
}
