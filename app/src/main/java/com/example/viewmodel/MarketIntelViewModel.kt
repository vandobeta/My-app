package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ChatMessageEntity
import com.example.data.local.AccountInfoEntity
import com.example.data.local.AutopilotConfigEntity
import com.example.data.local.TradePositionEntity
import com.example.data.local.TradeHistoryEntity
import com.example.data.model.MarketIndex
import com.example.data.repository.SynthetixRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MarketIntelViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SynthetixRepository(application.applicationContext)

    // Expose all live indices and calculations dynamically
    val liveIndices: StateFlow<List<MarketIndex>> = repository.liveIndices

    // Trading Account details, open positions, closed history, and autopilot state configurations
    val activePositions: StateFlow<List<TradePositionEntity>> = repository.activePositions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tradeHistory: StateFlow<List<TradeHistoryEntity>> = repository.tradeHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val accountInfo: StateFlow<AccountInfoEntity?> = repository.accountInfo
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val autopilotConfig: StateFlow<AutopilotConfigEntity?> = repository.autopilotConfig
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Selected index tracker
    private val _selectedIndexSymbol = MutableStateFlow("1HZ10V")
    val selectedIndexSymbol: StateFlow<String> = _selectedIndexSymbol.asStateFlow()

    val selectedIndex: StateFlow<MarketIndex?> = combine(liveIndices, _selectedIndexSymbol) { list, symbol ->
        list.find { it.symbol == symbol }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Observe conversation log for the active index
    val chatMessages: StateFlow<List<ChatMessageEntity>> = _selectedIndexSymbol.flatMapLatest { symbol ->
        repository.getChatMessagesForSymbol(symbol)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _isSendingMessage = MutableStateFlow(false)
    val isSendingMessage: StateFlow<Boolean> = _isSendingMessage.asStateFlow()

    fun selectIndex(symbol: String) {
        _selectedIndexSymbol.value = symbol
    }

    fun toggleFavorite(symbol: String) {
        viewModelScope.launch {
            repository.toggleFavorite(symbol)
        }
    }

    // --- Trading Control Actions ---
    fun openManualTrade(symbol: String, type: String, quantity: Double, slPoints: Double, tpPoints: Double) {
        val targetIdx = liveIndices.value.find { it.symbol == symbol } ?: return
        val entryPrice = targetIdx.quote
        if (entryPrice <= 0.0) return

        viewModelScope.launch {
            val slPrice = if (type == "BUY") entryPrice - slPoints else entryPrice + slPoints
            val tpPrice = if (type == "BUY") entryPrice + tpPoints else entryPrice - tpPoints
            repository.openPositionSync(
                symbol = symbol,
                type = type,
                quantity = quantity,
                entryPrice = entryPrice,
                sl = slPrice,
                tp = tpPrice,
                isAutoPilot = false,
                entryReason = "Manual Order"
            )
        }
    }

    fun closeActivePosition(position: TradePositionEntity) {
        val targetIdx = liveIndices.value.find { it.symbol == position.symbol } ?: return
        viewModelScope.launch {
            repository.closePositionSync(position, targetIdx.quote, "Manual Close")
        }
    }

    fun saveAutopilotConfig(config: AutopilotConfigEntity) {
        viewModelScope.launch {
            repository.saveAutopilotConfig(config)
        }
    }

    fun saveAccountInfo(info: AccountInfoEntity) {
        viewModelScope.launch {
            repository.saveAccountInfo(info)
        }
    }

    fun clearTradeHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // Multimodal chat support (accepts base64 chart bitmap)
    fun sendChatMessage(content: String, chartBase64: String? = null) {
        if (content.trim().isEmpty() && chartBase64.isNullOrEmpty()) return
        val currentSymbol = _selectedIndexSymbol.value

        viewModelScope.launch {
            _isSendingMessage.value = true
            
            // 1. Immediately post user's message to Database (reflects instantly in UI)
            val label = if (!chartBase64.isNullOrEmpty()) "$content [Sent Chart Snapshot]" else content
            val userMsg = ChatMessageEntity(symbol = currentSymbol, role = "user", content = label)
            repository.saveChatMessage(userMsg)

            // 2. Query Gemini with the aggregated symbol context + optional chart Base64 image
            val replyText = repository.askGemini(currentSymbol, content, chartBase64)

            // 3. Post reply to database
            val modelMsg = ChatMessageEntity(symbol = currentSymbol, role = "model", content = replyText)
            repository.saveChatMessage(modelMsg)

            _isSendingMessage.value = false
        }
    }

    fun clearChatHistory() {
        val currentSymbol = _selectedIndexSymbol.value
        viewModelScope.launch {
            repository.clearHistoryForSymbol(currentSymbol)
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.shutdown()
    }
}
