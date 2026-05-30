package com.example.data.remote

import android.util.Log
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.TimeUnit
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class DerivResponse(
    val msg_type: String?,
    val error: Map<String, Any?>?,
    val tick: DerivTickResponse?
)

@JsonClass(generateAdapter = true)
data class DerivTickResponse(
    val symbol: String?,
    val quote: Double?,
    val bid: Double?,
    val ask: Double?,
    val epoch: Long?,
    val id: String?
)

class DerivWebSocketClient {
    private val client = OkHttpClient.Builder()
        .pingInterval(15, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    
    private val responseAdapter = moshi.adapter(DerivResponse::class.java)

    private val _tickFlow = MutableSharedFlow<DerivTickResponse>(extraBufferCapacity = 120)
    val tickFlow: SharedFlow<DerivTickResponse> = _tickFlow.asSharedFlow()

    private val _connectionState = MutableSharedFlow<Boolean>(replay = 1)
    val connectionState = _connectionState.asSharedFlow()

    fun connect() {
        if (webSocket != null) return
        val request = Request.Builder()
            .url("wss://ws.binaryws.com/websockets/v3?app_id=1089")
            .build()
        
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.d("DerivWS", "WebSocket Connected successfully")
                _connectionState.tryEmit(true)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val response = responseAdapter.fromJson(text)
                    if (response?.msg_type == "tick" && response.tick != null) {
                        _tickFlow.tryEmit(response.tick)
                    } else if (response?.error != null) {
                        Log.e("DerivWS", "API error output: ${response.error}")
                    }
                } catch (e: Exception) {
                    Log.e("DerivWS", "Parsing failure parsing response text", e)
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("DerivWS", "WS Closing: $reason")
                _connectionState.tryEmit(false)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.d("DerivWS", "WS Closed callback")
                _connectionState.tryEmit(false)
                this@DerivWebSocketClient.webSocket = null
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.e("DerivWS", "WS Connect Failure", t)
                _connectionState.tryEmit(false)
                this@DerivWebSocketClient.webSocket = null
            }
        })
    }

    fun subscribe(symbol: String) {
        val subscribeMsg = "{\"ticks\": \"$symbol\"}"
        webSocket?.send(subscribeMsg)
    }

    fun unsubscribe(subscriptionId: String) {
        val unsubscribeMsg = "{\"forget\": \"$subscriptionId\"}"
        webSocket?.send(unsubscribeMsg)
    }

    fun disconnect() {
        webSocket?.close(1000, "Normal close from app disconnect")
        webSocket = null
    }
}
