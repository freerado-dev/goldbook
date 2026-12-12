package com.goldbook.data

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Gold contracts on Bybit (USDT perpetuals, category "linear"). */
val GOLD_SYMBOLS = listOf("XAUUSDT", "XAUTUSDT", "PAXGUSDT")

data class Level(val price: Double, val size: Double) {
    val value: Double get() = price * size
}

data class OrderBook(val bids: List<Level>, val asks: List<Level>, val ts: Long) {
    val bestBid: Double get() = bids.firstOrNull()?.price ?: 0.0
    val bestAsk: Double get() = asks.firstOrNull()?.price ?: 0.0
    val mid: Double get() = if (bestBid > 0 && bestAsk > 0) (bestBid + bestAsk) / 2 else 0.0
}

data class Ticker(
    val last: Double,
    val change24hPct: Double,
    val high24h: Double,
    val low24h: Double,
    val turnover24h: Double,
    val openInterest: Double,
    val openInterestValue: Double,
    val fundingRate: Double,
)

data class Trade(val price: Double, val size: Double, val isBuy: Boolean, val time: Long)

data class RatioPoint(val buyRatio: Double, val sellRatio: Double, val ts: Long)

data class OiPoint(val oi: Double, val ts: Long)

class BybitException(msg: String) : Exception(msg)

/** Public Bybit v5 market API – no key needed. Blocking calls, run them on Dispatchers.IO. */
object BybitApi {
    private const val BASE = "https://api.bybit.com"

    private fun get(path: String): JSONObject {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8000
            conn.readTimeout = 10000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "GoldBook/1.0")
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code == 403) throw BybitException("Bybit odmietol prístup (403) – možno blokuje tvoju krajinu/IP.")
            if (code !in 200..299) throw BybitException("Bybit HTTP $code")
            val json = JSONObject(body)
            val rc = json.optInt("retCode", -1)
            if (rc != 0) throw BybitException("Bybit: ${json.optString("retMsg")} ($rc)")
            return json.getJSONObject("result")
        } finally {
            conn.disconnect()
        }
    }

    private fun levels(arr: JSONArray): List<Level> = (0 until arr.length()).map {
        val l = arr.getJSONArray(it)
        Level(l.getString(0).toDouble(), l.getString(1).toDouble())
    }

    private fun JSONObject.d(key: String): Double = optString(key, "").toDoubleOrNull() ?: 0.0

    fun orderBook(symbol: String, limit: Int = 500): OrderBook {
        val r = get("/v5/market/orderbook?category=linear&symbol=$symbol&limit=$limit")
        return OrderBook(levels(r.getJSONArray("b")), levels(r.getJSONArray("a")), r.optLong("ts"))
    }

    fun ticker(symbol: String): Ticker {
        val list = get("/v5/market/tickers?category=linear&symbol=$symbol").getJSONArray("list")
        if (list.length() == 0) throw BybitException("Symbol $symbol na Bybite nie je")
        val t = list.getJSONObject(0)
        return Ticker(
            last = t.d("lastPrice"),
            change24hPct = t.d("price24hPcnt") * 100,
            high24h = t.d("highPrice24h"),
            low24h = t.d("lowPrice24h"),
            turnover24h = t.d("turnover24h"),
            openInterest = t.d("openInterest"),
            openInterestValue = t.d("openInterestValue"),
            fundingRate = t.d("fundingRate") * 100,
        )
    }

    fun recentTrades(symbol: String, limit: Int = 1000): List<Trade> {
        val list = get("/v5/market/recent-trade?category=linear&symbol=$symbol&limit=$limit").getJSONArray("list")
        return (0 until list.length()).map {
            val t = list.getJSONObject(it)
            Trade(t.d("price"), t.d("size"), t.optString("side") == "Buy", t.optString("time").toLongOrNull() ?: 0L)
        }
    }

    /** Share of accounts long (buyRatio) vs short (sellRatio), newest first. */
    fun longShortRatio(symbol: String, period: String = "1h", limit: Int = 24): List<RatioPoint> {
        val list = get("/v5/market/account-ratio?category=linear&symbol=$symbol&period=$period&limit=$limit").getJSONArray("list")
        return (0 until list.length()).map {
            val p = list.getJSONObject(it)
            RatioPoint(p.d("buyRatio"), p.d("sellRatio"), p.optString("timestamp").toLongOrNull() ?: 0L)
        }
    }

    /** Open interest history, newest first. */
    fun openInterest(symbol: String, interval: String = "1h", limit: Int = 25): List<OiPoint> {
        val list = get("/v5/market/open-interest?category=linear&symbol=$symbol&intervalTime=$interval&limit=$limit").getJSONArray("list")
        return (0 until list.length()).map {
            val p = list.getJSONObject(it)
            OiPoint(p.d("openInterest"), p.optString("timestamp").toLongOrNull() ?: 0L)
        }
    }
}
