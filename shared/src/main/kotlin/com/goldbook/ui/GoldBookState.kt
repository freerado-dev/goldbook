package com.goldbook.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.goldbook.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class GoldBookState {
    var symbol by mutableStateOf(GOLD_SYMBOLS.first())
    var refreshSec by mutableStateOf(3)
    var zoneWidth by mutableStateOf(5.0)
    var paused by mutableStateOf(false)
    /** Set by the platform when the window/app is not visible – stops network polling. */
    var inBackground = false

    var book by mutableStateOf<OrderBook?>(null)
    var ticker by mutableStateOf<Ticker?>(null)
    var flow by mutableStateOf<Flow?>(null)
    var ratios by mutableStateOf<List<RatioPoint>>(emptyList())
    var oi by mutableStateOf<List<OiPoint>>(emptyList())
    var error by mutableStateOf<String?>(null)
    var updatedAt by mutableStateOf(0L)
    var loading by mutableStateOf(false)

    /** History of the ±0.5 % book imbalance, for the small live chart (oldest first). */
    var imbalanceHistory by mutableStateOf<List<Double>>(emptyList())

    private var lastSlow = 0L
    private var slowSymbol = ""

    fun switchSymbol(s: String) {
        if (s == symbol) return
        symbol = s
        book = null; ticker = null; flow = null; ratios = emptyList(); oi = emptyList()
        imbalanceHistory = emptyList(); error = null; lastSlow = 0L
    }

    private class Result(
        val book: OrderBook, val ticker: Ticker, val flow: Flow,
        val slow: Boolean, val ratios: List<RatioPoint>?, val oi: List<OiPoint>?, val at: Long,
    )

    /** Fast data every refresh; long/short + OI history once a minute. Called from the UI scope. */
    suspend fun refresh(force: Boolean = false) {
        val sym = symbol
        val now = System.currentTimeMillis()
        val slow = force || slowSymbol != sym || now - lastSlow > 60_000
        loading = true
        try {
            val res = withContext(Dispatchers.IO) {
                coroutineScope {
                    val b = async { BybitApi.orderBook(sym) }
                    val t = async { BybitApi.ticker(sym) }
                    val tr = async { BybitApi.recentTrades(sym) }
                    val r = if (slow) async { runCatching { BybitApi.longShortRatio(sym) }.getOrNull() } else null
                    val o = if (slow) async { runCatching { BybitApi.openInterest(sym) }.getOrNull() } else null
                    Result(b.await(), t.await(), Analyzer.flow(tr.await()), slow, r?.await(), o?.await(), now)
                }
            }
            if (sym != symbol) return
            book = res.book; ticker = res.ticker; flow = res.flow
            if (res.slow) { res.ratios?.let { ratios = it }; res.oi?.let { oi = it }; lastSlow = res.at; slowSymbol = sym }
            Analyzer.bands(res.book).firstOrNull { it.pct == 0.5 }?.let {
                imbalanceHistory = (imbalanceHistory + it.side.imbalance).takeLast(120)
            }
            error = null
            updatedAt = System.currentTimeMillis()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = when (e) {
                is BybitException -> e.message
                is java.net.UnknownHostException -> "Bez internetu – nedá sa spojiť s Bybitom."
                is java.net.SocketTimeoutException -> "Bybit neodpovedá (timeout)."
                else -> e.message ?: e.toString()
            }
        } finally {
            loading = false
        }
    }

    suspend fun loop() {
        while (true) {
            if (!paused && !inBackground) refresh()
            delay(refreshSec * 1000L)
        }
    }
}
