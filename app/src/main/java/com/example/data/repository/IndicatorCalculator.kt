package com.example.data.repository

import com.example.data.model.Candle
import com.example.data.model.MarketIndex
import java.util.Locale

object IndicatorCalculator {

    fun detectPatternsForCandle(candle: Candle, previousCandles: List<Candle>) {
        val open = candle.open
        val close = candle.close
        val high = candle.high
        val low = candle.low
        val range = high - low
        if (range <= 0.0) return

        val body = Math.abs(close - open)
        val upperShadow = high - maxOf(open, close)
        val lowerShadow = minOf(open, close) - low

        val detected = mutableListOf<String>()

        // 1. Doji pattern detection
        if (body / range < 0.12) {
            detected.add("Doji Star")
        }

        // 2. Hammer / Hanging Man (lower shadow dominates)
        if (lowerShadow > body * 1.8 && upperShadow < range * 0.18 && body > 0.0) {
            detected.add("Hammer Reversal")
        }

        // 3. Shooting Star (upper shadow dominates)
        if (upperShadow > body * 1.8 && lowerShadow < range * 0.18 && body > 0.0) {
            detected.add("Shooting Star")
        }

        // 4. Engulfing Patterns
        if (previousCandles.isNotEmpty()) {
            val prev = previousCandles.last()
            val prevBody = Math.abs(prev.close - prev.open)
            
            // Bullish Engulfing
            if (prev.close < prev.open && close > open && open <= prev.close && close >= prev.open && body > prevBody) {
                detected.add("Engulfing Bull")
            }
            // Bearish Engulfing
            if (prev.close > prev.open && close < open && open >= prev.close && close <= prev.open && body > prevBody) {
                detected.add("Engulfing Bear")
            }
        }

        candle.patterns = detected
    }

    fun calculateRsi(prices: List<Double>, period: Int = 14): Double {
        if (prices.size <= period) return 50.0
        
        var gains = 0.0
        var losses = 0.0
        for (i in 1..period) {
            val diff = prices[prices.size - i] - prices[prices.size - i - 1]
            if (diff > 0) gains += diff else losses -= diff
        }
        
        var avgGain = gains / period
        var avgLoss = losses / period
        if (avgLoss == 0.0) return 100.0

        for (i in (period + 1)..minOf(prices.size - 1, period * 2)) {
            val diff = prices[prices.size - i] - prices[prices.size - i - 1]
            val gain = if (diff > 0) diff else 0.0
            val loss = if (diff < 0) -diff else 0.0
            avgGain = (avgGain * (period - 1) + gain) / period
            avgLoss = (avgLoss * (period - 1) + loss) / period
        }

        if (avgLoss == 0.0) return 100.0
        val rs = avgGain / avgLoss
        return 100.0 - (100.0 / (1.0 + rs))
    }

    fun calculateSma(prices: List<Double>, period: Int): Double? {
        if (prices.size < period) return null
        var sum = 0.0
        for (i in 0 until period) {
            sum += prices[prices.size - 1 - i]
        }
        return sum / period
    }

    fun analyze(index: MarketIndex) {
        val history = index.history
        if (history.size < 5) {
            index.rsi = 50.0
            index.indicatorTrend = "Accumulating Data"
            index.signal = "STANDBY"
            index.intelDescription = "Collecting ticks. Please wait a few seconds..."
            return
        }

        val currentPrice = index.quote
        val isCrashBoom = index.category.lowercase().contains("crash") || index.category.lowercase().contains("boom")

        if (isCrashBoom) {
            analyzeCrashBoom(index)
        } else {
            analyzeVolatility(index)
        }
    }

    private fun analyzeVolatility(index: MarketIndex) {
        val history = index.history
        val currentPrice = index.quote
        
        val rsiValue = calculateRsi(history, 14)
        index.rsi = rsiValue

        val smaShort = calculateSma(history, 5) ?: currentPrice
        val smaLong = calculateSma(history, 15) ?: currentPrice

        val trend = if (smaShort > smaLong) "Bullish" else "Bearish"
        index.indicatorTrend = trend

        when {
            rsiValue < 30 && trend == "Bullish" -> {
                index.signal = "STRONG BUY"
                index.intelDescription = "RSI is extremely oversold (${String.format(Locale.US, "%.1f", rsiValue)}) while short-term momentum crossed upwards. High-probability entry window."
            }
            rsiValue < 35 -> {
                index.signal = "BUY"
                index.intelDescription = "RSI is in oversold territory (${String.format(Locale.US, "%.1f", rsiValue)}). Upward correction expected."
            }
            rsiValue > 70 && trend == "Bearish" -> {
                index.signal = "STRONG SELL"
                index.intelDescription = "RSI is highly overbought (${String.format(Locale.US, "%.1f", rsiValue)}) with bearish SMA crosses. Ideal short alignment."
            }
            rsiValue > 65 -> {
                index.signal = "SELL"
                index.intelDescription = "RSI shows bullish fatigue (${String.format(Locale.US, "%.1f", rsiValue)}) near local resistance. Guard longs."
            }
            else -> {
                index.signal = "NEUTRAL"
                index.intelDescription = "Market is in range. RSI (${String.format(Locale.US, "%.1f", rsiValue)}) is stable. Prepare for breakout."
            }
        }
    }

    private fun analyzeCrashBoom(index: MarketIndex) {
        val history = index.history
        
        val lastPrice = history.last()
        val prevPrice = history[history.size - 2]
        val pctChange = (lastPrice - prevPrice) / prevPrice

        val isBoom = index.symbol.contains("BOOM")
        val isCrash = index.symbol.contains("CRASH")

        val spikeThreshold = 0.0003 
        
        var ticksSinceSpike = 0
        for (i in 1 until history.size) {
            val curr = history[history.size - i]
            val prev = history[history.size - i - 1]
            val diffRatio = (curr - prev) / prev
            
            val found = if (isBoom) diffRatio > spikeThreshold else diffRatio < -spikeThreshold
            if (found) {
                ticksSinceSpike = i
                break
            }
            if (i == history.size - 1) {
                ticksSinceSpike = history.size
            }
        }

        index.rsi = calculateRsi(history, 10)

        if (isBoom) {
            index.indicatorTrend = if (ticksSinceSpike < 5) "Post-Spike Volatile" else "Quiet Bearish Drift"
            
            when {
                ticksSinceSpike > 35 -> {
                    index.signal = "STRONG BUY"
                    index.intelDescription = "Boom Index has drifted quietly for $ticksSinceSpike ticks without a spike. Probability of an imminent upward spike is extremely high. Prepare Long entry."
                }
                ticksSinceSpike > 20 -> {
                    index.signal = "BUY"
                    index.intelDescription = "Accumulating downward drift ($ticksSinceSpike ticks). Spike build-up detected. Scalp positions look clean."
                }
                ticksSinceSpike <= 3 -> {
                    index.signal = "STANDBY"
                    index.intelDescription = "Spike recently occurred ($ticksSinceSpike ticks ago). Wait for the price to stabilize and resume its downward drift before re-entering."
                }
                else -> {
                    index.signal = "NEUTRAL"
                    index.intelDescription = "Standard bearish drift. No immediate spike build-up sign. Maintain watchlist entry."
                }
            }
        } else { 
            index.indicatorTrend = if (ticksSinceSpike < 5) "Post-Crash Volatile" else "Steady Bullish Drift"
            
            when {
                ticksSinceSpike > 35 -> {
                    index.signal = "STRONG SELL"
                    index.intelDescription = "Steady upward rally for $ticksSinceSpike ticks without interruption. Major crash warning is ACTIVE. Excellent shorting margin."
                }
                ticksSinceSpike > 20 -> {
                    index.signal = "SELL"
                    index.intelDescription = "Upward accumulation is stretching ($ticksSinceSpike ticks). Downward spike impending. Protect active longs."
                }
                ticksSinceSpike <= 3 -> {
                    index.signal = "STANDBY"
                    index.intelDescription = "Significant crash registered ($ticksSinceSpike ticks ago). Market searching for support block. Standby."
                }
                else -> {
                    index.signal = "NEUTRAL"
                    index.intelDescription = "Smooth upward drift holding nicely. Crash risk remains moderate."
                }
            }
        }
    }
}
