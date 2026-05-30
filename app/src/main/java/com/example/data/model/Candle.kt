package com.example.data.model

data class Candle(
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val timestamp: Long,
    var patterns: List<String> = emptyList() // Custom pattern list (e.g., Hammer, Engulfing)
)
