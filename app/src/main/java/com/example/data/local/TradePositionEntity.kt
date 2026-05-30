package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trade_positions")
data class TradePositionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val type: String, // "BUY" or "SELL"
    val entryPrice: Double,
    val quantity: Double, // Lot size e.g. 0.01 to 1.00
    val stopLoss: Double,
    val takeProfit: Double,
    val currentPrice: Double,
    val profit: Double, // Floating profit/loss
    val timestamp: Long = System.currentTimeMillis(),
    val isAutoPilot: Boolean = false,
    val entryReason: String = "Technical crossover"
)
