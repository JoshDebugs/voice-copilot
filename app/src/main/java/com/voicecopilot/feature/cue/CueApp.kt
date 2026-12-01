package com.voicecopilot.feature.cue

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voicecopilot.domain.reasoning.Cue

@Composable
fun CueApp(viewModel: CueViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    // Real-shell back navigation (the prototype used jump-chips; we use system back).
    BackHandler(enabled = ui.screen == CueScreen.HISTORY || ui.screen == CueScreen.SETTINGS || ui.screen == CueScreen.RECAP) {
        viewModel.go(CueScreen.IDLE)
    }
    BackHandler(enabled = ui.screen == CueScreen.LIVE) { viewModel.stopSession() }

    Box(modifier = Modifier.fillMaxSize().background(CueColors.bg)) {
        // Shared ambient orb + glow behind every screen.
        ParticleOrb(energyTarget = energyFor(ui.screen), modifier = Modifier.fillMaxSize())

        when (ui.screen) {
            CueScreen.ONBOARDING -> OnboardingScreen(ui, viewModel)
            CueScreen.IDLE -> IdleScreen(viewModel)
            CueScreen.LIVE -> LiveScreen(ui, viewModel)
            CueScreen.RECAP -> RecapScreen(ui, viewModel)
            CueScreen.HISTORY -> HistoryScreen(viewModel)
            CueScreen.SETTINGS -> SettingsScreen(ui, viewModel)
        }
    }
}

// ---------------------------------------------------------------------------- Onboarding

@Composable
private fun OnboardingScreen(ui: CueUiState, vm: CueViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 26.dp, end = 26.dp, top = 40.dp, bottom = 40.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            PhoneGlyph()
            Spacer(Modifier.height(38.dp))
            Eyebrow("Set up · Step 1", color = CueColors.accent, letterSpacing = 2f)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "It listens.\nYou just talk.",
                color = CueColors.text,
                fontSize = 29.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.3).sp,
                fontFamily = CueFonts.ui,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Hold your side button at the start of any conversation. Cue follows along live and quietly tells you the one thing to say next.",
                color = CueColors.muted,
                fontSize = 15.5.sp,
                lineHeight = 23.sp,
                fontFamily = CueFonts.ui,
            )
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectChip("Side button", ui.mapTo == ButtonMap.SIDE) { vm.setMapTo(ButtonMap.SIDE) }
                SelectChip("Action button", ui.mapTo == ButtonMap.ACTION) { vm.setMapTo(ButtonMap.ACTION) }
            }
        }
        PrimaryButton("I'm ready", onClick = vm::completeOnboarding)
    }
}

// ---------------------------------------------------------------------------- Idle

@Composable
private fun IdleScreen(vm: CueViewModel) {
    val context = LocalContext.current
    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        hasMic = grants[Manifest.permission.RECORD_AUDIO] == true
        if (hasMic) vm.startSession()
    }
    // The hardware button is the production trigger (TODO binding); tapping the screen
    // is the on-screen convenience. Either way we need the mic first.
    fun begin() {
        if (hasMic) vm.startSession() else permissionLauncher.launch(micPermissions())
    }

    val tapSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(interactionSource = tapSource, indication = null) { begin() },
    ) {
        // Real-shell nav into History / Settings (prototype scaffolding chips replaced).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconGhost(Icons.Filled.History, "History") { vm.go(CueScreen.HISTORY) }
            IconGhost(Icons.Filled.Settings, "Settings") { vm.go(CueScreen.SETTINGS) }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(start = 26.dp, end = 26.dp, top = 60.dp, bottom = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(modifier = Modifier.size(90.dp), contentAlignment = Alignment.Center) {
                ExpandingRing(diameter = 62.dp, durationMs = 2600)
                ExpandingRing(diameter = 62.dp, durationMs = 2600, delayMs = 1300)
                BreathingDot(18.dp)
            }
            Spacer(Modifier.height(26.dp))
            Eyebrow("Ready to listen", color = CueColors.faint, letterSpacing = 2.5f)
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Press your side button to start. Cue listens in and tells you what to say next.",
                color = CueColors.text,
                fontSize = 22.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                fontFamily = CueFonts.ui,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        // Right-edge "hold" side-button hint.
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("hold", fontFamily = CueFonts.mono, fontSize = 9.sp, color = CueColors.faint)
            Spacer(Modifier.width(6.dp))
            PulsingDotBar()
        }
    }
}

@Composable
private fun PulsingDotBar() {
    val t = rememberInfiniteTransition(label = "hint")
    val a by t.animateFloat(0.5f, 1f, infiniteRepeatable(tween(2400, easing = EaseInOut), RepeatMode.Reverse), label = "hintA")
    Box(
        modifier = Modifier
            .width(4.dp)
            .height(56.dp)
            .clip(RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp))
            .alpha(a)
            .background(CueColors.accent),
    )
}

@Composable
private fun IconGhost(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = desc, tint = CueColors.faint, modifier = Modifier.size(22.dp))
    }
}

// ---------------------------------------------------------------------------- Live

@Composable
private fun LiveScreen(ui: CueUiState, vm: CueViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 26.dp, end = 26.dp, top = 20.dp, bottom = 40.dp),
    ) {
        // Top status bar.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulsingDot(CueColors.liveRed, 9.dp, 1100)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "LIVE · ${ui.timer}",
                    fontFamily = CueFonts.mono,
                    fontSize = 11.sp,
                    letterSpacing = 1.5.sp,
                    color = CueColors.muted,
                )
            }
            StopButton(onClick = vm::stopSession)
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ListeningBars()
            Spacer(Modifier.height(30.dp))
            CueBlock(ui.cue, ui.cueVisible)
        }

        Text(
            text = "listening to your conversation · speak naturally",
            fontFamily = CueFonts.mono,
            fontSize = 11.sp,
            color = CueColors.faint,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StopButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, CueColors.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(CueColors.liveRed))
        Spacer(Modifier.width(7.dp))
        Text("Stop", color = CueColors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = CueFonts.ui)
    }
}

@Composable
private fun CueBlock(cue: Cue?, visible: Boolean) {
    if (cue == null) return
    val alpha by animateFloatAsState(if (visible) 1f else 0f, tween(450), label = "cueAlpha")
    val ty by animateDpAsState(if (visible) 0.dp else 12.dp, tween(450), label = "cueY")
    Column(
        modifier = Modifier
            .widthInMax()
            .offset(y = ty)
            .alpha(alpha),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (cue.label.isNotBlank()) {
            Eyebrow(cue.label, color = CueColors.accent, letterSpacing = 2f)
            Spacer(Modifier.height(14.dp))
        }
        Text(
            text = cue.text,
            color = CueColors.text,
            fontSize = 27.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center,
            fontFamily = CueFonts.ui,
        )
        if (cue.why.isNotBlank()) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = cue.why,
                color = CueColors.muted,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
                fontFamily = CueFonts.ui,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

private fun Modifier.widthInMax(): Modifier = this.padding(horizontal = 16.dp)

// ---------------------------------------------------------------------------- Recap

@Composable
private fun RecapScreen(ui: CueUiState, vm: CueViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 34.dp, bottom = 40.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 26.dp)) {
            Eyebrow("Session recap", color = CueColors.accent)
            Spacer(Modifier.height(10.dp))
            Text("That went well.", color = CueColors.text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.45).sp, fontFamily = CueFonts.ui)
            Spacer(Modifier.height(8.dp))
            Text(ui.recapMeta, color = CueColors.faint, fontSize = 13.5.sp, fontFamily = CueFonts.mono)
        }
        Text(
            "CUES CUE GAVE YOU",
            color = CueColors.faint,
            fontFamily = CueFonts.mono,
            fontSize = 10.sp,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(start = 26.dp, end = 26.dp, top = 26.dp, bottom = 10.dp),
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            items(ui.cues) { CueCard(it) }
        }
        PrimaryButton("Done", onClick = vm::finishRecap, modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 16.dp))
    }
}

@Composable
private fun CueCard(cue: Cue) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(CueColors.surface)
            .border(1.dp, CueColors.border, RoundedCornerShape(15.dp))
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Text(cue.label.uppercase(), color = CueColors.accent, fontFamily = CueFonts.mono, fontSize = 9.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text(cue.text, color = CueColors.text, fontSize = 14.5.sp, fontFamily = CueFonts.ui)
    }
}

// ---------------------------------------------------------------------------- History

@Composable
private fun HistoryScreen(vm: CueViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 10.dp, bottom = 16.dp),
    ) {
        // Compact header (title inline with the back arrow) so more rows fit on screen.
        Row(modifier = Modifier.padding(start = 12.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            BackArrow { vm.go(CueScreen.IDLE) }
            Spacer(Modifier.width(4.dp))
            Text("Conversations", color = CueColors.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = CueFonts.ui)
        }
        Text(
            "Every session Cue coached, with its cues saved.",
            color = CueColors.faint,
            fontSize = 12.5.sp,
            fontFamily = CueFonts.ui,
            modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 2.dp, bottom = 10.dp),
        )
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(SAMPLE_HISTORY) { item -> HistoryRow(item) { vm.openHistory(item) } }
        }
    }
}

@Composable
private fun HistoryRow(item: HistoryItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CueColors.surface)
            .border(1.dp, CueColors.border, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(CueColors.accent))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, color = CueColors.text, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, fontFamily = CueFonts.ui, maxLines = 1)
            Text(item.meta, color = CueColors.faint, fontSize = 11.sp, fontFamily = CueFonts.mono)
        }
        Text("›", color = CueColors.faint, fontSize = 20.sp)
    }
}

// ---------------------------------------------------------------------------- Settings

@Composable
private fun SettingsScreen(ui: CueUiState, vm: CueViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 18.dp, bottom = 30.dp),
    ) {
        Row(modifier = Modifier.padding(start = 12.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            BackArrow { vm.go(CueScreen.IDLE) }
            Spacer(Modifier.width(4.dp))
            Text("Settings", color = CueColors.text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, fontFamily = CueFonts.ui)
        }
        LazyColumn(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 22.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            item { AiProviderGroup(vm) }
            item {
                SettingsGroup("Hardware") {
                    SettingsRow("Activation", last = false) { ValueText(ui.mapTo.label) }
                    SettingsRow("Press style", last = false) { ValueText("Hold to talk") }
                    SettingsRow("Haptic feedback", last = true) { CueToggle(ui.settings.haptics, vm::toggleHaptics) }
                }
            }
            item {
                SettingsGroup("Coaching") {
                    SettingsRow("Coaching style", last = false) { ValueText("Direct") }
                    SettingsRow("Whisper in earbuds", last = false) { CueToggle(ui.settings.whisper, vm::toggleWhisper) }
                    SettingsRow("One cue at a time", last = true) { CueToggle(ui.settings.oneCue, vm::toggleOneCue) }
                }
            }
            item {
                SettingsGroup("General") {
                    SettingsRow("Language", last = false) { ValueText("English (US)") }
                    SettingsRow("Privacy & on-device mode", last = false) { Text("›", color = CueColors.faint, fontSize = 20.sp) }
                    SettingsRow("About Cue", last = true) { Text("›", color = CueColors.faint, fontSize = 20.sp) }
                }
            }
        }
    }
}

@Composable
private fun AiProviderGroup(vm: CueViewModel) {
    val savedKey by vm.openRouterKey.collectAsStateWithLifecycle()
    val savedModel by vm.openRouterModel.collectAsStateWithLifecycle()
    var keyInput by remember { mutableStateOf("") }
    var modelInput by remember { mutableStateOf("") }
    var justSaved by remember { mutableStateOf(false) }
    // Seed the fields once from the stored values (don't clobber active typing).
    LaunchedEffect(savedKey) { if (keyInput.isEmpty()) keyInput = savedKey }
    LaunchedEffect(savedModel) { if (modelInput.isEmpty()) modelInput = savedModel.ifBlank { "openai/gpt-4o-mini" } }

    SettingsGroup("AI provider · OpenRouter") {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CueTextField(
                value = keyInput,
                onValueChange = { keyInput = it; justSaved = false },
                placeholder = "OpenRouter API key (sk-or-…)",
                mask = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(CueColors.border))
            CueTextField(
                value = modelInput,
                onValueChange = { modelInput = it; justSaved = false },
                placeholder = "openai/gpt-4o-mini",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        justSaved -> "Saved ✓"
                        savedKey.isNotBlank() -> "OpenRouter active"
                        else -> "Paste a key to switch off Gemini"
                    },
                    color = if (savedKey.isNotBlank() || justSaved) CueColors.accent else CueColors.faint,
                    fontSize = 12.sp,
                    fontFamily = CueFonts.mono,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(CueColors.accent)
                        .clickable { vm.saveOpenRouter(keyInput.trim(), modelInput.trim()); justSaved = true }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text("Save", color = CueColors.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = CueFonts.ui)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title.uppercase(), color = CueColors.faint, fontFamily = CueFonts.mono, fontSize = 10.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CueColors.surface)
                .border(1.dp, CueColors.border, RoundedCornerShape(18.dp)),
        ) { content() }
    }
}

@Composable
private fun SettingsRow(label: String, last: Boolean, trailing: @Composable () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = CueColors.text, fontSize = 15.5.sp, fontFamily = CueFonts.ui, modifier = Modifier.weight(1f))
            trailing()
        }
        if (!last) Box(modifier = Modifier.fillMaxWidth().height(1.dp).padding(start = 16.dp).background(CueColors.border))
    }
}

@Composable
private fun ValueText(text: String) {
    Text(text, color = CueColors.muted, fontSize = 14.sp, fontFamily = CueFonts.ui)
}

@Composable
private fun BackArrow(onClick: () -> Unit) {
    Box(modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = CueColors.muted, modifier = Modifier.size(22.dp))
    }
}

/** Mic (+ notifications on Android 13+, for the foreground-service notice) needed to record. */
private fun micPermissions(): Array<String> = buildList {
    add(Manifest.permission.RECORD_AUDIO)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}.toTypedArray()
