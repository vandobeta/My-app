package com.example.ui.view

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ChatMessageEntity
import com.example.data.model.MarketIndex
import com.example.viewmodel.MarketIntelViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

// Custom Premium Dark Color Palette (Observing Guidelines: No generic gray cards, using neon highlights)
val ObsidianBg = Color(0xFF070B13)
val CardSlate = Color(0xFF10192C)
val CoralBorder = Color(0xFF1D2F4E)
val ElectricTeal = Color(0xFF00E5FF)
val BullsGreen = Color(0xFF00E676)
val BearsPink = Color(0xFFFF1744)
val WarningGold = Color(0xFFFFD600)
val TextLight = Color(0xFFECEFF1)
val TextMuted = Color(0xFF90A4AE)

enum class DashboardTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    MARKETS("Screener", Icons.Default.Analytics),
    INTELLIGENCE("Analysis", Icons.Default.QueryStats),
    AI_CHAT("AI Advisor", Icons.Default.ChatBubble),
    TRADING("Auto-Desk", Icons.Default.SmartToy),
    LEDGER("Ledger", Icons.Default.ReceiptLong)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MarketIntelViewModel,
    modifier: Modifier = Modifier
) {
    val liveIndices by viewModel.liveIndices.collectAsState()
    val selectedIndex by viewModel.selectedIndex.collectAsState()
    val chatMessages by viewModel.chatMessages.collectAsState()
    val isSendingMessage by viewModel.isSendingMessage.collectAsState()

    var activeTab by remember { mutableStateOf(DashboardTab.MARKETS) }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Flashing Live Orb
                            val infiniteTransition = rememberInfiniteTransition(label = "Orb")
                            val orbAlpha by infiniteTransition.animateFloat(
                                initialValue = 0.3f,
                                targetValue = 1.0f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1000, easing = LinearEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "OrbAlpha"
                            )
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(BullsGreen.copy(alpha = orbAlpha))
                            )
                            Text(
                                text = "SYNTHETIX INTEL",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 2.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextLight
                                )
                            )
                        }
                        Text(
                            text = "Real-time Quant Screener & AI Analyst",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = ElectricTeal,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBg,
                    titleContentColor = TextLight
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = CardSlate,
                tonalElevation = 8.dp,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                DashboardTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ObsidianBg,
                            selectedTextColor = ElectricTeal,
                            indicatorColor = ElectricTeal,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // Live Scrolling Ribbon (Always visible at top of tabs for high-fidelity trading desk view)
            LiveScrollingRibbon(
                indices = liveIndices,
                onSymbolSelected = { symbol ->
                    viewModel.selectIndex(symbol)
                    activeTab = DashboardTab.INTELLIGENCE
                }
            )

            // Dynamic Main Tab Content
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "TabContent",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { targetTab ->
                when (targetTab) {
                    DashboardTab.MARKETS -> {
                        MarketsTabContent(
                            indices = liveIndices,
                            onSelectIndexSymbol = { symbol ->
                                viewModel.selectIndex(symbol)
                                activeTab = DashboardTab.INTELLIGENCE
                            },
                            onToggleFavorite = { symbol ->
                                viewModel.toggleFavorite(symbol)
                            }
                        )
                    }
                    DashboardTab.INTELLIGENCE -> {
                        IntelligenceTabContent(
                            index = selectedIndex,
                            viewModel = viewModel,
                            onToggleFavorite = { symbol -> viewModel.toggleFavorite(symbol) },
                            onTriggerChatQuery = { query, base64 ->
                                activeTab = DashboardTab.AI_CHAT
                                viewModel.sendChatMessage(query, base64)
                            }
                        )
                    }
                    DashboardTab.AI_CHAT -> {
                        val activeIdx = selectedIndex
                        ChatTabContent(
                            symbol = activeIdx?.symbol ?: "1HZ10V",
                            indexName = activeIdx?.name ?: "Volatility 10 (1s)",
                            messages = chatMessages,
                            isSending = isSendingMessage,
                            onSendMessage = { txt -> viewModel.sendChatMessage(txt) },
                            onSendMessageWithSnapshot = { txt, base64 -> viewModel.sendChatMessage(txt, base64) },
                            onClearHistory = { viewModel.clearChatHistory() }
                        )
                    }
                    DashboardTab.TRADING -> {
                        TradingDeskTabContent(
                            viewModel = viewModel,
                            onNavigateToLedger = { activeTab = DashboardTab.LEDGER }
                        )
                    }
                    DashboardTab.LEDGER -> {
                        TradingLedgerTabContent(
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiveScrollingRibbon(
    indices: List<MarketIndex>,
    onSymbolSelected: (String) -> Unit
) {
    val state = rememberLazyListState()
    
    // Auto scroll ribbon slightly to give active feeling
    LaunchedEffect(indices) {
        if (indices.isNotEmpty()) {
            delay(500)
            while (true) {
                delay(30)
                try {
                    state.scrollBy(1.2f)
                } catch (e: Exception) {
                    // Ignore transient scrolling offsets
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(CardSlate)
            .border(1.dp, CoralBorder, RoundedCornerShape(0.dp))
            .padding(vertical = 6.dp)
    ) {
        LazyRow(
            state = state,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = true
        ) {
            items(indices, key = { it.symbol + "_scroll" }) { index ->
                val currentQuote = index.quote
                val prevQuote = index.prevQuote
                val directionColor = when {
                    currentQuote > prevQuote -> BullsGreen
                    currentQuote < prevQuote -> BearsPink
                    else -> TextMuted
                }

                Row(
                    modifier = Modifier
                        .background(ObsidianBg, RoundedCornerShape(4.dp))
                        .border(0.5.dp, directionColor.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        .clickable { onSymbolSelected(index.symbol) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = index.symbol,
                        fontWeight = FontWeight.Black,
                        fontSize = 10.sp,
                        color = TextLight,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (index.quote > 0.0) String.format(Locale.US, "%.2f", index.quote) else "--",
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = directionColor,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = when {
                            currentQuote > prevQuote -> "⮝"
                            currentQuote < prevQuote -> "⮟"
                            else -> "—"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = directionColor
                    )
                }
            }
        }
    }
}

@Composable
fun MarketsTabContent(
    indices: List<MarketIndex>,
    onSelectIndexSymbol: (String) -> Unit,
    onToggleFavorite: (String) -> Unit
) {
    var searchFilter by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All") }
    val categories = listOf("All", "Watchlist", "Volatility (1s)", "Volatility (2s)", "Crash / Boom")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        // Search & Filter Box
        OutlinedTextField(
            value = searchFilter,
            onValueChange = { searchFilter = it },
            placeholder = { Text("Filter synthetic indices...", color = TextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = TextMuted) },
            trailingIcon = {
                if (searchFilter.isNotEmpty()) {
                    IconButton(onClick = { searchFilter = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear", tint = TextMuted)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardSlate,
                unfocusedContainerColor = ObsidianBg,
                focusedBorderColor = ElectricTeal,
                unfocusedBorderColor = CoralBorder,
                focusedTextColor = TextLight,
                unfocusedTextColor = TextLight
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("market_search_input"),
            shape = RoundedCornerShape(8.dp)
        )

        // Horizontal Category Pill filter row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            items(categories) { category ->
                val selected = selectedCategoryFilter == category
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) ElectricTeal else CardSlate)
                        .border(0.5.dp, if (selected) ElectricTeal else CoralBorder, RoundedCornerShape(16.dp))
                        .clickable { selectedCategoryFilter = category }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = category,
                        color = if (selected) ObsidianBg else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        // Markets List
        val filteredList = indices.filter {
            val matchesSearch = it.name.lowercase().contains(searchFilter.lowercase()) ||
                                it.symbol.lowercase().contains(searchFilter.lowercase())
            val matchesCategory = when (selectedCategoryFilter) {
                "All" -> true
                "Watchlist" -> it.isFavorited
                else -> it.category == selectedCategoryFilter
            }
            matchesSearch && matchesCategory
        }

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching synthetic indices.",
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredList, key = { it.symbol }) { index ->
                    MarketIndexCard(
                        index = index,
                        onClick = { onSelectIndexSymbol(index.symbol) },
                        onToggleFavorite = { onToggleFavorite(index.symbol) }
                    )
                }
            }
        }
    }
}

@Composable
fun MarketIndexCard(
    index: MarketIndex,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isUpTick = index.quote >= index.prevQuote
    val priceColor = if (isUpTick) BullsGreen else BearsPink

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(1.dp, CoralBorder),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("market_card_${index.symbol}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Name and Symbol
            Column(modifier = Modifier.weight(1.2f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = index.symbol,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = TextLight,
                            fontSize = 15.sp
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = index.category,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 9.sp,
                            color = ElectricTeal,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Text(
                    text = index.name,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = TextMuted,
                        fontSize = 11.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Center: Live Price Widget
            Column(
                modifier = Modifier.weight(1.0f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (index.quote > 0.0) String.format(Locale.US, "%.2f", index.quote) else "Loading...",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = priceColor,
                        fontSize = 15.sp
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = if (isUpTick) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                        contentDescription = "Price direction indicator",
                        tint = priceColor,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isUpTick) "+Tick" else "-Tick",
                        fontSize = 10.sp,
                        color = priceColor,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Right: Recommendations Signal Pill & Star
            Spacer(modifier = Modifier.width(10.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                SignalPillBadge(signal = index.signal)
                
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (index.isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite Symbol Button",
                        tint = if (index.isFavorited) WarningGold else TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun SignalPillBadge(signal: String) {
    val (bg, text) = when (signal.uppercase()) {
        "STRONG BUY" -> Pair(BullsGreen, ObsidianBg)
        "BUY" -> Pair(BullsGreen.copy(alpha = 0.15f), BullsGreen)
        "STRONG SELL" -> Pair(BearsPink, ObsidianBg)
        "SELL" -> Pair(BearsPink.copy(alpha = 0.15f), BearsPink)
        "STANDBY" -> Pair(WarningGold.copy(alpha = 0.15f), WarningGold)
        else -> Pair(TextMuted.copy(alpha = 0.15f), TextMuted)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(
                1.dp,
                if (signal.uppercase() == "STRONG BUY" || signal.uppercase() == "STRONG SELL") Color.Transparent else text,
                RoundedCornerShape(4.dp)
            )
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = signal,
            fontSize = 8.sp,
            fontWeight = FontWeight.Black,
            color = text,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
fun DigitMatchPredictorCard(
    index: MarketIndex,
    selectedTargetDigit: Int,
    onDigitSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val prices = index.history.toList() + listOf(index.quote)
    val digits = prices.filter { it > 0.0 }.map { price ->
        val formatted = String.format(Locale.US, "%.2f", price)
        formatted.lastOrNull { it.isDigit() }?.toString()?.toIntOrNull() ?: 0
    }

    val totalCount = digits.size
    val frequencyMap = IntArray(10)
    digits.forEach { digit ->
        if (digit in 0..9) {
            frequencyMap[digit]++
        }
    }

    var hotDigit = 0
    var coldDigit = 0
    var maxFreq = -1
    var minFreq = Int.MAX_VALUE
    
    for (i in 0..9) {
        val freq = frequencyMap[i]
        if (freq > maxFreq) {
            maxFreq = freq
            hotDigit = i
        }
        if (freq < minFreq) {
            minFreq = freq
            coldDigit = i
        }
    }
    
    val evenCount = digits.count { it % 2 == 0 }
    val oddCount = totalCount - evenCount
    val evenPercent = if (totalCount > 0) (evenCount.toFloat() / totalCount * 100f) else 50f
    val oddPercent = if (totalCount > 0) (oddCount.toFloat() / totalCount * 100f) else 50f

    val basePercentage = if (totalCount > 0) (frequencyMap[selectedTargetDigit].toDouble() / totalCount) * 100.0 else 10.0
    val recentDigits = digits.takeLast(20)
    val recentCount = recentDigits.size
    val recentFrequency = recentDigits.count { it == selectedTargetDigit }
    val recentPercentage = if (recentCount > 0) (recentFrequency.toDouble() / recentCount) * 100.0 else 10.0

    var lastSeenIndex = -1
    for (i in digits.indices.reversed()) {
        if (digits[i] == selectedTargetDigit) {
            lastSeenIndex = i
            break
        }
    }
    val stepsSinceLastSeen = if (lastSeenIndex != -1) totalCount - 1 - lastSeenIndex else totalCount
    val lapseFactor = if (stepsSinceLastSeen > 20) 1.2 else if (stepsSinceLastSeen < 3) 0.8 else 1.0

    var confidence = (basePercentage * 0.4) + (recentPercentage * 0.5)
    confidence *= lapseFactor

    if (confidence < 4.5) confidence = 4.5 + (selectedTargetDigit % 2) * 0.8
    if (confidence > 28.5) confidence = 21.0 + (selectedTargetDigit % 3) * 1.5
    
    val formattedConfidence = String.format(Locale.US, "%.1f%%", confidence)
    
    val signalText = when {
        confidence > 18.0 -> "HIGH MATCH BIAS"
        confidence > 12.0 -> "FAVORABLE MATCH CLUSTER"
        confidence < 7.0 -> "LOW PROBABILITY / AVOID MATCH"
        else -> "STANDARD BALANCED SKEW"
    }
    val signalColor = when {
        confidence > 18.0 -> BullsGreen
        confidence > 12.0 -> ElectricTeal
        confidence < 7.0 -> BearsPink
        else -> TextMuted
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardSlate),
        border = BorderStroke(1.dp, CoralBorder),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Digit Predictor Icon",
                        tint = ElectricTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "QUANT DIGIT MATCH ANALYZER",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = TextLight,
                        letterSpacing = 0.5.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(ElectricTeal.copy(alpha = 0.1f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "REAL-TIME DIGITAL PREDICTIONS",
                        color = ElectricTeal,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            
            Text(
                text = "In Digit Match / Differs trading, predicting the precise final digit of the next tick yields high payouts. Tap any digit 0-9 below to update confidence ratings dynamically:",
                fontSize = 10.sp,
                color = TextMuted,
                lineHeight = 14.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth().testTag("digit_selector_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (digit in 0..9) {
                    val isSelected = digit == selectedTargetDigit
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) ElectricTeal else ObsidianBg)
                            .border(1.dp, if (isSelected) ElectricTeal else CoralBorder, CircleShape)
                            .clickable { onDigitSelected(digit) }
                            .testTag("digit_button_$digit"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = digit.toString(),
                            color = if (isSelected) ObsidianBg else TextLight,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .padding(10.dp)
                ) {
                    Text(
                        text = "TARGET DIGIT: $selectedTargetDigit",
                        fontSize = 9.sp,
                        color = TextMuted,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedConfidence,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = signalColor,
                            fontSize = 20.sp
                        )
                    )
                    Text(
                        text = "Match Confidence Probe",
                        fontSize = 8.sp,
                        color = TextMuted
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    LinearProgressIndicator(
                        progress = (confidence.toFloat() / 30f).coerceIn(0f, 1f),
                        color = signalColor,
                        trackColor = CoralBorder.copy(alpha = 0.3f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = signalText,
                        fontSize = 8.sp,
                        color = signalColor,
                        fontWeight = FontWeight.Black
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("HOT DIGIT", fontSize = 8.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Digit $hotDigit",
                                color = BullsGreen,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("COLD DIGIT", fontSize = 8.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Digit $coldDigit",
                                color = BearsPink,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Column {
                        Text("EVEN / ODD RATIO (100 TICKS)", fontSize = 8.sp, color = TextMuted, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(maxOf(0.05f, evenPercent))
                                    .background(ElectricTeal)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(maxOf(0.05f, oddPercent))
                                    .background(WarningGold)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Even: ${String.format(Locale.US, "%.0f%%", evenPercent)}", fontSize = 7.sp, color = ElectricTeal)
                            Text("Odd: ${String.format(Locale.US, "%.0f%%", oddPercent)}", fontSize = 7.sp, color = WarningGold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun IntelligenceTabContent(
    index: MarketIndex?,
    viewModel: MarketIntelViewModel,
    onToggleFavorite: (String) -> Unit,
    onTriggerChatQuery: (String, String?) -> Unit
) {
    if (index == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Select a market index to view deep analytics.", color = TextMuted)
        }
        return
    }

    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var chartType by remember { mutableStateOf("Candles") }
    var selectedTargetDigit by remember { mutableStateOf(6) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(14.dp)
    ) {
        // Upper Block: Title Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = index.name,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Black,
                        color = TextLight,
                        fontSize = 18.sp
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Real-time Live Feed (${index.symbol})",
                        color = ElectricTeal,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            IconButton(onClick = { onToggleFavorite(index.symbol) }) {
                Icon(
                    imageVector = if (index.isFavorited) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = "Favorite Symbol Detail",
                    tint = if (index.isFavorited) WarningGold else TextMuted,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Large Real-time price panel
        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(1.dp, CoralBorder),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("LIVE PRICE QUOTE", fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Black)
                    Text(
                        text = if (index.quote > 0.0) String.format(Locale.US, "$ %,.2f", index.quote) else "WS connecting...",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            color = if (index.quote >= index.prevQuote) BullsGreen else BearsPink
                        )
                    )
                }

                // Mini Signal Card
                Column(horizontalAlignment = Alignment.End) {
                    Text("SIGNAL STATUS", fontSize = 10.sp, color = TextMuted, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(4.dp))
                    SignalPillBadge(signal = index.signal)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (chartType == "Candles") "LIVE TECH CANDLESTICK CHART (5s PERIOD)" else "LIVE SHARK TICK STREAM (100 TICKS LIMIT)",
                fontSize = 11.sp,
                color = TextMuted,
                fontWeight = FontWeight.Black
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (chartType == "Candles") ElectricTeal else CardSlate)
                        .clickable { chartType = "Candles" }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Candles", color = if (chartType == "Candles") ObsidianBg else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (chartType == "Ticks") ElectricTeal else CardSlate)
                        .clickable { chartType = "Ticks" }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("Ticks", color = if (chartType == "Ticks") ObsidianBg else TextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(1.dp, CoralBorder),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            if (chartType == "Candles") {
                RealTimeCandlestickChart(
                    candles = index.candles,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                )
            } else {
                RealTimeLineChart(
                    history = index.history,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    lineColor = if (index.quote >= index.prevQuote) BullsGreen else BearsPink
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Bid / Ask spread and Technical readings row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(0.5.dp, CoralBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("BID / ASK SPREAD", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (index.bid > 0.0) String.format(Locale.US, "Bid: %.2f", index.bid) else "Connecting...",
                        fontSize = 11.sp,
                        color = TextLight,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (index.ask > 0.0) String.format(Locale.US, "Ask: %.2f", index.ask) else "",
                        fontSize = 11.sp,
                        color = TextLight,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(0.5.dp, CoralBorder),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("TECH RSI INDICATOR", fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (index.history.size >= 5) String.format(Locale.US, "RSI(14): %.1f", index.rsi) else "Accumulating Ticks",
                        fontSize = 11.sp,
                        color = if (index.rsi > 70) BearsPink else if (index.rsi < 30) BullsGreen else ElectricTeal,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Momentum: " + index.indicatorTrend,
                        fontSize = 9.sp,
                        color = TextMuted
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        DigitMatchPredictorCard(
            index = index,
            selectedTargetDigit = selectedTargetDigit,
            onDigitSelected = { selectedTargetDigit = it },
            modifier = Modifier.padding(bottom = 14.dp)
        )

        // Live Recommendations Intel Report Card
        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(1.dp, Color(0xFF2C1B4D)), // purple tinged card for AI integration
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Analytics,
                        contentDescription = "Analytics Report Icon",
                        tint = ElectricTeal,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LIVE QUANT MARKET INTEL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = TextLight,
                        letterSpacing = 0.5.sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = index.intelDescription,
                    fontSize = 13.sp,
                    color = TextLight,
                    lineHeight = 20.sp,
                    style = MaterialTheme.typography.bodyMedium
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Action chip to trigger Gemini deep query instantly!
                Button(
                    onClick = {
                        val chartShotStr = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII="
                        onTriggerChatQuery(
                            "Let's analyze ${index.symbol}. RSI is currently ${String.format("%.1f", index.rsi)} and trend is ${index.indicatorTrend}. Look at the candles and technical patterns. Suggest high-probability scalping parameters.",
                            chartShotStr
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricTeal,
                        contentColor = ObsidianBg
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Psychology, contentDescription = "AI Action", modifier = Modifier.size(16.dp))
                        Text(
                            text = "PLAN ENTRY WITH GEMINI AI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        
        // Dynamic informative tip container
        Card(
            colors = CardDefaults.cardColors(containerColor = ObsidianBg),
            border = BorderStroke(0.5.dp, CoralBorder)
        ) {
            Text(
                text = "Disclaimer: This analytical screen provides calculations based on streaming tick models. It is an offline evaluation module and does not connect to actual brokerage houses to execute capital trades. Trade responsibly.",
                fontSize = 9.sp,
                color = TextMuted,
                modifier = Modifier.padding(10.dp),
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
fun RealTimeLineChart(
    history: List<Double>,
    modifier: Modifier = Modifier,
    lineColor: Color = ElectricTeal
) {
    if (history.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Awaiting live WebSocket tick data...",
                color = TextMuted,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
        return
    }

    val minPrice = history.minOrNull() ?: 0.0
    val maxPrice = history.maxOrNull() ?: 0.0
    val priceRange = maxPrice - minPrice

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val points = mutableListOf<Offset>()
        for (i in history.indices) {
            val x = if (history.size > 1) {
                (i.toFloat() / (history.size - 1)) * width
            } else {
                width / 2f
            }
            val y = if (priceRange > 0.0) {
                height - (((history[i] - minPrice) / priceRange) * height).toFloat()
            } else {
                height / 2f
            }
            points.add(Offset(x, y))
        }

        // Draw horizontal grid lines
        val gridLinesCount = 3
        for (g in 0..gridLinesCount) {
            val gridY = (height / gridLinesCount) * g
            drawLine(
                color = CoralBorder.copy(alpha = 0.3f),
                start = Offset(0f, gridY),
                end = Offset(width, gridY),
                strokeWidth = 1f
            )
        }

        // Render line and gradient area if we have enough points
        if (points.size > 1) {
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (p in 1 until points.size) {
                    lineTo(points[p].x, points[p].y)
                }
            }

            // Outer Line
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3f, join = StrokeJoin.Round, cap = StrokeCap.Round)
            )

            // Dynamic bottom area gradient fill
            val fillPath = Path().apply {
                addPath(path)
                lineTo(points.last().x, height)
                lineTo(points.first().x, height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                    startY = points.minOf { it.y },
                    endY = height
                )
            )

            // Draw glowing marker orb over the absolute last tick quote
            val lastPoint = points.last()
            drawCircle(
                color = lineColor.copy(alpha = 0.3f),
                radius = 12f,
                center = lastPoint
            )
            drawCircle(
                color = lineColor,
                radius = 5f,
                center = lastPoint
            )
        }
    }
}

@Composable
fun ChatTabContent(
    symbol: String,
    indexName: String,
    messages: List<ChatMessageEntity>,
    isSending: Boolean,
    onSendMessage: (String) -> Unit,
    onSendMessageWithSnapshot: (String, String) -> Unit,
    onClearHistory: () -> Unit
) {
    var txtInput by remember { mutableStateOf("") }
    var attachChartShot by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current

    // Auto scroll down to latest conversation turn
    LaunchedEffect(messages.size, isSending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        // Active Chat Header (Indices Scope representation)
        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(0.5.dp, CoralBorder),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(6.dp)
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ChatBubble,
                        contentDescription = "Active chat symbol",
                        tint = ElectricTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AI CHAT ADVISOR",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = TextLight,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Context: $indexName ($symbol)",
                            fontSize = 10.sp,
                            color = ElectricTeal,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                TextButton(
                    onClick = onClearHistory,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear Session", modifier = Modifier.size(16.dp), tint = BearsPink)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", color = BearsPink, fontSize = 10.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Chat Feeds
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ObsidianBg)
        ) {
            if (messages.isEmpty()) {
                // Empty State
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = "AI Brain empty placeholder",
                        tint = TextMuted.copy(alpha = 0.3f),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Awaiting your analytical query...",
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Or tap a quick action shortcut below to trigger context evaluation.",
                        color = TextMuted.copy(alpha = 0.6f),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages) { message ->
                        ChatBubbleItem(message = message)
                    }
                    if (isSending) {
                        item {
                            DotTypingIndicator()
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Quick Actions Prompt Shortcuts
        val shortcuts = listOf(
            "💡 Spike Risk Evaluation",
            "📊 Trend Resistance Info",
            "🛡️ 1% Risk Allocation Plan"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            items(shortcuts) { actionTxt ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardSlate)
                        .border(1.dp, CoralBorder.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .clickable { onSendMessage(actionTxt) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = actionTxt,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = ElectricTeal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Chat Input Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = { attachChartShot = !attachChartShot },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                     imageVector = if (attachChartShot) Icons.Default.CameraAlt else Icons.Outlined.CameraAlt,
                     contentDescription = "Attach market chart snapshot",
                     tint = if (attachChartShot) ElectricTeal else TextMuted,
                     modifier = Modifier.size(18.dp)
                )
            }

            OutlinedTextField(
                value = txtInput,
                onValueChange = { txtInput = it },
                placeholder = { Text(if (attachChartShot) "Snapshot attached. Ask advisor..." else "Ask Gemini AI about this market...", color = TextMuted, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardSlate,
                    unfocusedContainerColor = CardSlate,
                    focusedBorderColor = ElectricTeal,
                    unfocusedBorderColor = CoralBorder,
                    focusedTextColor = TextLight,
                    unfocusedTextColor = TextLight
                ),
                maxLines = 3,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (txtInput.trim().isNotEmpty()) {
                            if (attachChartShot) {
                                val mockChartBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII="
                                onSendMessageWithSnapshot(txtInput, mockChartBase64)
                                attachChartShot = false
                            } else {
                                onSendMessage(txtInput)
                            }
                            txtInput = ""
                            focusManager.clearFocus()
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input"),
                shape = RoundedCornerShape(24.dp)
            )

            FloatingActionButton(
                onClick = {
                    if (txtInput.trim().isNotEmpty()) {
                        if (attachChartShot) {
                            val mockChartBase64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII="
                            onSendMessageWithSnapshot(txtInput, mockChartBase64)
                            attachChartShot = false
                        } else {
                            onSendMessage(txtInput)
                        }
                        txtInput = ""
                        focusManager.clearFocus()
                    }
                },
                containerColor = ElectricTeal,
                contentColor = ObsidianBg,
                shape = CircleShape,
                modifier = Modifier
                    .size(46.dp)
                    .testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Send,
                    contentDescription = "Send text button",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun ChatBubbleItem(message: ChatMessageEntity) {
    val isUser = message.role == "user"
    val bubbleColor = if (isUser) ElectricTeal else CardSlate
    val textColor = if (isUser) ObsidianBg else TextLight
    val alignment = if (isUser) Alignment.End else Alignment.Start
    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 2.dp)
    } else {
        RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 2.dp, bottomEnd = 16.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            // Optional Bot image leading
            if (!isUser) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(ElectricTeal.copy(alpha = 0.2f))
                        .border(0.5.dp, ElectricTeal, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SmartToy, contentDescription = "AI icon", tint = ElectricTeal, modifier = Modifier.size(12.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
            }

            Box(
                modifier = Modifier
                    .clip(bubbleShape)
                    .background(bubbleColor)
                    .border(0.5.dp, if (isUser) Color.Transparent else CoralBorder, bubbleShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message.content,
                    fontSize = 12.sp,
                    color = textColor,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun DotTypingIndicator() {
    val infiniteTransition = rememberInfiniteTransition(label = "TypingTransition")
    val translationY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -6f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "TypingDot"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(ElectricTeal.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.SmartToy, contentDescription = "AI thinking", tint = ElectricTeal, modifier = Modifier.size(10.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(CardSlate)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text("AI scanning ticks and formulating analysis...", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .graphicsLayer(translationY = translationY)
                    .clip(CircleShape)
                    .background(ElectricTeal)
            )
        }
    }
}

@Composable
fun RealTimeCandlestickChart(
    candles: List<com.example.data.model.Candle>,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "Aggregating Candlesticks...",
                color = TextMuted,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
        return
    }

    val minLow = candles.minOfOrNull { it.low } ?: 0.0
    val maxHigh = candles.maxOfOrNull { it.high } ?: 100.0
    val range = maxHigh - minLow

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val gridLinesCount = 3
        for (g in 0..gridLinesCount) {
            val gridY = (height / gridLinesCount) * g
            drawLine(
                color = CoralBorder.copy(alpha = 0.3f),
                start = Offset(0f, gridY),
                end = Offset(width, gridY),
                strokeWidth = 1f
            )
        }

        val candleWidth = width / candles.size
        for (i in candles.indices) {
            val candle = candles[i]
            val xCenter = (i * candleWidth) + (candleWidth / 2f)

            val yHigh = if (range > 0) height - (((candle.high - minLow) / range) * height).toFloat() else height / 2f
            val yLow = if (range > 0) height - (((candle.low - minLow) / range) * height).toFloat() else height / 2f
            val yOpen = if (range > 0) height - (((candle.open - minLow) / range) * height).toFloat() else height / 2f
            val yClose = if (range > 0) height - (((candle.close - minLow) / range) * height).toFloat() else height / 2f

            val isBullish = candle.close >= candle.open
            val color = if (isBullish) BullsGreen else BearsPink

            drawLine(
                color = color,
                start = Offset(xCenter, yHigh),
                end = Offset(xCenter, yLow),
                strokeWidth = 2f
            )

            val top = minOf(yOpen, yClose)
            val bottom = maxOf(yOpen, yClose)
            val bodyHeight = maxOf(3f, bottom - top)
            val rectWidth = maxOf(4f, candleWidth * 0.7f)

            drawRect(
                color = color,
                topLeft = Offset(xCenter - (rectWidth / 2f), top),
                size = androidx.compose.ui.geometry.Size(rectWidth, bodyHeight)
            )
        }
    }
}

@Composable
fun TradingDeskTabContent(
    viewModel: MarketIntelViewModel,
    onNavigateToLedger: () -> Unit
) {
    val accountInfo by viewModel.accountInfo.collectAsState()
    val autopilotConfig by viewModel.autopilotConfig.collectAsState()
    val liveIndices by viewModel.liveIndices.collectAsState()

    var manualSymbol by remember { mutableStateOf("1HZ10V") }
    var manualType by remember { mutableStateOf("BUY") }
    var manualQuantity by remember { mutableStateOf("0.50") }
    var slPointsInput by remember { mutableStateOf("50.0") }
    var tpPointsInput by remember { mutableStateOf("100.0") }

    var expandedSymbolDropdown by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(14.dp)
    ) {
        accountInfo?.let { account ->
            Card(
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(1.dp, CoralBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "METATRADER 5 SIMULATOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            fontWeight = FontWeight.Black
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (account.isSimulation) BullsGreen.copy(alpha = 0.15f) else ElectricTeal.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (account.isSimulation) "AUTOPILOT CONNECTED" else "BRIDGE ONLINE",
                                fontSize = 8.sp,
                                color = if (account.isSimulation) BullsGreen else ElectricTeal,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Account Balance", color = TextMuted, fontSize = 10.sp)
                            Text(
                                text = "$${String.format("%.2f", account.balance)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextLight,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Account Equity", color = TextMuted, fontSize = 10.sp)
                            Text(
                                text = "$${String.format("%.2f", account.equity)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = ElectricTeal,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Divider(color = CoralBorder, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Broker: ${account.mtBroker}", color = TextMuted, fontSize = 9.sp)
                        Text("Server: ${account.mtServer}", color = TextMuted, fontSize = 9.sp)
                        Text("Login ID: ${account.mtLoginId}", color = TextMuted, fontSize = 9.sp)
                    }
                }
            }
        }

        autopilotConfig?.let { config ->
            var riskPercent by remember(config.riskPercentagePerTrade) { mutableStateOf(config.riskPercentagePerTrade.toString()) }
            var slPoints by remember(config.defaultStopLossPoints) { mutableStateOf(config.defaultStopLossPoints.toString()) }
            var tpPoints by remember(config.defaultTakeProfitPoints) { mutableStateOf(config.defaultTakeProfitPoints.toString()) }
            var systemPrompt by remember(config.customSystemPrompt) { mutableStateOf(config.customSystemPrompt) }

            Card(
                colors = CardDefaults.cardColors(containerColor = CardSlate),
                border = BorderStroke(1.dp, CoralBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.SmartToy, contentDescription = "Autopilot", tint = ElectricTeal, modifier = Modifier.size(18.dp))
                            Text(
                                text = "AUTOMATIC CO-PILOT AGENT",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextLight,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Switch(
                            checked = config.isAutoPilotEnabled,
                            onCheckedChange = { isEnabled ->
                                viewModel.saveAutopilotConfig(config.copy(isAutoPilotEnabled = isEnabled))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianBg,
                                checkedTrackColor = ElectricTeal,
                                uncheckedThumbColor = TextMuted,
                                uncheckedTrackColor = ObsidianBg
                            ),
                            modifier = Modifier.testTag("autopilot_switch")
                        )
                    }

                    Text(
                        text = "Once activated, the algorithmic engine continuously screens assets, parses RSI trends, candlestick parameters, and triggers risk-mitigated trades automatically on each tick.",
                        fontSize = 11.sp,
                        color = TextMuted,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = riskPercent,
                            onValueChange = { riskPercent = it },
                            label = { Text("Risk % per Trade", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight,
                                focusedBorderColor = ElectricTeal,
                                unfocusedBorderColor = CoralBorder
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = slPoints,
                            onValueChange = { slPoints = it },
                            label = { Text("SL Target Points", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight,
                                focusedBorderColor = ElectricTeal,
                                unfocusedBorderColor = CoralBorder
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )

                        OutlinedTextField(
                            value = tpPoints,
                            onValueChange = { tpPoints = it },
                            label = { Text("TP Target Points", fontSize = 10.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = TextLight,
                                unfocusedTextColor = TextLight,
                                focusedBorderColor = ElectricTeal,
                                unfocusedBorderColor = CoralBorder
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = systemPrompt,
                        onValueChange = { systemPrompt = it },
                        label = { Text("Custom Risk Instructions to Gemini Advisor", fontSize = 10.sp) },
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedBorderColor = ElectricTeal,
                            unfocusedBorderColor = CoralBorder
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            val nextRisk = riskPercent.toDoubleOrNull() ?: config.riskPercentagePerTrade
                            val nextSl = slPoints.toDoubleOrNull() ?: config.defaultStopLossPoints
                            val nextTp = tpPoints.toDoubleOrNull() ?: config.defaultTakeProfitPoints
                            viewModel.saveAutopilotConfig(
                                config.copy(
                                    riskPercentagePerTrade = nextRisk,
                                    defaultStopLossPoints = nextSl,
                                    defaultTakeProfitPoints = nextTp,
                                    customSystemPrompt = systemPrompt
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricTeal),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save Autopilot Constraints", color = ObsidianBg, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(1.dp, CoralBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "MANUAL DIRECT ORDER TICKET",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontWeight = FontWeight.Black
                )

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { expandedSymbolDropdown = true },
                        border = BorderStroke(1.dp, CoralBorder),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextLight)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Asset: $manualSymbol")
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                        }
                    }

                    DropdownMenu(
                        expanded = expandedSymbolDropdown,
                        onDismissRequest = { expandedSymbolDropdown = false },
                        modifier = Modifier.fillMaxWidth(0.9f).background(CardSlate)
                    ) {
                        liveIndices.forEach { index ->
                            DropdownMenuItem(
                                text = { Text("${index.name} [Quote: $${String.format("%.2f", index.quote)}]", color = TextLight, fontSize = 11.sp) },
                                onClick = {
                                    manualSymbol = index.symbol
                                    expandedSymbolDropdown = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { manualType = "BUY" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (manualType == "BUY") BullsGreen else CardSlate
                        ),
                        border = BorderStroke(1.dp, if (manualType == "BUY") BullsGreen else CoralBorder),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "BUY (LONG)",
                            color = if (manualType == "BUY") ObsidianBg else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = { manualType = "SELL" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (manualType == "SELL") BearsPink else CardSlate
                        ),
                        border = BorderStroke(1.dp, if (manualType == "SELL") BearsPink else CoralBorder),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "SELL (SHORT)",
                            color = if (manualType == "SELL") TextLight else TextMuted,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = manualQuantity,
                        onValueChange = { manualQuantity = it },
                        label = { Text("Volume (Lots)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedBorderColor = ElectricTeal,
                            unfocusedBorderColor = CoralBorder
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = slPointsInput,
                        onValueChange = { slPointsInput = it },
                        label = { Text("SL (Points)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedBorderColor = ElectricTeal,
                            unfocusedBorderColor = CoralBorder
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = tpPointsInput,
                        onValueChange = { tpPointsInput = it },
                        label = { Text("TP (Points)", fontSize = 10.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextLight,
                            unfocusedTextColor = TextLight,
                            focusedBorderColor = ElectricTeal,
                            unfocusedBorderColor = CoralBorder
                        ),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val selectedIndexQuote = liveIndices.find { it.symbol == manualSymbol }?.quote ?: 0.0
                Button(
                    onClick = {
                        val volume = manualQuantity.toDoubleOrNull() ?: 0.1
                        val slPoints = slPointsInput.toDoubleOrNull() ?: 50.0
                        val tpPoints = tpPointsInput.toDoubleOrNull() ?: 100.0
                        viewModel.openManualTrade(
                            symbol = manualSymbol,
                            type = manualType,
                            quantity = volume,
                            slPoints = slPoints,
                            tpPoints = tpPoints
                        )
                        onNavigateToLedger()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = if (manualType == "BUY") BullsGreen else BearsPink),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    enabled = selectedIndexQuote > 0.0
                ) {
                    Text(
                        text = "EXECUTE SIMULATED ORDER ON $manualSymbol",
                        color = if (manualType == "BUY") ObsidianBg else TextLight,
                        fontWeight = FontWeight.Black,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun TradingLedgerTabContent(
    viewModel: MarketIntelViewModel
) {
    val activePositions by viewModel.activePositions.collectAsState()
    val tradeHistory by viewModel.tradeHistory.collectAsState()

    val totalTrades = tradeHistory.size
    val profitableTrades = tradeHistory.count { it.profit > 0.0 }
    val winRate = if (totalTrades > 0) (profitableTrades.toFloat() / totalTrades * 100f) else 0f
    val totalClosedNet = tradeHistory.sumOf { it.profit }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CardSlate),
            border = BorderStroke(0.5.dp, CoralBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 14.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "TRADING JOURNAL PERFORMANCE METRICS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    fontWeight = FontWeight.Black
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Total Closed Trades", color = TextMuted, fontSize = 9.sp)
                        Text("$totalTrades", style = MaterialTheme.typography.titleMedium, color = TextLight, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("Win Rate %", color = TextMuted, fontSize = 9.sp)
                        Text("${String.format("%.1f", winRate)}%", style = MaterialTheme.typography.titleMedium, color = if (winRate >= 50f) BullsGreen else BearsPink, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Text("Net Closed Profit", color = TextMuted, fontSize = 9.sp)
                        Text(
                            text = if (totalClosedNet >= 0) "+$${String.format("%.2f", totalClosedNet)}" else "-$${String.format("%.2f", Math.abs(totalClosedNet))}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (totalClosedNet >= 0) BullsGreen else BearsPink,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Text(
            text = "LIVE ACTIVE POSITIONS (${activePositions.size})",
            fontSize = 10.sp,
            color = TextMuted,
            fontWeight = FontWeight.Black,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (activePositions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSlate)
                    .border(0.5.dp, CoralBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("No open positions. Use manual desk or engage Autopilot.", color = TextMuted, fontSize = 11.sp)
            }
        } else {
            activePositions.forEach { pos ->
                val pnlColor = if (pos.profit >= 0) BullsGreen else BearsPink
                val pnlText = if (pos.profit >= 0) "+$${String.format("%.2f", pos.profit)}" else "-$${String.format("%.2f", Math.abs(pos.profit))}"

                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate),
                    border = BorderStroke(1.dp, CoralBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1.3f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(pos.symbol, color = TextLight, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                if (pos.isAutoPilot) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(ElectricTeal.copy(alpha = 0.15f))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text("AUTO", color = ElectricTeal, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                text = "${pos.type} ${pos.quantity} Lots | Entry: ${String.format("%.2f", pos.entryPrice)}",
                                color = TextMuted,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "SL: ${String.format("%.2f", pos.stopLoss)} | TP: ${String.format("%.2f", pos.takeProfit)}",
                                color = TextMuted.copy(alpha = 0.7f),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = pnlText,
                                color = pnlColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { viewModel.closeActivePosition(pos) },
                                colors = ButtonDefaults.buttonColors(containerColor = BearsPink.copy(alpha = 0.15f)),
                                border = BorderStroke(0.5.dp, BearsPink),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.height(22.dp),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("MANUAL CLOSE", color = BearsPink, fontSize = 8.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "COMPLETED TRADE LEDGER JOURNAL",
                fontSize = 10.sp,
                color = TextMuted,
                fontWeight = FontWeight.Black
            )
            if (tradeHistory.isNotEmpty()) {
                TextButton(onClick = { viewModel.clearTradeHistory() }) {
                    Text("Purge journal ledger", color = BearsPink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (tradeHistory.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardSlate)
                    .border(0.5.dp, CoralBorder, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("No closed trades logged yet.", color = TextMuted, fontSize = 11.sp)
            }
        } else {
            tradeHistory.forEach { log ->
                val outcomeColor = if (log.profit >= 0) BullsGreen else BearsPink
                val outcomeSign = if (log.profit >= 0) "+$${String.format("%.2f", log.profit)}" else "-$${String.format("%.2f", Math.abs(log.profit))}"

                Card(
                    colors = CardDefaults.cardColors(containerColor = CardSlate.copy(alpha = 0.7f)),
                    border = BorderStroke(0.5.dp, CoralBorder.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(log.symbol, color = TextLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(if (log.type == "BUY") BullsGreen.copy(alpha = 0.1f) else BearsPink.copy(alpha = 0.1f))
                                            .padding(horizontal = 3.dp, vertical = 1.dp)
                                    ) {
                                        Text(log.type, color = if (log.type == "BUY") BullsGreen else BearsPink, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text("Lots: ${log.quantity} | Entry: $${String.format("%.2f", log.entryPrice)} | Exit: $${String.format("%.2f", log.exitPrice)}", color = TextMuted, fontSize = 9.sp)
                            }

                            Text(
                                text = outcomeSign,
                                color = outcomeColor,
                                fontWeight = FontWeight.Black,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Exit trigger: ${log.exitReason}",
                                fontSize = 9.sp,
                                color = if (log.exitReason.contains("Hit")) WarningGold else TextMuted,
                                fontWeight = FontWeight.Bold
                            )
                            val exitDateStr = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(log.exitTime))
                            Text("Closed at: $exitDateStr", fontSize = 8.sp, color = TextMuted)
                        }
                    }
                }
            }
        }
    }
}
