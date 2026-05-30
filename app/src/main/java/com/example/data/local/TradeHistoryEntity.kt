package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trade_history")
data class TradeHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val symbol: String,
    val type: String, // "BUY" or "SELL"
    val entryPrice: Double,
    val exitPrice: Double,
    val quantity: Double,
    val profit: Double, // Closed profit/loss
    val entryTime: Long,
    val exitTime: Long = System.currentTimeMillis(),
    val exitReason: String = "Take Profit Hit", // "Stop Loss Hit", "Manual Close", etc.
    val isAutoPilot: Boolean = false
)
