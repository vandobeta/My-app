package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.WatchlistEntity
import com.example.data.local.AccountInfoEntity
import com.example.data.local.AutopilotConfigEntity
import com.example.data.local.TradePositionEntity
import com.example.data.local.TradeHistoryEntity
import com.example.data.local.TradingDao
import com.example.data.model.MarketIndex
import com.example.data.remote.DerivTickResponse
import com.example.data.remote.DerivWebSocketClient
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiContent
import com.example.data.remote.GeminiPart
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SynthetixRepository(context: Context) {

    private val db = AppDatabase.getDatabase(context)
    private val chatDao = db.chatDao()
    private val watchlistDao = db.watchlistDao()
    private val tradingDao = db.tradingDao()

    private val wsClient = DerivWebSocketClient()
    private val geminiClient = GeminiApiClient()

    private val coroutineScope = CoroutineScope(Dispatchers.IO)

    // Live Flow endpoints for Trade Accounts, Positions, Logs & Parameters
    val activePositions: Flow<List<TradePositionEntity>> = tradingDao.getActivePositions()
    val tradeHistory: Flow<List<TradeHistoryEntity>> = tradingDao.getTradeHistory()
    val accountInfo: Flow<AccountInfoEntity?> = tradingDao.getAccountInfo()
    val autopilotConfig: Flow<AutopilotConfigEntity?> = tradingDao.getAutopilotConfig()

    // Live in-memory synthetic indices list
    private val _liveIndices = MutableStateFlow<List<MarketIndex>>(MarketIndex.getPredefinedIndices())
    val liveIndices: StateFlow<List<MarketIndex>> = _liveIndices.asStateFlow()

    init {
        // Sync favorite flags and initialize config tables on startup
        coroutineScope.launch {
            try {
                if (tradingDao.getAccountInfoSync() == null) {
                    tradingDao.saveAccountInfo(AccountInfoEntity())
                }
                if (tradingDao.getAutopilotConfigSync() == null) {
                    tradingDao.saveAutopilotConfig(AutopilotConfigEntity())
                }
            } catch (e: Exception) {
                Log.e("Repository", "Failed initializing trading DB defaults", e)
            }

            try {
                val currentWatchlist = watchlistDao.getWatchlist().first()
                val favoritesSet = currentWatchlist.map { it.symbol }.toSet()
                _liveIndices.value = _liveIndices.value.map { index ->
                    index.copy(isFavorited = favoritesSet.contains(index.symbol))
                }
            } catch (e: Exception) {
                Log.e("Repository", "Failed syncing favorites", e)
            }

            // Start OKHttp Web Socket connection
            wsClient.connect()

            // Subscribe to all predefined indices ticks simultaneously
            _liveIndices.value.forEach { index ->
                wsClient.subscribe(index.symbol)
            }

            // Collect real-time streaming ticks
            launch {
                wsClient.tickFlow.collect { rawTick ->
                    updateTick(rawTick)
                }
            }
        }
    }

    private fun updateTick(rawTick: DerivTickResponse) {
        val symbol = rawTick.symbol ?: return
        val currentList = _liveIndices.value
        val targetIndex = currentList.find { it.symbol == symbol } ?: return

        // Update the item in place
        synchronized(targetIndex) {
            targetIndex.prevQuote = if (targetIndex.quote > 0.0) targetIndex.quote else rawTick.quote ?: 0.0
            targetIndex.quote = rawTick.quote ?: 0.0
            targetIndex.bid = rawTick.bid ?: 0.0
            targetIndex.ask = rawTick.ask ?: 0.0
            targetIndex.subscriptionId = rawTick.id

            // Maintain history limit of 100 ticks to preserve memory
            targetIndex.history.add(targetIndex.quote)
            if (targetIndex.history.size > 100) {
                targetIndex.history.removeAt(0)
            }

            // Real-time Candlestick aggregation (5 second timeframe)
            val nowTime = System.currentTimeMillis()
            if (targetIndex.candles.isEmpty()) {
                targetIndex.candles.add(
                    com.example.data.model.Candle(
                        open = targetIndex.quote,
                        high = targetIndex.quote,
                        low = targetIndex.quote,
                        close = targetIndex.quote,
                        timestamp = nowTime
                    )
                )
            } else {
                val lastCandle = targetIndex.candles.last()
                if (nowTime - lastCandle.timestamp >= 5000) {
                    // Detect patterns on the last completed candle
                    IndicatorCalculator.detectPatternsForCandle(lastCandle, targetIndex.candles.takeLast(3))
                    
                    val newCandle = com.example.data.model.Candle(
                        open = lastCandle.close,
                        high = maxOf(lastCandle.close, targetIndex.quote),
                        low = minOf(lastCandle.close, targetIndex.quote),
                        close = targetIndex.quote,
                        timestamp = nowTime
                    )
                    targetIndex.candles.add(newCandle)
                    if (targetIndex.candles.size > 50) {
                        targetIndex.candles.removeAt(0)
                    }
                } else {
                    // Update active candle bounds in-place
                    val updatedCandle = lastCandle.copy(
                        high = maxOf(lastCandle.high, targetIndex.quote),
                        low = minOf(lastCandle.low, targetIndex.quote),
                        close = targetIndex.quote
                    )
                    targetIndex.candles[targetIndex.candles.size - 1] = updatedCandle
                }
            }

            // Recalculate indicators and signal recommendations
            IndicatorCalculator.analyze(targetIndex)

            // Evaluate positions and Autopilot triggers in background safely
            coroutineScope.launch {
                try {
                    val posList = tradingDao.getActivePositionsSync()
                    // Update PnL and monitor SL/TP thresholds for active positions
                    val symbolPositions = posList.filter { it.symbol == symbol }
                    for (pos in symbolPositions) {
                        val isBuy = pos.type == "BUY"
                        // Factor in small lot variations based on synthetic classes
                        val factor = if (symbol.contains("BOOM") || symbol.contains("CRASH")) 0.25 else 50.0
                        val floatingProfit = if (isBuy) {
                            (targetIndex.quote - pos.entryPrice) * pos.quantity * factor
                        } else {
                            (pos.entryPrice - targetIndex.quote) * pos.quantity * factor
                        }

                        var hasClosed = false
                        if (pos.stopLoss > 0.0 && ((isBuy && targetIndex.quote <= pos.stopLoss) || (!isBuy && targetIndex.quote >= pos.stopLoss))) {
                            closePositionSync(pos, targetIndex.quote, "Stop Loss Hit")
                            hasClosed = true
                        } else if (pos.takeProfit > 0.0 && ((isBuy && targetIndex.quote >= pos.takeProfit) || (!isBuy && targetIndex.quote <= pos.takeProfit))) {
                            closePositionSync(pos, targetIndex.quote, "Take Profit Hit")
                            hasClosed = true
                        }

                        if (!hasClosed) {
                            val updatedPosition = pos.copy(
                                currentPrice = targetIndex.quote,
                                profit = floatingProfit
                            )
                            tradingDao.updatePosition(updatedPosition)
                        }
                    }

                    // Autopilot algorithmic trigger checking
                    val autoConfig = tradingDao.getAutopilotConfigSync()
                    if (autoConfig != null && autoConfig.isAutoPilotEnabled) {
                        runAutopilotTradeEvaluator(targetIndex, autoConfig)
                    }
                } catch (e: Exception) {
                    Log.e("Repository", "Autopilot tracking cycle exception", e)
                }
            }
        }

        // Emit an updated list so the StateFlow updates Compose observers
        _liveIndices.value = currentList.toList()
    }

    // --- Watchlist DB Ops ---
    fun getWatchlist(): Flow<List<WatchlistEntity>> = watchlistDao.getWatchlist()

    suspend fun toggleFavorite(symbol: String) {
        val currentList = _liveIndices.value
        val index = currentList.find { it.symbol == symbol } ?: return
        val currentlyFav = index.isFavorited
        val targetFavState = !currentlyFav

        if (targetFavState) {
            watchlistDao.addToWatchlist(WatchlistEntity(symbol = symbol, isFavorited = true))
        } else {
            watchlistDao.removeFromWatchlist(symbol)
        }

        // Update in-memory
        index.isFavorited = targetFavState
        _liveIndices.value = currentList.toList()
    }

    // --- Chat DB Ops ---
    fun getChatMessages(): Flow<List<ChatMessageEntity>> = chatDao.getAllMessages()

    fun getChatMessagesForSymbol(symbol: String): Flow<List<ChatMessageEntity>> =
        chatDao.getMessagesForSymbol(symbol)

    suspend fun saveChatMessage(message: ChatMessageEntity) {
        chatDao.insertMessage(message)
    }

    suspend fun clearHistoryForSymbol(symbol: String) {
        chatDao.clearMessagesForSymbol(symbol)
    }

    // --- Gemini Chat Actions ---
    suspend fun askGemini(symbol: String, userMessage: String, chartBase64: String? = null): String {
        // Collect existing history for this symbol (max 10 turns back to fit context limits)
        val messages = chatDao.getMessagesForSymbol(symbol).first()
        val historyParts = messages.takeLast(14).map { msg ->
            GeminiContent(parts = listOf(GeminiPart(text = msg.content)), role = msg.role)
        }

        // Retrieve current index statistics for rich custom-context blending
        val targetIndex = _liveIndices.value.find { it.symbol == symbol }
        val systemPrompt = if (targetIndex != null) {
            """
            You are the Synthetix Intel AI Assistant, an expert technical quant specializing in synthetic asset derivatives (specifically Deriv Synthetic Indices).
            
            The user is currently analyzing: ${targetIndex.name} (${targetIndex.symbol}).
            Here is the live real-time market data feed from our Deriv WebSocket connection:
            - Current Quote: $${targetIndex.quote}
            - Latest Bid: $${targetIndex.bid} | Ask: $${targetIndex.ask}
            - Short-run 10-tick RSI: ${String.format("%.2f", targetIndex.rsi)}
            - Moving Average Tech Trend: ${targetIndex.indicatorTrend}
            - Recommendation Signal: ${targetIndex.signal}
            - Real-time Technical Intel: ${targetIndex.intelDescription}
            
            Synthetics represent simulated series with constant volatilities, steps, or discrete spikes:
            - Volatility Indices (e.g. Volatility 10, 50, 100) maintain fixed constant variance regardless of news.
            - Crash/Boom Indices are programmed to drift in one direction and spike in the opposite direction on average once every X ticks (e.g. Crash 500 drops every 500 ticks; Boom 500 skyrockets every 500 ticks). Steady upward trend in Crash implies high sudden crash probability. Steady downward drift in Boom implies high sudden spike probability.
            
            Analyze the market mathematically. Provide high-quality risk advice, technical entries (e.g. RSI reversals, EMA crossovers, spike accumulation zones), and trade planning. 
            NEVER claim that you are placing or executing trades. You are an analysis advisor, and trading derivatives involves high risk. Encourage risk management. Keep responses visually dense, clean, and styled beautifully using markdown list points for direct reading on mobile screens.
            """.trimIndent()
        } else {
            """
            You are the Synthetix Intel Assistant, an expert quantitative analyst. Answer general questions about Deriv Synthetic Indices, technical trading strategies, pricing, and risk parameters.
            Offer suggestions using markdown. Mention that you do not place trades.
            """.trimIndent()
        }

        // Call Gemini client
        val reply = geminiClient.generateContent(
            systemInstruction = systemPrompt,
            history = historyParts,
            prompt = userMessage,
            chartBase64 = chartBase64
        )

        return reply
    }

    // --- Algorithmic & Autopilot Trading Actions ---
    suspend fun openPositionSync(
        symbol: String,
        type: String,
        quantity: Double,
        entryPrice: Double,
        sl: Double,
        tp: Double,
        isAutoPilot: Boolean = false,
        entryReason: String = "Technical breakout"
    ) {
        val newPos = TradePositionEntity(
            symbol = symbol,
            type = type,
            entryPrice = entryPrice,
            quantity = quantity,
            stopLoss = sl,
            takeProfit = tp,
            currentPrice = entryPrice,
            profit = 0.0,
            isAutoPilot = isAutoPilot,
            entryReason = entryReason
        )
        tradingDao.insertPosition(newPos)
        Log.d("Trading", "Opened position for $symbol")
    }

    suspend fun closePositionSync(
        position: TradePositionEntity,
        exitPrice: Double,
        exitReason: String = "Manual Close"
    ) {
        val isBuy = position.type == "BUY"
        val scaleFactor = 50.0
        val profit = if (isBuy) {
            (exitPrice - position.entryPrice) * position.quantity * scaleFactor
        } else {
            (position.entryPrice - exitPrice) * position.quantity * scaleFactor
        }

        val historyEntry = TradeHistoryEntity(
            symbol = position.symbol,
            type = position.type,
            entryPrice = position.entryPrice,
            exitPrice = exitPrice,
            quantity = position.quantity,
            profit = profit,
            entryTime = position.timestamp,
            exitTime = System.currentTimeMillis(),
            exitReason = exitReason,
            isAutoPilot = position.isAutoPilot
        )
        tradingDao.insertHistory(historyEntry)
        tradingDao.deletePosition(position)

        val account = tradingDao.getAccountInfoSync() ?: AccountInfoEntity()
        val nextBalance = account.balance + profit
        val nextEquity = account.equity + profit
        tradingDao.saveAccountInfo(account.copy(balance = nextBalance, equity = nextEquity))
        Log.d("Trading", "Closed position for ${position.symbol} with profit ${String.format("%.2f", profit)}")
    }

    private suspend fun runAutopilotTradeEvaluator(index: MarketIndex, config: AutopilotConfigEntity) {
        val currentPositions = tradingDao.getActivePositionsSync()
        if (currentPositions.any { it.symbol == index.symbol }) return

        val isBuy = index.signal == "STRONG BUY"
        val isSell = index.signal == "STRONG SELL"
        if (!isBuy && !isSell) return

        val direction = if (isBuy) "BUY" else "SELL"
        val account = tradingDao.getAccountInfoSync() ?: AccountInfoEntity()

        val riskCash = account.balance * (config.riskPercentagePerTrade / 100.0)
        val lotSize = riskCash / (config.defaultStopLossPoints * 10.0)
        val finalLotSize = if (lotSize > 0.0) Math.max(0.01, Math.min(5.0, lotSize)) else config.defaultLotSize

        val slDistance = config.defaultStopLossPoints
        val tpDistance = config.defaultTakeProfitPoints

        val entryPrice = index.quote
        if (entryPrice <= 0.0) return // Avoid trading if quote is invalid
        val slPrice = if (isBuy) entryPrice - slDistance else entryPrice + slDistance
        val tpPrice = if (isBuy) entryPrice + tpDistance else entryPrice - tpDistance

        openPositionSync(
            symbol = index.symbol,
            type = direction,
            quantity = finalLotSize,
            entryPrice = entryPrice,
            sl = slPrice,
            tp = tpPrice,
            isAutoPilot = true,
            entryReason = "Autopilot Entry [RSI: ${String.format("%.1f", index.rsi)}]"
        )
    }

    suspend fun saveAutopilotConfig(config: AutopilotConfigEntity) {
        tradingDao.saveAutopilotConfig(config)
    }

    suspend fun saveAccountInfo(info: AccountInfoEntity) {
        tradingDao.saveAccountInfo(info)
    }

    suspend fun clearHistory() {
        tradingDao.clearHistory()
    }

    fun shutdown() {
        wsClient.disconnect()
    }
}
