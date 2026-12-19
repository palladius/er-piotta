package org.carlessos.erpiotta.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.carlessos.erpiotta.data.KidFilter
import org.carlessos.erpiotta.data.PiotaItem
import org.carlessos.erpiotta.data.PreviewFixtures
import org.carlessos.erpiotta.ui.theme.ErPiottaTheme
import org.carlessos.erpiotta.ui.theme.PiotaColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val AppleRed = Color(0xFFFF3B30)
private val AppleAleBlue = Color(0xFF2563EB)
private val AppleSebGreen = Color(0xFF10B981)
private val AppleBothViolet = Color(0xFF7C3AED)

private val MONTHS_IT = listOf(
    "Gennaio", "Febbraio", "Marzo", "Aprile", "Maggio", "Giugno",
    "Luglio", "Agosto", "Settembre", "Ottobre", "Novembre", "Dicembre",
)
private val WDS_SHORT = listOf("Lun", "Mar", "Mer", "Gio", "Ven", "Sab", "Dom")
private val WDS_LETTER = listOf("L", "M", "M", "G", "V", "S", "D")
private val WDS_FULL = listOf("Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica")

private fun isCalendarTest(title: String): Boolean {
    val l = title.lowercase()
    return listOf("test", "sats", "lzk", "verifica", "assessment", "compito in classe").any { l.contains(it) }
}

private fun accentColorForEvent(ev: PiotaItem): Color = when {
    isCalendarTest(ev.cleanTitle) -> AppleRed
    ev.kidCode == "Ale" -> AppleAleBlue
    ev.kidCode == "Seb" -> AppleSebGreen
    else -> AppleBothViolet
}

@Composable
fun WeeklyCalendarScreen(
    items: List<PiotaItem>,
    kidFilter: KidFilter,
    onKidFilterChange: (KidFilter) -> Unit,
    onOpenItem: (PiotaItem) -> Unit,
    referenceToday: LocalDate = LocalDate.now(),
) {
    // 0 = Settimana (DEFAULT), 1 = Mese
    var viewMode by remember { mutableIntStateOf(0) }
    var weekOffset by remember { mutableIntStateOf(0) }
    var monthOffset by remember { mutableIntStateOf(0) }
    var selectedDate by remember { mutableStateOf(referenceToday) }
    var showAiLayer by remember { mutableStateOf(true) }

    val filteredEvents = remember(items, kidFilter, showAiLayer) {
        items.filter { ev ->
            ev.type == "event" &&
                !ev.isArchived &&
                (showAiLayer || !ev.isAiLayer) &&
                when (kidFilter) {
                    KidFilter.ALL -> true
                    KidFilter.ALE -> ev.kidCode == "Ale" || ev.kidCode == "A+S"
                    KidFilter.SEB -> ev.kidCode == "Seb" || ev.kidCode == "A+S"
                }
        }
    }
    val eventsByDate = remember(filteredEvents) {
        filteredEvents.groupBy { it.primaryDate }
    }

    // On Sat/Sun, if this weekend has no remaining events, weekOffset=0 targets NEXT Monday automatically!
    val thisMonday = remember(referenceToday) {
        referenceToday.minusDays((referenceToday.dayOfWeek.value - 1).toLong())
    }
    val remainingWeekendHasEvents = remember(referenceToday, thisMonday, eventsByDate) {
        val sat = thisMonday.plusDays(5)
        val sun = thisMonday.plusDays(6)
        when (referenceToday.dayOfWeek) {
            DayOfWeek.SATURDAY -> !eventsByDate[sat.toString()].isNullOrEmpty() || !eventsByDate[sun.toString()].isNullOrEmpty()
            DayOfWeek.SUNDAY -> !eventsByDate[sun.toString()].isNullOrEmpty()
            else -> false
        }
    }
    val baseMonday = remember(referenceToday, thisMonday, remainingWeekendHasEvents, weekOffset) {
        val anchorMonday = if (
            (referenceToday.dayOfWeek == DayOfWeek.SATURDAY || referenceToday.dayOfWeek == DayOfWeek.SUNDAY) &&
            !remainingWeekendHasEvents
        ) {
            thisMonday.plusDays(7)
        } else {
            thisMonday
        }
        anchorMonday.plusDays(weekOffset * 7L)
    }
    val weekFullDays = remember(baseMonday) { (0L..6L).map { baseMonday.plusDays(it) } }
    val weekHasWeekendEvents = remember(weekFullDays, eventsByDate) {
        val sat = weekFullDays[5].toString()
        val sun = weekFullDays[6].toString()
        !eventsByDate[sat].isNullOrEmpty() || !eventsByDate[sun].isNullOrEmpty()
    }
    val visibleWeekDays = if (weekHasWeekendEvents) weekFullDays else weekFullDays.take(5)

    // Current visible YearMonth
    val activeMonth = remember(referenceToday, monthOffset) {
        YearMonth.from(referenceToday).plusMonths(monthOffset.toLong())
    }
    val monthHasWeekendEvents = remember(activeMonth, eventsByDate) {
        (1..activeMonth.lengthOfMonth()).any { dom ->
            val d = activeMonth.atDay(dom)
            (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) &&
                !eventsByDate[d.toString()].isNullOrEmpty()
        }
    }

    val headerDate = if (viewMode == 0) baseMonday.plusDays(2) else activeMonth.atDay(1)
    val monthHeaderText = "${MONTHS_IT[headerDate.monthValue - 1]} ${headerDate.year}"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Apple-style Bold Month Header + Oggi pill + prev/next arrows
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = monthHeaderText,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PiotaColors.Ink,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, PiotaColors.Border),
                        modifier = Modifier.clickable {
                            if (viewMode == 0) weekOffset-- else monthOffset--
                        },
                    ) {
                        Text(
                            text = "‹",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleRed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                    Surface(
                        color = Color(0xFFFFF1F2),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier.clickable {
                            weekOffset = 0
                            monthOffset = 0
                            selectedDate = referenceToday
                        },
                    ) {
                        Text(
                            text = "Oggi · ${referenceToday.dayOfMonth}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleRed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, PiotaColors.Border),
                        modifier = Modifier.clickable {
                            if (viewMode == 0) weekOffset++ else monthOffset++
                        },
                    ) {
                        Text(
                            text = "›",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppleRed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // Kid filter pills + Settimana | Mese Apple segmented toggle
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                listOf(
                    KidFilter.ALL to "Tutti",
                    KidFilter.ALE to "Ale",
                    KidFilter.SEB to "Seby",
                ).forEach { (kf, lbl) ->
                    val active = kidFilter == kf
                    val bg = when {
                        active -> PiotaColors.Ink
                        kf == KidFilter.ALE -> PiotaColors.AleBg
                        kf == KidFilter.SEB -> PiotaColors.SebBg
                        else -> Color.White
                    }
                    val fg = when {
                        active -> Color.White
                        kf == KidFilter.ALE -> PiotaColors.AleInk
                        kf == KidFilter.SEB -> PiotaColors.SebInk
                        else -> PiotaColors.Muted
                    }
                    Surface(
                        color = bg,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, if (active) PiotaColors.Ink else PiotaColors.Border),
                        modifier = Modifier.clickable { onKidFilterChange(kf) },
                    ) {
                        Text(
                            text = lbl,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = fg,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                // Settimana | Mese segmented toggle
                Surface(
                    color = Color(0xFFE2E8F0),
                    shape = RoundedCornerShape(9.dp),
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        listOf("Settimana", "Mese").forEachIndexed { idx, lbl ->
                            val on = viewMode == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (on) Color.White else Color.Transparent)
                                    .clickable { viewMode = idx }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = lbl,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (on) PiotaColors.Ink else PiotaColors.Muted,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (viewMode == 0) {
            // === VIEW 0: APPLE WEEK STRIP (Adaptive 5 cols Lun–Ven OR 7 cols Lun–Dom!) ===
            item {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, PiotaColors.Border),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            visibleWeekDays.forEach { d ->
                                val iso = d.toString()
                                val dayEvs = eventsByDate[iso].orEmpty()
                                val isToday = d == referenceToday
                                val isSel = d == selectedDate
                                val isWknd = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedDate = d }
                                        .padding(vertical = 2.dp),
                                ) {
                                    Text(
                                        text = WDS_SHORT[d.dayOfWeek.value - 1].uppercase(),
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isToday -> AppleRed
                                            isWknd -> AppleBothViolet
                                            else -> PiotaColors.Muted
                                        },
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isToday -> AppleRed
                                                    isSel -> PiotaColors.Ink
                                                    else -> Color.Transparent
                                                }
                                            ),
                                    ) {
                                        Text(
                                            text = d.dayOfMonth.toString(),
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isToday || isSel) Color.White else PiotaColors.Ink,
                                        )
                                    }
                                    EventDotRow(dayEvs)
                                }
                            }
                        }
                        if (!weekHasWeekendEvents) {
                            Text(
                                text = "Vista 5 giorni (weekend libero) · AI layer ${if (showAiLayer) "ON" else "OFF"}",
                                fontSize = 10.sp,
                                color = PiotaColors.Muted,
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(top = 6.dp)
                                    .clickable { showAiLayer = !showAiLayer },
                            )
                        }
                    }
                }
            }

            // Week agenda sections (each day with events in this week, starting from selected or today)
            val daysWithEvents = visibleWeekDays.filter { !eventsByDate[it.toString()].isNullOrEmpty() }
            if (daysWithEvents.isEmpty()) {
                item {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PiotaColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Nessun evento in questa settimana 🎉",
                            fontSize = 13.5.sp,
                            color = PiotaColors.Muted,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            } else {
                daysWithEvents.forEach { d ->
                    val dayEvs = eventsByDate[d.toString()].orEmpty()
                    val isToday = d == referenceToday
                    item(key = "hdr_$d") {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                        ) {
                            Text(
                                text = (if (isToday) "OGGI · " else "") +
                                    "${WDS_FULL[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${MONTHS_IT[d.monthValue - 1].take(3)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isToday) AppleRed else PiotaColors.Muted,
                            )
                            Text(
                                text = "${dayEvs.size} ${if (dayEvs.size == 1) "evento" else "eventi"}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PiotaColors.Muted,
                            )
                        }
                    }
                    items(dayEvs, key = { "w_${d}_${it.id}" }) { ev ->
                        AppleAgendaCard(ev = ev, onClick = { onOpenItem(ev) })
                    }
                }
            }
        } else {
            // === VIEW 1: APPLE FULL MONTH GRID (Adaptive 5 cols L–V OR 7 cols L–D!) + SPLIT DAY SHEET ===
            item {
                AppleMonthGridCard(
                    month = activeMonth,
                    today = referenceToday,
                    selectedDate = selectedDate,
                    showWeekends = monthHasWeekendEvents,
                    eventsByDate = eventsByDate,
                    onSelectDate = { selectedDate = it },
                )
            }

            // Selected Day Split Sheet
            val selEvs = eventsByDate[selectedDate.toString()].orEmpty()
            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                ) {
                    Text(
                        text = "${WDS_FULL[selectedDate.dayOfWeek.value - 1]} ${selectedDate.dayOfMonth} ${MONTHS_IT[selectedDate.monthValue - 1]}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PiotaColors.Ink,
                    )
                    Text(
                        text = "${selEvs.size} ${if (selEvs.size == 1) "evento" else "eventi"}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppleRed,
                    )
                }
            }
            if (selEvs.isEmpty()) {
                item {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PiotaColors.Border),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Nessun evento per questo giorno.",
                            fontSize = 13.sp,
                            color = PiotaColors.Muted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(selEvs, key = { "m_${selectedDate}_${it.id}" }) { ev ->
                    AppleAgendaCard(ev = ev, onClick = { onOpenItem(ev) })
                }
            }
        }
    }
}

@Composable
private fun AppleMonthGridCard(
    month: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    showWeekends: Boolean,
    eventsByDate: Map<String, List<PiotaItem>>,
    onSelectDate: (LocalDate) -> Unit,
) {
    val cols = if (showWeekends) 7 else 5
    val firstDay = month.atDay(1)
    val startMonday = firstDay.minusDays((firstDay.dayOfWeek.value - 1).toLong())
    val lastDay = month.atEndOfMonth()

    val weeks = remember(month, showWeekends) {
        val rows = mutableListOf<List<LocalDate>>()
        var cur = startMonday
        while (!cur.isAfter(lastDay)) {
            val weekDays = (0L until cols.toLong()).map { cur.plusDays(it) }
            if (weekDays.any { it.month == month.month }) {
                rows.add(weekDays)
            }
            cur = cur.plusDays(7)
        }
        rows
    }

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, PiotaColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Weekday header row
            Row(modifier = Modifier.fillMaxWidth()) {
                (0 until cols).forEach { idx ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f)) {
                        Text(
                            text = WDS_LETTER[idx],
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx >= 5) AppleBothViolet else PiotaColors.Muted,
                        )
                    }
                }
            }

            // Month week rows
            weeks.forEach { weekDays ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekDays.forEach { d ->
                        val inMonth = d.month == month.month
                        val isToday = d == today
                        val isSel = d == selectedDate
                        val dayEvs = if (inMonth) eventsByDate[d.toString()].orEmpty() else emptyList()
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = inMonth) { onSelectDate(d) }
                                .padding(vertical = 2.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isToday -> AppleRed
                                            isSel -> PiotaColors.Ink
                                            else -> Color.Transparent
                                        }
                                    ),
                            ) {
                                Text(
                                    text = d.dayOfMonth.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = if (isToday || isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = when {
                                        isToday || isSel -> Color.White
                                        !inMonth -> Color(0xFFCBD5E1)
                                        else -> PiotaColors.Ink
                                    },
                                )
                            }
                            EventDotRow(dayEvs)
                        }
                    }
                }
            }

            // Compact color legend + adaptive mode hint
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            ) {
                LegendChip(AppleAleBlue, "Ale")
                LegendChip(AppleSebGreen, "Seby")
                LegendChip(AppleBothViolet, "A+S")
                LegendChip(AppleRed, "Verifica")
                Text(
                    text = if (showWeekends) "· 7g" else "· 5g",
                    fontSize = 10.sp,
                    color = PiotaColors.Muted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
        Text(text = label, fontSize = 10.sp, color = PiotaColors.Muted, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EventDotRow(events: List<PiotaItem>) {
    val dotColors = events.map { accentColorForEvent(it) }.distinct().take(3)
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(6.dp),
    ) {
        dotColors.forEach { c ->
            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(c))
        }
    }
}

@Composable
private fun AppleAgendaCard(
    ev: PiotaItem,
    onClick: () -> Unit,
) {
    val barColor = accentColorForEvent(ev)
    val timeLabel = remember(ev.timestampYmdHm) {
        val parts = ev.timestampYmdHm.split(" ")
        if (parts.size >= 2 && parts[1].contains(":")) parts[1] else "Giorno"
    }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(13.dp),
        border = BorderStroke(1.dp, PiotaColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(99.dp))
                    .background(barColor),
            )
            Column(
                modifier = Modifier.width(44.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = timeLabel,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PiotaColors.Muted,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = ev.cleanTitle,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = PiotaColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KidChip(ev.kidCode, showAvatar = false)
                    Text(
                        text = ev.provenanceDetail,
                        fontSize = 11.sp,
                        color = PiotaColors.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 760)
@Composable
fun WeeklyCalendarPreview() {
    ErPiottaTheme {
        Surface(color = PiotaColors.Canvas) {
            WeeklyCalendarScreen(
                items = PreviewFixtures.sampleItems,
                kidFilter = KidFilter.ALL,
                onKidFilterChange = {},
                onOpenItem = {},
            )
        }
    }
}
