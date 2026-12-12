package com.goldbook.data

import kotlin.math.abs

/** Buy vs sell amounts for one view (order book band or trade flow). */
data class Side(val buy: Double, val sell: Double) {
    val total: Double get() = buy + sell
    val buyPct: Double get() = if (total > 0) buy / total * 100 else 50.0
    val sellPct: Double get() = 100 - buyPct
    /** -100 (all sell) … +100 (all buy). */
    val imbalance: Double get() = if (total > 0) (buy - sell) / total * 100 else 0.0
}

data class Band(val label: String, val pct: Double?, val side: Side)

data class Wall(val price: Double, val size: Double, val distPct: Double, val isBid: Boolean)

data class Flow(val side: Side, val count: Int, val minutes: Double, val largestBuy: Trade?, val largestSell: Trade?)

/** Resting orders summed over one price range [from, from + width). */
data class Zone(val from: Double, val to: Double, val bid: Double, val ask: Double) {
    val total: Double get() = bid + ask
}

data class ZoneView(val zones: List<Zone>, val lo: Double, val hi: Double)

data class Verdict(val score: Int, val title: String, val lines: List<String>)

object Analyzer {
    /** Bid vs ask volume (in gold units) within ±pct of mid; null = whole book received. */
    fun bands(book: OrderBook): List<Band> {
        val mid = book.mid
        fun band(label: String, pct: Double?): Band {
            val lo = if (pct == null) 0.0 else mid * (1 - pct / 100)
            val hi = if (pct == null) Double.MAX_VALUE else mid * (1 + pct / 100)
            val b = book.bids.filter { it.price >= lo }.sumOf { it.size }
            val a = book.asks.filter { it.price <= hi }.sumOf { it.size }
            return Band(label, pct, Side(b, a))
        }
        return listOf(band("±0,1 %", 0.1), band("±0,25 %", 0.25), band("±0,5 %", 0.5), band("±1 %", 1.0), band("Celá kniha", null))
    }

    /** Biggest resting orders on each side ("walls"). */
    fun walls(book: OrderBook, n: Int = 4): Pair<List<Wall>, List<Wall>> {
        val mid = book.mid.takeIf { it > 0 } ?: return emptyList<Wall>() to emptyList()
        val bids = book.bids.sortedByDescending { it.size }.take(n)
            .map { Wall(it.price, it.size, (it.price - mid) / mid * 100, true) }.sortedByDescending { it.price }
        val asks = book.asks.sortedByDescending { it.size }.take(n)
            .map { Wall(it.price, it.size, (it.price - mid) / mid * 100, false) }.sortedBy { it.price }
        return bids to asks
    }

    /** Aggressive (market) buying vs selling from the latest trades. */
    fun flow(trades: List<Trade>): Flow {
        val buy = trades.filter { it.isBuy }.sumOf { it.size }
        val sell = trades.filter { !it.isBuy }.sumOf { it.size }
        val times = trades.map { it.time }.filter { it > 0 }
        val minutes = if (times.size > 1) (times.max() - times.min()) / 60000.0 else 0.0
        return Flow(
            Side(buy, sell), trades.size, minutes,
            trades.filter { it.isBuy }.maxByOrNull { it.size },
            trades.filter { !it.isBuy }.maxByOrNull { it.size },
        )
    }

    /** Groups the whole received book into price ranges of [width] dollars; biggest ranges first. */
    fun zones(book: OrderBook, width: Double, top: Int = 8): ZoneView {
        val all = book.bids.map { it to true } + book.asks.map { it to false }
        if (all.isEmpty()) return ZoneView(emptyList(), 0.0, 0.0)
        val map = linkedMapOf<Long, DoubleArray>()
        all.forEach { (l, isBid) ->
            val key = kotlin.math.floor(l.price / width).toLong()
            val a = map.getOrPut(key) { DoubleArray(2) }
            if (isBid) a[0] += l.size else a[1] += l.size
        }
        val zones = map.map { (k, a) -> Zone(k * width, (k + 1) * width, a[0], a[1]) }
            .sortedByDescending { it.total }.take(top).sortedByDescending { it.from }
        return ZoneView(zones, all.minOf { it.first.price }, all.maxOf { it.first.price })
    }

    fun oiChangePct(points: List<OiPoint>): Double? {
        if (points.size < 2) return null
        val now = points.first().oi
        val old = points.last().oi
        return if (old > 0) (now - old) / old * 100 else null
    }

    /**
     * Simple, transparent summary of who is stronger right now. Each factor adds or removes points;
     * no prediction, just a description of the current data.
     */
    fun verdict(
        bands: List<Band>, flow: Flow?, ratio: RatioPoint?, ticker: Ticker?, oiChange: Double?,
    ): Verdict {
        var score = 0
        val lines = mutableListOf<String>()

        bands.firstOrNull { it.pct == 0.5 }?.let { b ->
            val im = b.side.imbalance
            val pts = when { im > 25 -> 2; im > 10 -> 1; im < -25 -> -2; im < -10 -> -1; else -> 0 }
            score += pts
            lines += "Kniha ±0,5 %: ${fmtPct(b.side.buyPct, 0)} nákup / ${fmtPct(b.side.sellPct, 0)} predaj" + mark(pts)
        }
        flow?.let { f ->
            val im = f.side.imbalance
            val pts = when { im > 20 -> 2; im > 8 -> 1; im < -20 -> -2; im < -8 -> -1; else -> 0 }
            score += pts
            lines += "Market obchody: ${fmtPct(f.side.buyPct, 0)} kupujúci / ${fmtPct(f.side.sellPct, 0)} predávajúci" + mark(pts)
        }
        ratio?.let { r ->
            // Crowd positioning is read as a contrarian hint only when extreme.
            val longPct = r.buyRatio * 100
            lines += "Účty long/short: ${fmtPct(longPct, 0)} / ${fmtPct(100 - longPct, 0)}" +
                when { longPct > 70 -> " (dav silno v long – riziko výplachu)"; longPct < 30 -> " (dav silno v short – riziko short squeeze)"; else -> "" }
        }
        ticker?.let { t ->
            if (abs(t.fundingRate) > 0.0001)
                lines += "Funding ${fmtSigned(t.fundingRate, 4)} % – platia " + if (t.fundingRate > 0) "longy shortom" else "shorty longom"
        }
        oiChange?.let { lines += "Open interest za 24 h: ${fmtSigned(it, 1)} %" }

        val title = when {
            score >= 3 -> "Silná prevaha kupujúcich"
            score >= 1 -> "Mierna prevaha kupujúcich"
            score <= -3 -> "Silná prevaha predávajúcich"
            score <= -1 -> "Mierna prevaha predávajúcich"
            else -> "Vyrovnaný trh"
        }
        return Verdict(score, title, lines)
    }

    private fun mark(pts: Int) = when { pts > 0 -> "  ▲"; pts < 0 -> "  ▼"; else -> "" }
}

fun fmt(v: Double, dec: Int = 2): String = String.format(java.util.Locale("sk", "SK"), "%,.${dec}f", v)
fun fmtPct(v: Double, dec: Int = 1): String = fmt(v, dec) + " %"
fun fmtSigned(v: Double, dec: Int = 2): String = (if (v > 0) "+" else "") + fmt(v, dec)
fun fmtBig(v: Double): String = when {
    abs(v) >= 1e9 -> fmt(v / 1e9, 2) + " mld"
    abs(v) >= 1e6 -> fmt(v / 1e6, 2) + " mil"
    abs(v) >= 1e3 -> fmt(v / 1e3, 1) + " tis"
    else -> fmt(v, 2)
}
