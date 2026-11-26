package com.example.ui.scripts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.model.WallpaperScript
import com.example.engine.templates.ScriptTemplates
import com.example.engine.validation.ValidationIssue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.SeedscapeViewModel

private enum class EditorTab(val label: String) {
    CODE("Code"),
    PREVIEW("Preview"),
    AI_REFINE("AI Refine")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScriptEditorScreen(
    viewModel: SeedscapeViewModel,
    onBack: () -> Unit,
    onInstalledOpenStudio: (WallpaperScript) -> Unit
) {
    val state by viewModel.editorState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(EditorTab.CODE) }
    var showApiDocs by remember { mutableStateOf(false) }

    var textFieldValue by remember { mutableStateOf(TextFieldValue(state.sourceCode)) }
    LaunchedEffect(state.sourceCode) {
        if (state.sourceCode != textFieldValue.text) {
            textFieldValue = TextFieldValue(
                text = state.sourceCode,
                selection = TextRange(state.sourceCode.length)
            )
        }
    }

    val highlighter = remember { JsSyntaxHighlighter(darkTheme = true) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.inspectedScript?.name ?: "Script Editor",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
                Text(
                    text = if (state.validation.isValid) "Valid plugin · ${state.inspectedScript?.parameters?.size ?: 0} params"
                    else "${state.validation.errors.size} validation error(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.validation.isValid) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                )
            }
            IconButton(onClick = { showApiDocs = true }, modifier = Modifier.testTag("editor_api_docs_button")) {
                Icon(Icons.Rounded.MenuBook, contentDescription = "Script API Reference")
            }
            IconButton(
                onClick = {
                    viewModel.runEditorPreview()
                    activeTab = EditorTab.PREVIEW
                },
                modifier = Modifier.testTag("editor_run_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Run and preview", tint = MaterialTheme.colorScheme.secondary)
            }
            Button(
                enabled = state.validation.isValid && !state.isRunning,
                onClick = {
                    viewModel.saveEditorScript { installed ->
                        onInstalledOpenStudio(installed)
                    }
                },
                modifier = Modifier.padding(end = 6.dp).testTag("editor_install_button")
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Install")
            }
        }

        // AI Status Banner if active
        if (state.isAiGenerating || !state.aiStatusMessage.isNullOrBlank() || !state.aiError.isNullOrBlank()) {
            Surface(
                color = if (state.aiError != null) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.isAiGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (state.aiError != null) Icons.Rounded.ErrorOutline else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = state.aiError ?: state.aiStatusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Editor Mode Tabs
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            EditorTab.entries.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(idx, EditorTab.entries.size),
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag("editor_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            EditorTab.CODE -> {
                // Quick-Insert API Completion Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScriptTemplates.quickInsertSnippets.forEach { (label, snippet) ->
                        AssistChip(
                            onClick = {
                                val start = textFieldValue.selection.start.coerceIn(0, textFieldValue.text.length)
                                val end = textFieldValue.selection.end.coerceIn(start, textFieldValue.text.length)
                                val nextText = textFieldValue.text.substring(0, start) + snippet + textFieldValue.text.substring(end)
                                textFieldValue = TextFieldValue(nextText, TextRange(start + snippet.length))
                                viewModel.updateEditorCode(nextText)
                            },
                            label = {
                                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            }
                        )
                    }
                }

                // Line Numbers + Syntax Highlighted Code Editor
                val verticalScroll = rememberScrollState()
                val horizontalScroll = rememberScrollState()
                val lineCount = remember(textFieldValue.text) {
                    textFieldValue.text.count { it == '\n' } + 1
                }
                val codeStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(verticalScroll)
                            .padding(vertical = 10.dp)
                    ) {
                        // Line numbers gutter
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            val gutterText = remember(lineCount) {
                                (1..lineCount).joinToString("\n")
                            }
                            Text(
                                text = gutterText,
                                style = codeStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                            )
                        }

                        // Editable syntax-highlighted JS surface
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                                .padding(end = 16.dp)
                        ) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { incoming ->
                                    val indented = JsSyntaxHighlighter.applyAutoIndent(textFieldValue, incoming)
                                    textFieldValue = indented
                                    viewModel.updateEditorCode(indented.text)
                                },
                                textStyle = codeStyle,
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                visualTransformation = highlighter,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("js_code_editor_field")
                            )
                        }
                    }
                }

                // Validation Diagnostics Strip
                if (state.validation.issues.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            state.validation.issues.take(3).forEach { issue ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        if (issue.severity == ValidationIssue.Severity.ERROR) Icons.Rounded.ErrorOutline
                                        else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (issue.severity == ValidationIssue.Severity.ERROR) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = (issue.lineHint?.let { "L$it: " } ?: "") + issue.message,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }

            EditorTab.PREVIEW -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .aspectRatio(9f / 16f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        val bmp = state.previewBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Script live preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (state.isRunning) {
                            CircularProgressIndicator()
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (state.runtimeError == null && state.previewBitmap != null) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Rendered in ${state.renderTimeMs}ms", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(onClick = { viewModel.runEditorPreview() }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Re-Run")
                        }
                    }

                    if (state.runtimeError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Runtime Error: ${state.runtimeError}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Console Output Panel
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Console Output", style = MaterialTheme.typography.labelLarge)
                            if (state.consoleLogs.isEmpty()) {
                                Text(
                                    "No console output. Use console.log(...) inside render() to inspect values.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.consoleLogs.forEach { entry ->
                                    Text(
                                        "[${entry.level}] ${entry.message}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = if (entry.level == "ERROR") MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            EditorTab.AI_REFINE -> {
                var refineInstruction by remember { mutableStateOf("") }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Refine Script with Gemini AI", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Ask Gemini to add parameters, enhance lighting, adjust geometry, or introduce new visual effects to the script currently open in the editor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = refineInstruction,
                        onValueChange = { refineInstruction = it },
                        label = { Text("Modification instruction") },
                        placeholder = { Text("e.g., Add subtle metallic chrome highlights and a symmetry slider") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_refine_input")
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "Add a film grain slider",
                            "Add iridescent metallic glow",
                            "Make it more minimalist",
                            "Add 2 curated presets"
                        ).forEach { suggestion ->
                            AssistChip(
                                onClick = { refineInstruction = suggestion },
                                label = { Text(suggestion) }
                            )
                        }
                    }

                    Button(
                        enabled = refineInstruction.isNotBlank() && !state.isAiGenerating,
                        onClick = {
                            viewModel.refineCurrentEditorScriptWithAi(refineInstruction)
                            refineInstruction = ""
                            activeTab = EditorTab.PREVIEW
                        },
                        modifier = Modifier.fillMaxWidth().testTag("ai_refine_submit_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Apply AI Modification")
                    }
                }
            }
        }
    }

    if (showApiDocs) {
        ApiReferenceDialog(onDismiss = { showApiDocs = false })
    }
}

@Composable
fun ApiReferenceDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Seedscape Script API Reference") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ScriptTemplates.apiReferenceSections.forEach { sec ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(sec.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(sec.body, style = MaterialTheme.typography.bodySmall)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                sec.snippet,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
