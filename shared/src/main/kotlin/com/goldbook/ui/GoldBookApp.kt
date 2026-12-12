package com.goldbook.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goldbook.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

object GB {
    val bg = Color(0xFF0B0C0F)
    val card = Color(0xFF16181D)
    val cardBorder = Color(0x22FFFFFF)
    val gold = Color(0xFFE6B54A)
    val green = Color(0xFF2EBD85)
    val red = Color(0xFFF6465D)
    val text = Color(0xFFEDEDED)
    val dim = Color(0xFF8A8F98)
}

private val goldScheme = darkColorScheme(
    primary = GB.gold, onPrimary = Color.Black, background = GB.bg, surface = GB.card,
    onBackground = GB.text, onSurface = GB.text,
)

@Composable
fun GoldBookApp(state: GoldBookState = remember { GoldBookState() }) {
    LaunchedEffect(state) { state.loop() }
    MaterialTheme(colorScheme = goldScheme) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF1A1609), GB.bg, GB.bg))
            )
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp)) {
                val w = maxWidth
                Column(Modifier.fillMaxSize()) {
                    Header(state, compact = w < 600.dp)
                    Spacer(Modifier.height(8.dp))
                    when {
                        w >= 1100.dp -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScrollCol(Modifier.weight(1f)) { VerdictCard(state); BandsCard(state); ImbalanceCard(state) }
                            ScrollCol(Modifier.weight(1f)) { FlowCard(state); RatioCard(state); StatsCard(state) }
                            ScrollCol(Modifier.weight(1f)) { ZonesCard(state); LadderCard(state, rows = 18); WallsCard(state) }
                        }
                        w >= 680.dp -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ScrollCol(Modifier.weight(1.1f)) {
                                VerdictCard(state); BandsCard(state); FlowCard(state); ImbalanceCard(state); RatioCard(state); StatsCard(state)
                            }
                            ScrollCol(Modifier.weight(1f)) { ZonesCard(state); LadderCard(state, rows = 16); WallsCard(state) }
                        }
                        else -> ScrollCol(Modifier.fillMaxSize()) {
                            VerdictCard(state); BandsCard(state); ZonesCard(state); FlowCard(state); LadderCard(state, rows = 10)
                            WallsCard(state); ImbalanceCard(state); RatioCard(state); StatsCard(state)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScrollCol(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp), content = content,
    )
}

// ---------------------------------------------------------------- header

@Composable
private fun Header(s: GoldBookState, compact: Boolean) {
    val scope = rememberCoroutineScope()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    val t = s.ticker

    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("GoldBook", color = GB.gold, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Spacer(Modifier.width(10.dp))
            if (t != null) {
                Text(fmt(t.last, 2), color = GB.text, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.width(8.dp))
                Text(fmtSigned(t.change24hPct, 2) + " %", color = if (t.change24hPct >= 0) GB.green else GB.red, fontSize = 15.sp)
            }
            Spacer(Modifier.weight(1f))
            Pill(if (s.paused) "▶" else "⏸", selected = s.paused) { s.paused = !s.paused }
            Spacer(Modifier.width(6.dp))
            Pill(if (s.loading) "…" else "⟳", selected = false) { scope.launch { s.refresh(force = true) } }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            GOLD_SYMBOLS.forEach { sym ->
                Pill(sym.removeSuffix("USDT"), selected = sym == s.symbol) {
                    s.switchSymbol(sym); scope.launch { s.refresh(force = true) }
                }
                Spacer(Modifier.width(6.dp))
            }
            Spacer(Modifier.weight(1f))
            if (!compact) {
                Text("obnova", color = GB.dim, fontSize = 12.sp)
                Spacer(Modifier.width(6.dp))
            }
            listOf(1, 3, 10).forEach { sec ->
                Pill("${sec}s", selected = s.refreshSec == sec, small = true) { s.refreshSec = sec }
                Spacer(Modifier.width(4.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        val status = when {
            s.error != null -> "⚠ ${s.error}"
            s.updatedAt == 0L -> "Načítavam z Bybitu…"
            s.paused -> "Pozastavené · ${s.symbol} perpetual"
            else -> "Live · ${s.symbol} perpetual · pred ${max(0L, (now - s.updatedAt) / 1000)} s"
        }
        Text(status, color = if (s.error != null) GB.red else GB.dim, fontSize = 12.sp)
    }
}

@Composable
private fun Pill(label: String, selected: Boolean, small: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50))
            .background(if (selected) GB.gold else Color(0x1FFFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = if (small) 9.dp else 12.dp, vertical = if (small) 5.dp else 7.dp),
    ) {
        Text(label, color = if (selected) Color.Black else GB.text, fontSize = if (small) 12.sp else 14.sp, fontWeight = FontWeight.Medium)
    }
}

// ---------------------------------------------------------------- cards

@Composable
private fun CardBox(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(GB.card.copy(alpha = 0.92f))
            .border(1.dp, GB.cardBorder, RoundedCornerShape(18.dp))
            .padding(14.dp),
    ) {
        Text(title, color = GB.gold, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        if (subtitle != null) Text(subtitle, color = GB.dim, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun Placeholder() = Text("Čakám na dáta…", color = GB.dim, fontSize = 13.sp)

@Composable
private fun VerdictCard(s: GoldBookState) {
    val book = s.book
    CardBox("Súhrn teraz") {
        if (book == null) { Placeholder(); return@CardBox }
        val v = Analyzer.verdict(
            Analyzer.bands(book), s.flow, s.ratios.firstOrNull(), s.ticker, Analyzer.oiChangePct(s.oi),
        )
        val col = when { v.score > 0 -> GB.green; v.score < 0 -> GB.red; else -> GB.gold }
        Text(v.title, color = col, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        ScoreMeter(v.score)
        Spacer(Modifier.height(10.dp))
        v.lines.forEach { Text("• $it", color = GB.text, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        Spacer(Modifier.height(8.dp))
        Text("Len popis aktuálnych dát z Bybitu, nie investičné odporúčanie.", color = GB.dim, fontSize = 11.sp)
    }
}

@Composable
private fun ScoreMeter(score: Int) {
    // -4 … +4
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        val h = size.height
        drawRoundRect(Brush.horizontalGradient(listOf(GB.red, Color(0xFF3A3D44), GB.green)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2))
        val x = ((score.coerceIn(-4, 4) + 4) / 8f) * size.width
        drawCircle(Color.White, radius = h * 0.85f, center = Offset(x.coerceIn(h, size.width - h), h / 2))
    }
}

@Composable
private fun SplitBar(buyPct: Double, height: Dp = 22.dp, leftLabel: String? = null, rightLabel: String? = null) {
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(6.dp)).background(GB.red.copy(alpha = 0.85f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth((buyPct / 100).toFloat().coerceIn(0f, 1f)).background(GB.green.copy(alpha = 0.9f)))
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(leftLabel ?: fmtPct(buyPct, 0), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text(rightLabel ?: fmtPct(100 - buyPct, 0), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BandsCard(s: GoldBookState) {
    val book = s.book
    CardBox("Order book: nákup vs predaj", "Čakajúce limitné príkazy podľa vzdialenosti od ceny (v uncách / kontraktoch)") {
        if (book == null) { Placeholder(); return@CardBox }
        Row {
            Text("Nákup (bid)", color = GB.green, fontSize = 12.sp); Spacer(Modifier.weight(1f))
            Text("Predaj (ask)", color = GB.red, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Analyzer.bands(book).forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                Text(b.label, color = GB.dim, fontSize = 12.sp, modifier = Modifier.width(78.dp))
                Box(Modifier.weight(1f)) {
                    SplitBar(b.side.buyPct, leftLabel = "${fmtPct(b.side.buyPct, 0)} · ${fmtBig(b.side.buy)}", rightLabel = "${fmtBig(b.side.sell)} · ${fmtPct(b.side.sellPct, 0)}")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val spread = book.bestAsk - book.bestBid
        Text("Bid ${fmt(book.bestBid)} · Ask ${fmt(book.bestAsk)} · spread ${fmt(spread)} · ${book.bids.size}+${book.asks.size} úrovní", color = GB.dim, fontSize = 11.sp)
    }
}

@Composable
private fun FlowCard(s: GoldBookState) {
    val f = s.flow
    CardBox("Market obchody (agresori)", "Kto práve kupuje / predáva za trhovú cenu – posledné obchody") {
        if (f == null) { Placeholder(); return@CardBox }
        SplitBar(f.side.buyPct, height = 28.dp,
            leftLabel = "Kúpa ${fmtPct(f.side.buyPct, 0)} · ${fmtBig(f.side.buy)}",
            rightLabel = "${fmtBig(f.side.sell)} · ${fmtPct(f.side.sellPct, 0)} Predaj")
        Spacer(Modifier.height(8.dp))
        Text("${f.count} obchodov za posledných ${fmt(f.minutes, 1)} min", color = GB.dim, fontSize = 12.sp)
        f.largestBuy?.let { Text("Najväčší nákup: ${fmt(it.size, 2)} @ ${fmt(it.price)}", color = GB.green, fontSize = 12.sp) }
        f.largestSell?.let { Text("Najväčší predaj: ${fmt(it.size, 2)} @ ${fmt(it.price)}", color = GB.red, fontSize = 12.sp) }
    }
}

@Composable
private fun ImbalanceCard(s: GoldBookState) {
    CardBox("Vývoj prevahy v knihe (±0,5 %)", "Od spustenia appky · hore = viac nákupných príkazov") {
        val h = s.imbalanceHistory
        if (h.size < 2) { Text("Zbieram dáta…", color = GB.dim, fontSize = 13.sp); return@CardBox }
        LineChart(h, Modifier.fillMaxWidth().height(110.dp), symmetric = true)
        Row {
            Text("-100 predaj", color = GB.red, fontSize = 10.sp); Spacer(Modifier.weight(1f))
            Text("teraz ${fmtSigned(h.last(), 0)}", color = if (h.last() >= 0) GB.green else GB.red, fontSize = 11.sp)
            Spacer(Modifier.weight(1f)); Text("+100 nákup", color = GB.green, fontSize = 10.sp)
        }
    }
}

@Composable
private fun RatioCard(s: GoldBookState) {
    CardBox("Long / Short účty", "Podiel účtov na Bybite v nákupe a predaji · 24 h po hodinách") {
        val r = s.ratios
        if (r.isEmpty()) { Text("Pre tento kontrakt Bybit pomer nezverejňuje alebo sa ešte načítava.", color = GB.dim, fontSize = 13.sp); return@CardBox }
        val cur = r.first()
        SplitBar(cur.buyRatio * 100, height = 26.dp, leftLabel = "Long ${fmtPct(cur.buyRatio * 100, 1)}", rightLabel = "Short ${fmtPct(cur.sellRatio * 100, 1)}")
        if (r.size > 2) {
            Spacer(Modifier.height(8.dp))
            LineChart(r.reversed().map { it.buyRatio * 100 }, Modifier.fillMaxWidth().height(80.dp), mid = 50.0)
        }
    }
}

@Composable
private fun StatsCard(s: GoldBookState) {
    val t = s.ticker
    CardBox("Kontrakt") {
        if (t == null) { Placeholder(); return@CardBox }
        val oiCh = Analyzer.oiChangePct(s.oi)
        StatRow("Funding (8 h)", fmtSigned(t.fundingRate, 4) + " %", if (t.fundingRate >= 0) GB.green else GB.red)
        StatRow("Open interest", "${fmtBig(t.openInterest)} (${fmtBig(t.openInterestValue)} USDT)")
        if (oiCh != null) StatRow("OI zmena 24 h", fmtSigned(oiCh, 1) + " %", if (oiCh >= 0) GB.green else GB.red)
        StatRow("Obrat 24 h", fmtBig(t.turnover24h) + " USDT")
        StatRow("Max / Min 24 h", "${fmt(t.high24h)} / ${fmt(t.low24h)}")
        if (s.oi.size > 2) {
            Spacer(Modifier.height(6.dp))
            Text("Open interest 24 h", color = GB.dim, fontSize = 11.sp)
            LineChart(s.oi.reversed().map { it.oi }, Modifier.fillMaxWidth().height(70.dp), color = GB.gold)
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, color: Color = GB.text) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = GB.dim, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        Text(value, color = color, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun LadderCard(s: GoldBookState, rows: Int) {
    val book = s.book
    CardBox("Hĺbka trhu", "Najbližšie cenové úrovne · dĺžka pruhu = množstvo") {
        if (book == null) { Placeholder(); return@CardBox }
        val asks = book.asks.take(rows)
        val bids = book.bids.take(rows)
        val maxSize = (asks + bids).maxOfOrNull { it.size }?.takeIf { it > 0 } ?: 1.0
        var cumA = 0.0
        val askCum = asks.map { cumA += it.size; cumA }
        var cumB = 0.0
        val bidCum = bids.map { cumB += it.size; cumB }
        Row {
            Text("Cena", color = GB.dim, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Text("Množstvo", color = GB.dim, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("Súčet", color = GB.dim, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(4.dp))
        for (i in asks.indices.reversed()) LadderRow(asks[i], askCum[i], maxSize, GB.red)
        Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text("${fmt(book.mid)}   spread ${fmt(book.bestAsk - book.bestBid)}", color = GB.gold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
        }
        for (i in bids.indices) LadderRow(bids[i], bidCum[i], maxSize, GB.green)
    }
}

@Composable
private fun LadderRow(l: Level, cum: Double, maxSize: Double, color: Color) {
    Box(Modifier.fillMaxWidth().height(20.dp)) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((l.size / maxSize).toFloat().coerceIn(0.01f, 1f)).background(color.copy(alpha = 0.22f)))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(fmt(l.price), color = color, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
            Text(fmt(l.size, 2), color = GB.text, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text(fmt(cum, 1), color = GB.dim, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun ZonesCard(s: GoldBookState) {
    val book = s.book
    CardBox("Najväčšie zóny objednávok", "Čakajúce príkazy sčítané po cenových pásmach") {
        if (book == null) { Placeholder(); return@CardBox }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Šírka pásma", color = GB.dim, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            listOf(1.0, 5.0, 10.0, 25.0).forEach { w ->
                Pill("${w.toInt()} $", selected = s.zoneWidth == w, small = true) { s.zoneWidth = w }
                Spacer(Modifier.width(4.dp))
            }
        }
        Spacer(Modifier.height(8.dp))
        val view = Analyzer.zones(book, s.zoneWidth)
        val maxT = view.zones.maxOfOrNull { it.total }?.takeIf { it > 0 } ?: 1.0
        val mid = book.mid
        view.zones.forEach { z ->
            val above = z.from >= mid
            val col = when { z.to <= mid -> GB.green; above -> GB.red; else -> GB.gold }
            Column(Modifier.padding(vertical = 3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${fmt(z.from, 0)} – ${fmt(z.to, 0)}", color = col, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    Text(fmt(z.total, 2), color = GB.text, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x14FFFFFF))) {
                    Row(Modifier.fillMaxHeight().fillMaxWidth((z.total / maxT).toFloat().coerceIn(0.01f, 1f))) {
                        if (z.bid > 0) Box(Modifier.fillMaxHeight().weight(z.bid.toFloat()).background(GB.green))
                        if (z.ask > 0) Box(Modifier.fillMaxHeight().weight(z.ask.toFloat()).background(GB.red))
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Zelená = nákupné príkazy (pod cenou), červená = predajné (nad cenou).", color = GB.dim, fontSize = 11.sp)
        Text("Bybit posiela len 500 úrovní na stranu: teraz vidno ${fmt(view.lo, 2)} – ${fmt(view.hi, 2)}. Príkazy ďalej od ceny cez API vidieť nie sú.", color = GB.dim, fontSize = 11.sp)
    }
}

@Composable
private fun WallsCard(s: GoldBookState) {
    val book = s.book
    CardBox("Najväčšie príkazy (steny)", "Veľké objednávky v celej knihe – často fungujú ako podpora / odpor") {
        if (book == null) { Placeholder(); return@CardBox }
        val (bids, asks) = Analyzer.walls(book)
        Text("Predaj (odpor)", color = GB.red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        asks.reversed().forEach { WallRow(it) }
        Spacer(Modifier.height(8.dp))
        Text("Nákup (podpora)", color = GB.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        bids.forEach { WallRow(it) }
        Spacer(Modifier.height(6.dp))
        Text("Pozor: veľké príkazy môžu byť aj falošné a rýchlo zmiznúť (spoofing).", color = GB.dim, fontSize = 11.sp)
    }
}

@Composable
private fun WallRow(w: Wall) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(fmt(w.price), color = if (w.isBid) GB.green else GB.red, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
        Text(fmt(w.size, 2), color = GB.text, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        Text(fmtSigned(w.distPct, 2) + " %", color = GB.dim, fontSize = 13.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
    }
}

// ---------------------------------------------------------------- chart

@Composable
private fun LineChart(values: List<Double>, modifier: Modifier, color: Color? = null, symmetric: Boolean = false, mid: Double? = null) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val lo: Double; val hi: Double
        if (symmetric) {
            val m = max(10.0, values.maxOf { abs(it) }); lo = -m; hi = m
        } else {
            val mn = values.min(); val mx = values.max()
            val pad = max((mx - mn) * 0.1, 1e-9)
            lo = minOf(mn - pad, mid ?: mn - pad); hi = maxOf(mx + pad, mid ?: mx + pad)
        }
        fun y(v: Double) = (size.height * (1 - (v - lo) / (hi - lo))).toFloat()
        val zero = if (symmetric) 0.0 else mid
        if (zero != null) drawLine(Color(0x44FFFFFF), Offset(0f, y(zero)), Offset(size.width, y(zero)), 1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        val step = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v -> if (i == 0) path.moveTo(0f, y(v)) else path.lineTo(i * step, y(v)) }
        val lineCol = color ?: if (values.last() >= (zero ?: values.first())) GB.green else GB.red
        drawPath(path, lineCol, style = Stroke(width = 2.5f))
        drawCircle(lineCol, 4f, Offset(size.width, y(values.last())))
    }
}
