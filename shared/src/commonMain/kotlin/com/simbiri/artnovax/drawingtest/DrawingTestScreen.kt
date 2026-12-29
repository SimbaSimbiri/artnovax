package com.simbiri.artnovax.drawingtest

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.drawing.DrawingCanvas
import com.simbiri.artnovax.drawing.DrawingState
import com.simbiri.artnovax.drawing.DrawingTool
import kotlinx.coroutines.launch

/**
 * A platform's own canvas, shown next to the shared one for comparison.
 */
class ComparisonCanvas(
    val name: String,
    val content: @Composable (color: Color, width: Float, modifier: Modifier) -> Unit,
)

private val PAPER = Color(0xFFFFFDFA)
private val COLORS = listOf(
    "Ink" to Color(0xFF2A1B1C), "Burgundy" to Color(0xFF5C1519), "Ochre" to Color(0xFFB9782F), "Blue" to Color(0xFF2F5D8A),
)
private val WIDTHS = listOf("Thin" to 6f, "Medium" to 14f, "Wide" to 36f)

/**
 * Temporary screen for choosing how the app draws. Its texts are not
 * translated because users never see it.
 */
@Composable
fun DrawingTestScreen(
    comparison: ComparisonCanvas?,
    onClose: () -> Unit,
) {
    val state = remember { DrawingState().apply { color = COLORS.first().second; width = WIDTHS[1].second } }
    val recorder = remember { DrawingTestRecorder(state) }
    val scope = rememberCoroutineScope()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var allowTouch by remember { mutableStateOf(true) }
    var fastPen by remember { mutableStateOf(true) }
    var showComparison by remember { mutableStateOf(false) }

    LaunchedEffect(recorder) { recorder.watchHandDrawing() }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) { Text("Close") }
            if (comparison != null) {
                FilterChip(!showComparison, onClick = { showComparison = false }, label = { Text("Shared canvas") })
                FilterChip(showComparison, onClick = { showComparison = true }, label = { Text(comparison.name) })
            }
            if (!showComparison) {
                DrawingTool.entries.forEach { tool ->
                    FilterChip(
                        selected = state.tool == tool,
                        onClick = { state.tool = tool },
                        label = { Text(tool.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase)) },
                    )
                }
                FilterChip(allowTouch, onClick = { allowTouch = !allowTouch }, label = { Text("Fingers draw") })
                FilterChip(fastPen, onClick = { fastPen = !fastPen }, label = { Text("Fast pen") })
            }
            WIDTHS.forEach { (name, width) ->
                FilterChip(state.width == width, onClick = { state.width = width }, label = { Text(name) })
            }
            COLORS.forEach { (name, color) ->
                ColorButton(name, color, isSelected = state.color == color, onClick = { state.color = color })
            }
            if (!showComparison) {
                TextButton(onClick = state::undo, enabled = state.canUndo) { Text("Undo") }
                TextButton(onClick = state::redo, enabled = state.canRedo) { Text("Redo") }
                TextButton(onClick = state::clear) { Text("Clear") }
                Button(
                    onClick = { scope.launch { recorder.runStandardTest(canvasSize) } },
                    enabled = !recorder.isRunning,
                ) { Text(if (recorder.isRunning) "Testing for 10 seconds" else "Run speed test") }
            }
        }

        val canvasModifier = Modifier.fillMaxSize().semantics { contentDescription = "Drawing area" }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(PAPER)
                .onSizeChanged { canvasSize = it },
        ) {
            if (showComparison && comparison != null) {
                comparison.content(state.color, state.width, canvasModifier)
            } else {
                DrawingCanvas(
                    state = state,
                    modifier = canvasModifier,
                    allowTouch = allowTouch && !recorder.isRunning,
                    fastPen = fastPen,
                    onInput = recorder::onInput,
                )
            }
        }

        if (!showComparison) {
            SelectionContainer {
                Text(
                    text = listOfNotNull(recorder.standardResult, recorder.handResult).joinToString("\n")
                        .ifEmpty { "Draw for a few seconds, or run the speed test." },
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ColorButton(
    name: String,
    color: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .border(if (isSelected) 3.dp else 0.dp, if (isSelected) MaterialTheme.colorScheme.primary else color, CircleShape)
            .padding(6.dp)
            .background(color, CircleShape)
            .semantics { contentDescription = name },
    )
}
