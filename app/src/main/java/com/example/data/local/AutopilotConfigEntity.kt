package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "autopilot_configs")
data class AutopilotConfigEntity(
    @PrimaryKey val id: Int = 1, // Single-row config table
    val isAutoPilotEnabled: Boolean = false,
    val scalpingFrequencySeconds: Int = 10, // Frequency of checking/trading (e.g., 5s, 10s, 30s)
    val riskPercentagePerTrade: Double = 1.0, // Risk 1% of account balance
    val defaultStopLossPoints: Double = 50.0, // Default SL in price steps
    val defaultTakeProfitPoints: Double = 100.0, // Default TP in price steps
    val defaultLeverage: Double = 100.0, // Leverage
    val defaultLotSize: Double = 0.5, // Lot size override if risk calculation is disabled
    val customSystemPrompt: String = """
        You are the ultimate Risk Management Expert and Quantitative Trading Brain.
        Your primary priority is to protect capital. Observe these constraints:
        1. Never tolerate a loss exceeding 1% of account equity.
        2. Set dynamic but strict stop loss levels slightly below support (for longs) or above resistance (for shorts).
        3. Prioritize rapid scalping trades, taking profits at logical liquidities or 3:1 reward-to-risk thresholds.
        4. When a market is highly volatile post-spike, do not enter trades immediately. Standby and wait for trend alignment.
    """.trimIndent()
)
