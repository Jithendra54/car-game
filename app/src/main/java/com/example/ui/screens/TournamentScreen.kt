package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentTop3
import com.example.ui.theme.CarbonBorder
import com.example.ui.theme.CarbonElevated
import com.example.ui.theme.CarbonPanel
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianAsphalt
import com.example.ui.theme.TitaniumWhite
import com.example.viewmodel.UiState

@Composable
fun TournamentScreen(
    monthKey: String,
    currentUserId: String,
    leaderboardState: UiState<List<TournamentEntry>>,
    top3State: UiState<TournamentTop3?>,
    onLaunchTournamentRace: () -> Unit,
    onOpenVipPaddock: () -> Unit
) {
    val top3 = (top3State as? UiState.Success)?.data
    val myVipRank = top3?.rankOf(currentUserId)

    @Composable
    fun HeroBannerCard(compact: Boolean) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(ChampionshipGold, HyperMagenta)),
                    RoundedCornerShape(20.dp)
                )
        ) {
            Column(modifier = Modifier.padding(if (compact) 14.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = ChampionshipGold.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            text = "SEASON $monthKey",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChampionshipGold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (myVipRank != null) {
                        Surface(color = NeonEmerald.copy(alpha = 0.2f), shape = RoundedCornerShape(8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.LockOpen, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(14.dp))
                                Text("VIP #$myVipRank UNLOCKED", style = MaterialTheme.typography.labelSmall, color = NeonEmerald)
                            }
                        }
                    }
                }

                Text(
                    "MONTHLY APEX TOURNAMENT",
                    style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    color = TitaniumWhite
                )
                Text(
                    "Circuit: Neon Alley Circuit (2 Laps). Finish in the Monthly Top 3 to unlock the VIP Lounge and direct messaging with the Tournament Host!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onLaunchTournamentRace,
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ObsidianAsphalt),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("start_tournament_race_button")
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("SET TIME", fontWeight = FontWeight.Bold)
                    }
                    if (myVipRank != null) {
                        Button(
                            onClick = onOpenVipPaddock,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("open_vip_from_tournament_button")
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("VIP CHAT", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun Top3PodiumSection() {
        if (top3 != null && top3.top1Uid.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CURRENT TOP-3 VIP PODIUM", style = MaterialTheme.typography.labelLarge, color = ChampionshipGold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PodiumSlotCard(1, top3.top1Name, top3.top1TimeMs, ChampionshipGold, Modifier.weight(1f))
                    PodiumSlotCard(2, top3.top2Name, top3.top2TimeMs, Color(0xFFD0D7E6), Modifier.weight(1f))
                    PodiumSlotCard(3, top3.top3Name, top3.top3TimeMs, Color(0xFFE08D55), Modifier.weight(1f))
                }
            }
        }
    }

    fun LazyListScope.standingsItems() {
        item {
            Text("GLOBAL STANDINGS", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        }

        when (leaderboardState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }
            is UiState.Error -> {
                item { Text(leaderboardState.message, color = MaterialTheme.colorScheme.error) }
            }
            is UiState.Success -> {
                val entries = leaderboardState.data
                if (entries.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(40.dp))
                                Text("Claim the #1 Spot!", style = MaterialTheme.typography.titleLarge, color = TitaniumWhite)
                                Text(
                                    "No times recorded yet for $monthKey. Complete a run to claim #1 and unlock VIP host messaging!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(entries, key = { _, e -> e.userId }) { index, entry ->
                        val rank = index + 1
                        val isMe = entry.userId == currentUserId
                        val isVip = rank <= 3
                        val rankColor = when (rank) {
                            1 -> ChampionshipGold
                            2 -> Color(0xFFD0D7E6)
                            3 -> Color(0xFFE08D55)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMe) CarbonElevated else CarbonPanel
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    if (isMe) 1.5.dp else 1.dp,
                                    if (isMe) ElectricCyan else if (isVip) rankColor.copy(alpha = 0.45f) else CarbonBorder,
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(rankColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("#$rank", style = MaterialTheme.typography.labelLarge, color = rankColor)
                                    }
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = entry.racerName + if (isMe) " (YOU)" else "",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TitaniumWhite
                                            )
                                            if (isVip) {
                                                Text("VIP", style = MaterialTheme.typography.labelSmall, color = ChampionshipGold)
                                            }
                                        }
                                        Text(
                                            text = "${entry.carName} • PR ${entry.carPr}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = formatRaceTime(entry.bestTimeMs),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (isVip) rankColor else ElectricCyan
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight || maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroBannerCard(compact = true)
                    Top3PodiumSection()
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    standingsItems()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item { HeroBannerCard(compact = false) }
                if (top3 != null && top3.top1Uid.isNotBlank()) {
                    item { Top3PodiumSection() }
                }
                standingsItems()
            }
        }
    }
}

@Composable
private fun PodiumSlotCard(
    rank: Int,
    name: String,
    timeMs: Long,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CarbonPanel),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("#$rank VIP", style = MaterialTheme.typography.labelLarge, color = accent)
            Text(
                text = name.ifBlank { "Open Slot" },
                style = MaterialTheme.typography.bodyMedium,
                color = TitaniumWhite,
                maxLines = 1
            )
            Text(
                text = if (timeMs > 0L) formatRaceTime(timeMs) else "--:--.--",
                style = MaterialTheme.typography.labelSmall,
                color = if (timeMs > 0L) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
