package com.autoclicker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.autoclicker.app.model.EngineMode
import com.autoclicker.app.model.Macro
import com.autoclicker.app.model.MacroStep
import com.autoclicker.app.model.StepType
import androidx.compose.runtime.LaunchedEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroEditorScreen(
    macroId: Long,
    onBack: () -> Unit,
    viewModel: MacroEditorViewModel = viewModel()
) {
    LaunchedEffect(macroId) { viewModel.load(macroId) }
    val macro by viewModel.macro.collectAsState()
    val draft by viewModel.draft.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit macro") },
                navigationIcon = {
                    IconButton(onClick = { viewModel.save(onBack) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Save and back")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.save(onBack) }) { Text("Save") }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { viewModel.newStep() }) {
                Icon(Icons.Filled.Add, contentDescription = "Add step")
            }
        }
    ) { padding ->
        val current = macro
        if (current == null) {
            Text("Loading…", modifier = Modifier.padding(padding).padding(16.dp))
            return@Scaffold
        }

        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            MacroSettings(macro = current, viewModel = viewModel)
            Text(
                "Steps",
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                fontWeight = FontWeight.Bold
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(current.steps) { index, step ->
                    StepRow(
                        index = index,
                        step = step,
                        lastIndex = current.steps.lastIndex,
                        onEdit = { viewModel.editStep(index) },
                        onUp = { viewModel.moveStep(index, index - 1) },
                        onDown = { viewModel.moveStep(index, index + 1) },
                        onDelete = { viewModel.removeStep(index) }
                    )
                }
            }
        }
    }

    draft?.let { StepEditorDialog(draft = it.step, viewModel = viewModel) }
}

@Composable
private fun MacroSettings(macro: Macro, viewModel: MacroEditorViewModel) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = macro.name,
            onValueChange = viewModel::setName,
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(
                label = "Loops (0 = ∞)",
                value = macro.loopCount.toLong(),
                onValue = { viewModel.setLoopCount(it.toInt()) },
                modifier = Modifier.weight(1f)
            )
            NumberField(
                label = "Loop delay (ms)",
                value = macro.loopDelayMs,
                onValue = viewModel::setLoopDelay,
                modifier = Modifier.weight(1f)
            )
        }
        Text("Engine", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EngineMode.entries.forEach { mode ->
                FilterChip(
                    selected = macro.engineMode == mode,
                    onClick = { viewModel.setEngineMode(mode) },
                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                )
            }
        }
    }
}

@Composable
private fun StepRow(
    index: Int,
    step: MacroStep,
    lastIndex: Int,
    onEdit: () -> Unit,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${index + 1}. ${step.describe()}", fontWeight = FontWeight.Medium)
                Text(
                    "x${step.repeatCount} · gap ${step.repeatIntervalMs}ms · then ${step.postDelayMs}ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onUp, enabled = index > 0) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
            }
            IconButton(onClick = onDown, enabled = index < lastIndex) {
                Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
            }
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit step") }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, contentDescription = "Delete step") }
        }
    }
}

@Composable
private fun StepEditorDialog(draft: MacroStep, viewModel: MacroEditorViewModel) {
    AlertDialog(
        onDismissRequest = { viewModel.dismissDraft() },
        confirmButton = { TextButton(onClick = { viewModel.commitDraft() }) { Text("Save step") } },
        dismissButton = { TextButton(onClick = { viewModel.dismissDraft() }) { Text("Cancel") } },
        title = { Text("Step") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StepType.entries.forEach { type ->
                        FilterChip(
                            selected = draft.type == type,
                            onClick = { viewModel.updateDraft(draft.copy(type = type)) },
                            label = { Text(type.name) }
                        )
                    }
                }

                if (draft.type != StepType.DELAY) {
                    Text(
                        if (draft.type == StepType.SWIPE)
                            "From (${draft.x}, ${draft.y}) to (${draft.endX}, ${draft.endY})"
                        else "Point (${draft.x}, ${draft.y})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = { viewModel.pickForDraft(swipe = draft.type == StepType.SWIPE) }) {
                        Text("Pick on screen")
                    }
                }

                if (draft.type == StepType.SWIPE) {
                    NumberField(
                        label = "Swipe duration (ms)",
                        value = draft.durationMs,
                        onValue = { viewModel.updateDraft(draft.copy(durationMs = it)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (draft.type != StepType.DELAY) {
                    NumberField(
                        label = "Times to click",
                        value = draft.repeatCount.toLong(),
                        onValue = { viewModel.updateDraft(draft.copy(repeatCount = it.toInt().coerceAtLeast(1))) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    NumberField(
                        label = "Interval between clicks (ms)",
                        value = draft.repeatIntervalMs,
                        onValue = { viewModel.updateDraft(draft.copy(repeatIntervalMs = it)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                NumberField(
                    label = "Delay before next step (ms)",
                    value = draft.postDelayMs,
                    onValue = { viewModel.updateDraft(draft.copy(postDelayMs = it)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}

@Composable
private fun NumberField(
    label: String,
    value: Long,
    onValue: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { text -> onValue(text.filter { it.isDigit() }.toLongOrNull() ?: 0L) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = modifier
    )
}

private fun MacroStep.describe(): String = when (type) {
    StepType.TAP -> "Tap (${x}, ${y})"
    StepType.SWIPE -> "Swipe (${x},${y})→(${endX},${endY}) ${durationMs}ms"
    StepType.DELAY -> "Delay ${postDelayMs}ms"
}
