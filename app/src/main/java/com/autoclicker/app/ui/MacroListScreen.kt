package com.autoclicker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.autoclicker.app.model.Macro
import com.autoclicker.app.util.Permissions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroListScreen(
    onOpenMacro: (Long) -> Unit,
    viewModel: MacroListViewModel = viewModel()
) {
    val macros by viewModel.macros.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("AutoClicker") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.createMacro(onCreated = onOpenMacro) }) {
                Icon(Icons.Filled.Add, contentDescription = "New macro")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            PermissionsCard()
            if (macros.isEmpty()) {
                Text(
                    "No macros yet. Tap + to create one.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(macros, key = { it.id }) { macro ->
                        MacroRow(
                            macro = macro,
                            onOpen = { onOpenMacro(macro.id) },
                            onRun = { viewModel.run(macro.id) },
                            onDuplicate = { viewModel.duplicate(macro.id) },
                            onDelete = { viewModel.delete(macro.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroRow(
    macro: Macro,
    onOpen: () -> Unit,
    onRun: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(macro.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                val loops = if (macro.loopCount <= 0) "∞ loops" else "${macro.loopCount} loop(s)"
                Text(
                    "${macro.steps.size} step(s) · $loops",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRun) { Icon(Icons.Filled.PlayArrow, contentDescription = "Run") }
            IconButton(onClick = onDuplicate) { Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
        }
        Row(modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
            Button(onClick = onOpen) { Text("Edit") }
        }
    }
}

@Composable
private fun PermissionsCard() {
    val context = LocalContext.current
    val tick = rememberOnResumeTick()

    // Recomputed whenever the screen resumes (e.g. returning from system settings).
    val accessibilityOk = remember(tick) { Permissions.isAccessibilityEnabled(context) }
    val overlayOk = remember(tick) { Permissions.canDrawOverlays(context) }

    if (accessibilityOk && overlayOk) return

    Card(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Setup required", fontWeight = FontWeight.Bold)
            if (!accessibilityOk) {
                Text("Enable the AutoClicker accessibility service so taps/swipes can be performed.")
                Button(onClick = { Permissions.openAccessibilitySettings(context) }) {
                    Text("Enable accessibility")
                }
            }
            if (!overlayOk) {
                Text("Allow drawing over other apps for the floating control bubble.")
                Button(onClick = { Permissions.openOverlaySettings(context) }) {
                    Text("Allow overlay")
                }
            }
        }
    }
}
