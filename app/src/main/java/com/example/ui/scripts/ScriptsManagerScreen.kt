package com.example.ui.scripts

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.model.RenderEngine
import com.example.engine.model.WallpaperScript
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.SeedscapeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptsManagerScreen(
    viewModel: SeedscapeViewModel,
    onOpenEditor: () -> Unit,
    onOpenStyleInStudio: (WallpaperScript) -> Unit,
    openAiDialogInitially: Boolean = false
) {
    val context = LocalContext.current
    val scripts by viewModel.allScripts.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()

    var showNewScriptDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(openAiDialogInitially) }
    var pendingExportScript by remember { mutableStateOf<WallpaperScript?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { source ->
                if (!source.isNullOrBlank()) {
                    viewModel.loadImportedScriptIntoEditor(source)
                    onOpenEditor()
                } else {
                    viewModel.emitMessage("Selected file was empty")
                }
            }.onFailure {
                viewModel.emitMessage("Could not read file: ${it.localizedMessage}")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/javascript")
    ) { uri: Uri? ->
        val script = pendingExportScript
        if (uri != null && script != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(script.sourceCode.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                viewModel.emitMessage("Exported ${script.id}.js")
            }.onFailure {
                viewModel.emitMessage("Export failed: ${it.localizedMessage}")
            }
        }
        pendingExportScript = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Script Studio", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "Extensible JS plugins · Sandboxed offline WebView",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Gemini AI Script Generator Hero Card
            item(key = "ai_generator_hero") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f)
                                )
                            ),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                "AI Script Generator",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Text(
                            "Describe any generative aesthetic in plain English. Gemini generates a complete, parameterized Canvas 2D or p5.js script ready to validate and preview in the code editor.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAiDialog = true },
                                modifier = Modifier.testTag("open_ai_generator_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate with AI")
                            }
                            OutlinedButton(
                                onClick = { showNewScriptDialog = true },
                                modifier = Modifier.testTag("create_new_script_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Script")
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.testTag("import_script_button")
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Import")
                            }
                        }
                    }
                }
            }

            // Installed Custom Scripts
            val customScripts = scripts.filter { !it.isBuiltIn }
            val builtInScripts = scripts.filter { it.isBuiltIn }

            if (customScripts.isNotEmpty()) {
                item(key = "custom_header") {
                    Text(
                        "Custom Installed (${customScripts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                    )
                }
                items(customScripts, key = { "custom_${it.id}" }) { script ->
                    ScriptListCard(
                        script = script,
                        onRunInStudio = { onOpenStyleInStudio(script) },
                        onEdit = {
                            viewModel.openScriptInEditor(script, asDuplicate = false)
                            onOpenEditor()
                        },
                        onDuplicate = {
                            viewModel.openScriptInEditor(script, asDuplicate = true)
                            onOpenEditor()
                        },
                        onExport = {
                            pendingExportScript = script
                            exportLauncher.launch("${script.id}.js")
                        },
                        onDelete = { viewModel.deleteCustomScript(script.id) }
                    )
                }
            }

            item(key = "builtin_header") {
                Text(
                    "Built-In Styles (${builtInScripts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }

            items(builtInScripts, key = { "builtin_${it.id}" }) { script ->
                ScriptListCard(
                    script = script,
                    onRunInStudio = { onOpenStyleInStudio(script) },
                    onEdit = {
                        viewModel.openScriptInEditor(script, asDuplicate = true)
                        onOpenEditor()
                    },
                    onDuplicate = {
                        viewModel.openScriptInEditor(script, asDuplicate = true)
                        onOpenEditor()
                    },
                    onExport = {
                        pendingExportScript = script
                        exportLauncher.launch("${script.id}.js")
                    },
                    onDelete = null
                )
            }
        }
    }

    if (showNewScriptDialog) {
        AlertDialog(
            onDismissRequest = { showNewScriptDialog = false },
            title = { Text("Choose Script Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Start from a pre-wired template with deterministic seeding and sample parameters.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    FilledTonalButton(
                        onClick = {
                            showNewScriptDialog = false
                            viewModel.openNewScriptInEditor(RenderEngine.CANVAS_2D)
                            onOpenEditor()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("template_canvas2d_button")
                    ) {
                        Text("HTML5 Canvas 2D Starter")
                    }
                    FilledTonalButton(
                        onClick = {
                            showNewScriptDialog = false
                            viewModel.openNewScriptInEditor(RenderEngine.P5)
                            onOpenEditor()
                        },
                        modifier = Modifier.fillMaxWidth().testTag("template_p5_button")
                    ) {
                        Text("p5.js Instance Mode Starter")
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showNewScriptDialog = false }) { Text("Cancel") } }
        )
    }

    if (showAiDialog) {
        AiScriptGeneratorDialog(
            isGenerating = editorState.isAiGenerating,
            errorMessage = editorState.aiError,
            onGenerate = { prompt, engine ->
                viewModel.generateScriptWithAi(prompt, engine)
                showAiDialog = false
                onOpenEditor()
            },
            onDismiss = { showAiDialog = false }
        )
    }
}

@Composable
private fun ScriptListCard(
    script: WallpaperScript,
    onRunInStudio: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onExport: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            script.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                script.engine.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        "${script.id} · v${script.version} · ${script.parameters.size} params",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRunInStudio) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Open in Studio", tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (script.description.isNotBlank()) {
                Text(
                    script.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (script.isBuiltIn) "Fork & Edit" else "Edit")
                }
                TextButton(onClick = onDuplicate) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Duplicate")
                }
                TextButton(onClick = onExport) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export")
                }
                if (onDelete != null) {
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete custom script", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScriptGeneratorDialog(
    isGenerating: Boolean,
    errorMessage: String?,
    onGenerate: (String, RenderEngine) -> Unit,
    onDismiss: () -> Unit
) {
    var prompt by remember {
        mutableStateOf("Create an abstract wallpaper that resembles iridescent liquid metal flowing through a dark geometric grid.")
    }
    var selectedEngine by remember { mutableStateOf(RenderEngine.CANVAS_2D) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Generate Style with Gemini")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe your wallpaper concept") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_prompt_input")
                )

                Text("Target Rendering Engine", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    RenderEngine.entries.forEachIndexed { idx, engine ->
                        SegmentedButton(
                            selected = selectedEngine == engine,
                            onClick = { selectedEngine = engine },
                            shape = SegmentedButtonDefaults.itemShape(idx, RenderEngine.entries.size),
                            label = { Text(engine.displayName) }
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (isGenerating) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Generating script…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            Button(
                enabled = prompt.isNotBlank() && !isGenerating,
                onClick = { onGenerate(prompt, selectedEngine) },
                modifier = Modifier.testTag("ai_generate_submit_button")
            ) {
                Text("Generate Script")
            }
        }
    )
}
