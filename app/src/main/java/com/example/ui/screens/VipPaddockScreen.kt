package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HostConfig
import com.example.data.model.TournamentEntry
import com.example.data.model.TournamentTop3
import com.example.data.model.UserProfile
import com.example.data.model.VipDirectMessage
import com.example.data.model.VipLoungeMessage
import com.example.data.model.VipThread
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
fun VipPaddockScreen(
    monthKey: String,
    currentUserId: String,
    isHostUser: Boolean,
    profile: UserProfile?,
    top3State: UiState<TournamentTop3?>,
    leaderboardState: UiState<List<TournamentEntry>>,
    hostThreadsState: UiState<List<VipThread>>,
    activeThreadPlayerId: String,
    directMessagesState: UiState<List<VipDirectMessage>>,
    loungeMessagesState: UiState<List<VipLoungeMessage>>,
    onSelectVipThread: (String) -> Unit,
    onSendDirectMessage: (targetPlayerId: String, targetPlayerName: String, vipRank: Int, body: String, onSent: () -> Unit) -> Unit,
    onSendLoungeMessage: (body: String, onSent: () -> Unit) -> Unit,
    onGoToTournament: () -> Unit
) {
    val top3 = (top3State as? UiState.Success)?.data
    val myVipRank = top3?.rankOf(currentUserId)
    val isUnlocked = isHostUser || (myVipRank != null)

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Message Host / Host Inbox, 1 = Top-3 VIP Lounge
    var draftMessage by remember { mutableStateOf("") }

    val hostThreads = (hostThreadsState as? UiState.Success)?.data.orEmpty()
    LaunchedEffect(isHostUser, hostThreads) {
        if (isHostUser && hostThreads.isNotEmpty() && hostThreads.none { it.playerId == activeThreadPlayerId }) {
            onSelectVipThread(hostThreads.first().playerId)
        }
    }

    @Composable
    fun VipBanner(compact: Boolean) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 114.dp else 132.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(ChampionshipGold, ElectricCyan)),
                    RoundedCornerShape(18.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_vip_paddock_1797190031705),
                contentDescription = stringResource(R.string.cd_vip_paddock_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, ObsidianAsphalt.copy(alpha = 0.92f))))
            )
            Column(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                Text(
                    text = if (isHostUser) "TOURNAMENT HOST INBOX" else if (myVipRank != null) "VIP #$myVipRank PADDOCK UNLOCKED" else "VIP PADDOCK (TOP 3 ONLY)",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampionshipGold
                )
                Text(
                    text = if (isHostUser) "Direct line with monthly Top-3 champions" else "Direct messaging with host (${HostConfig.HOST_EMAIL}) & Top-3 Lounge",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TitaniumWhite,
                    maxLines = 2
                )
            }
        }
    }

    @Composable
    fun LockedQualificationCard() {
        val entries = (leaderboardState as? UiState.Success)?.data.orEmpty()
        val myIndex = entries.indexOfFirst { it.userId == currentUserId }
        val myRankText = if (myIndex >= 0) "#${myIndex + 1}" else "Unranked"
        val thirdPlaceTime = entries.getOrNull(2)?.bestTimeMs

        Card(
            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = "VIP locked", tint = ChampionshipGold, modifier = Modifier.size(40.dp))
                Text("TOP 3 MONTHLY FINISH REQUIRED", style = MaterialTheme.typography.titleLarge, color = TitaniumWhite)
                Text(
                    text = "Your $monthKey Standing: $myRankText" +
                        if (thirdPlaceTime != null) " • #3 Target: ${formatRaceTime(thirdPlaceTime)}" else "",
                    style = MaterialTheme.typography.titleMedium,
                    color = ElectricCyan
                )
                Text(
                    text = "Break into the Monthly Tournament Top 3 to unlock direct messaging with the host and enter the exclusive Top-3 VIP Lounge.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onGoToTournament,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ObsidianAsphalt),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("vip_qualify_button")
                ) {
                    Icon(Icons.Filled.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("QUALIFY IN TOURNAMENT", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    @Composable
    fun VipTabBar() {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CarbonPanel,
            contentColor = ChampionshipGold,
            modifier = Modifier.clip(RoundedCornerShape(14.dp))
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(if (isHostUser) "INBOX" else "HOST DM", maxLines = 1) },
                icon = { Icon(Icons.Filled.MarkEmailRead, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("LOUNGE", maxLines = 1) },
                icon = { Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
    }

    @Composable
    fun DirectChatContent(feedModifier: Modifier) {
        Box(modifier = feedModifier.fillMaxWidth()) {
            when (directMessagesState) {
                is UiState.Loading -> CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Text(directMessagesState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    val msgs = directMessagesState.data
                    if (msgs.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(36.dp))
                            Text(
                                text = if (isHostUser) "Select a Top-3 VIP thread to reply." else "Congratulations on Top $myVipRank! Send a direct VIP message to the Tournament Host below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(msgs, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                ChatBubble(
                                    senderName = msg.senderName,
                                    roleBadge = if (msg.senderRole == "host") "HOST" else "VIP",
                                    body = msg.body,
                                    isMine = isMine,
                                    accent = if (msg.senderRole == "host") ChampionshipGold else ElectricCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        val targetThread = hostThreads.firstOrNull { it.playerId == activeThreadPlayerId }
        val canComposeDm = !isHostUser || targetThread != null
        if (canComposeDm) {
            MessageComposer(
                value = draftMessage,
                placeholder = if (isHostUser) "Reply to ${targetThread?.playerName ?: "VIP"}..." else "Message Tournament Host...",
                onValueChange = { if (it.length <= 500) draftMessage = it },
                onSend = {
                    val targetId = if (isHostUser) targetThread?.playerId.orEmpty() else currentUserId
                    val targetName = if (isHostUser) targetThread?.playerName.orEmpty() else (profile?.racerName ?: "VIP Racer")
                    val rank = if (isHostUser) (targetThread?.rank?.toInt() ?: 1) else (myVipRank ?: 1)
                    if (targetId.isNotBlank() && draftMessage.isNotBlank()) {
                        onSendDirectMessage(targetId, targetName, rank, draftMessage) {
                            draftMessage = ""
                        }
                    }
                }
            )
        }
    }

    @Composable
    fun LoungeChatContent(feedModifier: Modifier) {
        Box(modifier = feedModifier.fillMaxWidth()) {
            when (loungeMessagesState) {
                is UiState.Loading -> CircularProgressIndicator(color = ElectricCyan, modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Text(loungeMessagesState.message, color = MaterialTheme.colorScheme.error)
                is UiState.Success -> {
                    val msgs = loungeMessagesState.data
                    if (msgs.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Forum, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                            Text(
                                text = "Welcome to the $monthKey Top-3 VIP Lounge! Chat with fellow podium leaders and the Host.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(msgs, key = { it.id }) { msg ->
                                val isMine = msg.senderId == currentUserId
                                val badge = if (msg.senderRole == "host") "HOST" else "VIP #${msg.vipRank}"
                                ChatBubble(
                                    senderName = msg.senderName,
                                    roleBadge = badge,
                                    body = msg.body,
                                    isMine = isMine,
                                    accent = if (msg.senderRole == "host") ChampionshipGold else HyperMagenta
                                )
                            }
                        }
                    }
                }
            }
        }

        MessageComposer(
            value = draftMessage,
            placeholder = "Message Top-3 VIP Lounge...",
            onValueChange = { if (it.length <= 500) draftMessage = it },
            onSend = {
                if (draftMessage.isNotBlank()) {
                    onSendLoungeMessage(draftMessage) { draftMessage = "" }
                }
            }
        )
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
                        .weight(0.38f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VipBanner(compact = true)
                    if (isUnlocked) {
                        VipTabBar()
                        if (selectedTab == 0 && isHostUser) {
                            if (hostThreads.isEmpty()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                                ) {
                                    Text(
                                        text = "No Top-3 VIP players have messaged you yet this season.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    hostThreads.forEach { thread ->
                                        FilterChip(
                                            selected = activeThreadPlayerId == thread.playerId,
                                            onClick = { onSelectVipThread(thread.playerId) },
                                            label = { Text("#${thread.rank} ${thread.playerName}") },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        } else {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (selectedTab == 0) "DIRECT HOST CHANNEL" else "TOP-3 VIP LOUNGE",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampionshipGold
                                    )
                                    Text(
                                        text = if (selectedTab == 0) "Private encrypted channel with the monthly Apex Tournament Host." else "Group paddock feed shared by Top-3 seasonal podium holders.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isUnlocked) {
                        Box(
                            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                            contentAlignment = Alignment.Center
                        ) {
                            LockedQualificationCard()
                        }
                    } else if (selectedTab == 0) {
                        DirectChatContent(feedModifier = Modifier.weight(1f))
                    } else {
                        LoungeChatContent(feedModifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VipBanner(compact = false)

                if (!isUnlocked) {
                    Box(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        LockedQualificationCard()
                    }
                } else {
                    VipTabBar()
                    if (selectedTab == 0) {
                        if (isHostUser) {
                            if (hostThreads.isEmpty()) {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                                ) {
                                    Text(
                                        text = "No Top-3 VIP players have messaged you yet this season. Messages from #1–#3 qualifiers will appear here automatically.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(hostThreads, key = { it.playerId }) { thread ->
                                        FilterChip(
                                            selected = activeThreadPlayerId == thread.playerId,
                                            onClick = { onSelectVipThread(thread.playerId) },
                                            label = { Text("#${thread.rank} ${thread.playerName}") }
                                        )
                                    }
                                }
                            }
                        }
                        DirectChatContent(feedModifier = Modifier.weight(1f))
                    } else {
                        LoungeChatContent(feedModifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    senderName: String,
    roleBadge: String,
    body: String,
    isMine: Boolean,
    accent: Color
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (isMine) ElectricCyan.copy(alpha = 0.16f) else CarbonPanel,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .border(1.dp, if (isMine) ElectricCyan.copy(alpha = 0.5f) else CarbonBorder, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(senderName, style = MaterialTheme.typography.labelLarge, color = TitaniumWhite)
                    Surface(color = accent.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = roleBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(body, style = MaterialTheme.typography.bodyLarge, color = TitaniumWhite)
            }
        }
    }
}

@Composable
private fun MessageComposer(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            maxLines = 3,
            modifier = Modifier.weight(1f).testTag("vip_message_input")
        )
        IconButton(
            onClick = onSend,
            enabled = value.isNotBlank(),
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (value.isNotBlank()) ChampionshipGold else CarbonElevated)
                .testTag("vip_send_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send VIP message",
                tint = if (value.isNotBlank()) ObsidianAsphalt else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
