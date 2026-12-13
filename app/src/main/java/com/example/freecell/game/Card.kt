package com.example.freecell.game

enum class Suit(val symbol: String, val isRed: Boolean) {
    CLUBS("♣", false),
    DIAMONDS("♦", true),
    HEARTS("♥", true),
    SPADES("♠", false)
}

data class Card(val suit: Suit, val rank: Int) {
    val rankLabel: String
        get() = when (rank) {
            1 -> "A"
            11 -> "J"
            12 -> "Q"
            13 -> "K"
            else -> rank.toString()
        }
}

enum class PileType { CASCADE, FREE_CELL, FOUNDATION }

data class Move(
    val from: PileType,
    val fromIndex: Int,
    val count: Int,
    val to: PileType,
    val toIndex: Int
)
