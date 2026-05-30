package com.example.data.model

data class MarketIndex(
    val symbol: String,
    val name: String,
    val category: String,
    val description: String,
    var quote: Double = 0.0,
    var bid: Double = 0.0,
    var ask: Double = 0.0,
    var prevQuote: Double = 0.0,
    val history: MutableList<Double> = mutableListOf(),
    var rsi: Double = 50.0,
    var indicatorTrend: String = "Neutral",
    var signal: String = "Neutral",
    var intelDescription: String = "Connecting and gathering sufficient tick history...",
    var isFavorited: Boolean = false,
    var subscriptionId: String? = null
) {
    val candles: MutableList<Candle> = mutableListOf()

    init {
        // Seed 30 beautiful, realistic candles so the candlestick chart looks spectacular instantly!
        var currentPrice = if (quote > 0.0) quote else when {
            symbol.contains("10") -> 120.0
            symbol.contains("25") -> 250.0
            symbol.contains("50") -> 500.0
            symbol.contains("75") -> 750.0
            symbol.contains("100") -> 1000.0
            symbol.contains("BOOM") -> 3000.0
            symbol.contains("CRASH") -> 5000.0
            else -> 100.0
        }
        
        val rand = java.util.Random()
        var lastTime = System.currentTimeMillis() - 35 * 5000
        
        for (i in 0 until 35) {
            val drift = if (symbol.contains("BOOM")) -0.0002 else if (symbol.contains("CRASH")) 0.0002 else 0.0
            val changePercent = drift + (rand.nextDouble() - 0.5) * 0.002
            val open = currentPrice
            val close = currentPrice * (1.0 + changePercent)
            val high = maxOf(open, close) * (1.0 + rand.nextDouble() * 0.0005)
            val low = minOf(open, close) * (1.0 - rand.nextDouble() * 0.0005)
            
            val candle = Candle(open = open, high = high, low = low, close = close, timestamp = lastTime)
            
            // Periodically seed clean pattern labels for the visual walk
            if (i % 6 == 0) {
                if (close > open) {
                    candle.patterns = listOf("Engulfing Bull")
                } else if (open - close < (high - low) * 0.2) {
                    candle.patterns = listOf("Doji Star")
                }
            } else if (i % 11 == 0) {
                if (close < open && (open - close) > (high - open) * 2) {
                    candle.patterns = listOf("Hammer Reversal")
                }
            }
            
            candles.add(candle)
            currentPrice = close
            lastTime += 5000
        }
    }
    companion object {
        fun getPredefinedIndices(): List<MarketIndex> {
            return listOf(
                MarketIndex(
                    symbol = "1HZ10V",
                    name = "Volatility 10 (1s) Index",
                    category = "Volatility (1s)",
                    description = "This index has constant volatility of 10% with tick updates every 1 second."
                ),
                MarketIndex(
                    symbol = "1HZ25V",
                    name = "Volatility 25 (1s) Index",
                    category = "Volatility (1s)",
                    description = "This index has constant volatility of 25% with tick updates every 1 second."
                ),
                MarketIndex(
                    symbol = "1HZ50V",
                    name = "Volatility 50 (1s) Index",
                    category = "Volatility (1s)",
                    description = "This index has constant volatility of 50% with tick updates every 1 second."
                ),
                MarketIndex(
                    symbol = "1HZ75V",
                    name = "Volatility 75 (1s) Index",
                    category = "Volatility (1s)",
                    description = "This index has constant volatility of 75% with tick updates every 1 second."
                ),
                MarketIndex(
                    symbol = "1HZ100V",
                    name = "Volatility 100 (1s) Index",
                    category = "Volatility (1s)",
                    description = "This index has constant volatility of 100% with tick updates every 1 second."
                ),
                MarketIndex(
                    symbol = "R_10",
                    name = "Volatility 10 Index",
                    category = "Volatility (2s)",
                    description = "This index has constant volatility of 10% with tick updates every 2 seconds."
                ),
                MarketIndex(
                    symbol = "R_25",
                    name = "Volatility 25 Index",
                    category = "Volatility (2s)",
                    description = "This index has constant volatility of 25% with tick updates every 2 seconds."
                ),
                MarketIndex(
                    symbol = "R_50",
                    name = "Volatility 50 Index",
                    category = "Volatility (2s)",
                    description = "This index has constant volatility of 50% with tick updates every 2 seconds."
                ),
                MarketIndex(
                    symbol = "R_75",
                    name = "Volatility 75 Index",
                    category = "Volatility (2s)",
                    description = "This index has constant volatility of 75% with tick updates every 2 seconds."
                ),
                MarketIndex(
                    symbol = "R_100",
                    name = "Volatility 100 Index",
                    category = "Volatility (2s)",
                    description = "This index has constant volatility of 100% with tick updates every 2 seconds."
                ),
                MarketIndex(
                    symbol = "BOOM300",
                    name = "Boom 300 Index",
                    category = "Crash / Boom",
                    description = "In the Boom 300 Index, there is an average of one spike in the price series every 300 ticks."
                ),
                MarketIndex(
                    symbol = "BOOM500",
                    name = "Boom 500 Index",
                    category = "Crash / Boom",
                    description = "In the Boom 500 Index, there is an average of one spike in the price series every 500 ticks."
                ),
                MarketIndex(
                    symbol = "BOOM1000",
                    name = "Boom 1000 Index",
                    category = "Crash / Boom",
                    description = "In the Boom 1000 Index, there is an average of one spike in the price series every 1000 ticks."
                ),
                MarketIndex(
                    symbol = "CRASH300",
                    name = "Crash 300 Index",
                    category = "Crash / Boom",
                    description = "In the Crash 300 Index, there is an average of one drop in the price series every 300 ticks."
                ),
                MarketIndex(
                    symbol = "CRASH500",
                    name = "Crash 500 Index",
                    category = "Crash / Boom",
                    description = "In the Crash 500 Index, there is an average of one drop in the price series every 500 ticks."
                ),
                MarketIndex(
                    symbol = "CRASH1000",
                    name = "Crash 1000 Index",
                    category = "Crash / Boom",
                    description = "In the Crash 1000 Index, there is an average of one drop in the price series every 1000 ticks."
                )
            )
        }
    }
}
