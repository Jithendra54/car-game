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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MultiplayerRace
import com.example.data.model.RaceTelemetry
import com.example.data.model.TrackCatalog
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
fun MultiplayerScreen(
    currentUserId: String,
    waitingRacesState: UiState<List<MultiplayerRace>>,
    myRacesState: UiState<List<MultiplayerRace>>,
    activeRace: MultiplayerRace?,
    activeRacers: List<RaceTelemetry>,
    onCreateRace: (roomName: String, trackId: String, maxPlayers: Long) -> Unit,
    onJoinRace: (MultiplayerRace) -> Unit,
    onSelectActiveRace: (String?) -> Unit,
    onStartRace: (String) -> Unit,
    onLeaveRace: (MultiplayerRace) -> Unit,
    onEnterLiveRace: (MultiplayerRace) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    // Auto-launch into 3D race when host flips status to "racing"
    LaunchedEffect(activeRace?.id, activeRace?.status) {
        if (activeRace != null && activeRace.status == "racing") {
            onEnterLiveRace(activeRace)
        }
    }

    @Composable
    fun HeaderSection(compact: Boolean) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    "MULTIPLAYER GRID",
                    style = if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineLarge,
                    color = TitaniumWhite
                )
                Text(
                    "Real-time synced rooms • Live 3D opponent positions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { showCreateDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                modifier = Modifier.height(48.dp).testTag("create_lobby_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("HOST", style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    @Composable
    fun StagingLobbyCard(race: MultiplayerRace) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, Brush.linearGradient(listOf(ElectricCyan, HyperMagenta)), RoundedCornerShape(18.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("STAGING LOBBY • ${race.status.uppercase()}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        Text(race.roomName, style = MaterialTheme.typography.titleLarge, color = TitaniumWhite, maxLines = 1)
                        Text(TrackCatalog.byId(race.trackId).name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(color = CarbonElevated, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "${race.memberUids.size}/${race.maxPlayers}",
                            style = MaterialTheme.typography.titleLarge,
                            color = ChampionshipGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                activeRacers.forEach { racer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CarbonElevated, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = racer.racerName + if (racer.userId == race.hostId) " (HOST)" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = TitaniumWhite
                        )
                        Text(
                            text = if (racer.userId == currentUserId) "YOU • READY" else "READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonEmerald
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onLeaveRace(race) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("leave_lobby_button")
                    ) {
                        Text(if (race.hostId == currentUserId && race.status == "waiting") "CLOSE ROOM" else "LEAVE")
                    }
                    if (race.hostId == currentUserId && race.status == "waiting") {
                        Button(
                            onClick = { onStartRace(race.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = HyperMagenta, contentColor = TitaniumWhite),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("start_multiplayer_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("START RACE", fontWeight = FontWeight.Bold)
                        }
                    } else if (race.status == "racing") {
                        Button(
                            onClick = { onEnterLiveRace(race) },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("ENTER GRID", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    fun LazyListScope.lobbiesAndHistorySection() {
        item {
            Text("OPEN RACE LOBBIES", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
        }

        when (waitingRacesState) {
            is UiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ElectricCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(waitingRacesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val races = waitingRacesState.data
                if (races.isEmpty()) {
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
                                Icon(Icons.Filled.Groups, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(36.dp))
                                Text("No open lobbies right now", style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
                                Text("Tap HOST to create a live multiplayer grid and invite challengers.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(races, key = { it.id }) { race ->
                        val isMember = currentUserId in race.memberUids
                        val isFull = race.memberUids.size >= race.maxPlayers
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(race.roomName, style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
                                    Text(
                                        text = "${TrackCatalog.byId(race.trackId).name} • Host: ${race.hostName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${race.memberUids.size}/${race.maxPlayers} Racers",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampionshipGold
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (isMember) onSelectActiveRace(race.id) else onJoinRace(race)
                                    },
                                    enabled = isMember || !isFull,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isMember) NeonEmerald else ElectricCyan,
                                        contentColor = ObsidianAsphalt
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("join_race_${race.id}")
                                ) {
                                    Text(if (isMember) "OPEN" else if (isFull) "FULL" else "JOIN", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        val myRaces = (myRacesState as? UiState.Success)?.data.orEmpty()
        if (myRaces.isNotEmpty()) {
            item {
                Text("YOUR RACE HISTORY & ACTIVE ROOMS", style = MaterialTheme.typography.labelLarge, color = HyperMagenta)
            }
            items(myRaces.take(5), key = { "my_${it.id}" }) { race ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(race.roomName, style = MaterialTheme.typography.titleMedium, color = TitaniumWhite)
                            Text(
                                text = "Status: ${race.status.uppercase()} • ${TrackCatalog.byId(race.trackId).name}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (race.status != "finished") {
                            TextButton(onClick = { onSelectActiveRace(race.id) }) {
                                Text("VIEW", color = ElectricCyan)
                            }
                        } else {
                            Icon(
                                Icons.Filled.Flag,
                                contentDescription = "Finished",
                                tint = if (race.winnerId == currentUserId) ChampionshipGold else MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                        .weight(0.45f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeaderSection(compact = true)
                    if (activeRace != null && activeRace.status != "finished") {
                        StagingLobbyCard(activeRace)
                    } else {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CarbonPanel),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, CarbonBorder, RoundedCornerShape(16.dp))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("GRID STAGING READY", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                                Text(
                                    "Host a private or public street lobby with up to 6 racers, or join an open grid on the right.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    lobbiesAndHistorySection()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item { HeaderSection(compact = false) }
                if (activeRace != null && activeRace.status != "finished") {
                    item { StagingLobbyCard(activeRace) }
                }
                lobbiesAndHistorySection()
            }
        }
    }

    if (showCreateDialog) {
        var roomName by remember { mutableStateOf("Neon Highway Showdown") }
        var selectedTrackId by remember { mutableStateOf(TrackCatalog.tracks.first().id) }
        var maxPlayers by remember { mutableLongStateOf(4L) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = CarbonPanel,
            modifier = Modifier.widthIn(max = 560.dp),
            title = { Text("Host Multiplayer Race", color = TitaniumWhite) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = roomName,
                        onValueChange = { if (it.length <= 40) roomName = it },
                        label = { Text("Room Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("room_name_input")
                    )
                    Text("Select Circuit", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TrackCatalog.tracks.forEach { track ->
                            FilterChip(
                                selected = selectedTrackId == track.id,
                                onClick = { selectedTrackId = track.id },
                                label = { Text("${track.name} (${track.lengthLabel})") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    Text("Grid Size", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2L, 4L, 6L).forEach { count ->
                            FilterChip(
                                selected = maxPlayers == count,
                                onClick = { maxPlayers = count },
                                label = { Text("$count Players") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRace(roomName, selectedTrackId, maxPlayers)
                        showCreateDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAsphalt),
                    modifier = Modifier.testTag("confirm_create_lobby_button")
                ) {
                    Text("CREATE LOBBY")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("CANCEL") }
            }
        )
    }
}
