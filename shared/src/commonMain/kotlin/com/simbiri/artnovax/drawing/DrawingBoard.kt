package com.simbiri.artnovax.drawing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.simbiri.artnovax.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Colours that go with the theme and stay apart on paper. */
enum class Ink(
    val color: Color,
    internal val label: StringResource,
) {
    DARK(Color(0xFF2A1B1C), Res.string.color_dark),
    BURGUNDY(Color(0xFF8C1D24), Res.string.color_burgundy),
    ORANGE(Color(0xFFD9692B), Res.string.color_orange),
    YELLOW(Color(0xFFE8B633), Res.string.color_yellow),
    GREEN(Color(0xFF4C8052), Res.string.color_green),
    TURQUOISE(Color(0xFF2F8F96), Res.string.color_turquoise),
    BLUE(Color(0xFF2F5D8A), Res.string.color_blue),
    VIOLET(Color(0xFF75508F), Res.string.color_violet),
    PINK(Color(0xFFD9849A), Res.string.color_pink),
}

enum class LineWidth(
    val pixels: Float,
    internal val label: StringResource,
) {
    THIN(6f, Res.string.width_thin),
    MEDIUM(14f, Res.string.width_medium),
    WIDE(36f, Res.string.width_wide),
}

/**
 * The canvas with everything needed to draw on it.
 *
 * In wide windows [header], tools and [footer] are beside the page, because
 * height is what a drawing lacks there. Otherwise they are above and below.
 * The [overlay] covers the page, and may leave most of it free. An [outline]
 * is part of the page.
 */
@Composable
fun DrawingBoard(
    state: DrawingState,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
    footer: @Composable () -> Unit = {},
    overlay: @Composable () -> Unit = {},
    outline: Outline? = null,
) {
    var pen by rememberSaveable { mutableStateOf(availablePens.first()) }

    BoxWithConstraints(modifier) {
        if (maxWidth > maxHeight && maxWidth >= SIDE_BY_SIDE_WIDTH) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(16.dp)) {
                Column(Modifier.width(SIDE_WIDTH).fillMaxHeight()) {
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        header()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tools(state) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Actions(state, pen) { pen = it } }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) { Inks(state) }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Widths(state)
                            OpacityMenu(state)
                            LayerMenu(state)
                        }
                    }
                    footer()
                }
                Page(state, pen, Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp), outline, overlay)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                ToolRow {
                    Tools(state)
                    Actions(state, pen) { pen = it }
                }
                ToolRow {
                    Inks(state)
                    Widths(state)
                    OpacityMenu(state)
                    LayerMenu(state)
                }
                Page(state, pen, Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), outline, overlay)
                footer()
            }
        }
    }
}

@Composable
private fun Page(
    state: DrawingState,
    pen: Pen,
    modifier: Modifier,
    outline: Outline?,
    overlay: @Composable () -> Unit,
) = Box(modifier) {
    val area = stringResource(Res.string.drawing_area)
    val description = listOfNotNull(area, outline?.description).joinToString(". ")
    DrawingCanvas(
        state = state,
        modifier = Modifier
            .fillMaxSize()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics { contentDescription = description },
        pen = pen,
        outline = outline,
    )
    overlay()
}

/** Scrolls sideways on phones, which leaves more room for the drawing. */
@Composable
private fun ToolRow(
    content: @Composable RowScope.() -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
    content = content,
)

@Composable
private fun Tools(
    state: DrawingState,
) = DrawingTool.entries.forEach { tool ->
    FilterChip(
        selected = state.tool == tool,
        onClick = { state.toggle(tool) },
        label = { Text(stringResource(tool.label)) },
    )
}

@Composable
private fun Actions(
    state: DrawingState,
    pen: Pen,
    onChoosePen: (Pen) -> Unit,
) {
    TextButton(onClick = state::undo, enabled = state.canUndo) { Text(stringResource(Res.string.undo)) }
    TextButton(onClick = state::redo, enabled = state.canRedo) { Text(stringResource(Res.string.redo)) }
    TextButton(onClick = state::clear, enabled = !state.isEmpty) { Text(stringResource(Res.string.clear)) }
    if (state.isZoomed) {
        TextButton(onClick = state::showWholePage) { Text(stringResource(Res.string.show_all)) }
    }
    if (availablePens.size > 1) PenMenu(pen, onChoosePen)
}

@Composable
private fun Inks(
    state: DrawingState,
) = Ink.entries.forEach { ink ->
    InkButton(ink, isSelected = state.color == ink.color, onClick = { state.color = ink.color })
}

@Composable
private fun Widths(
    state: DrawingState,
) = LineWidth.entries.forEach { width ->
    FilterChip(
        selected = state.width == width.pixels,
        onClick = { state.width = if (state.width == width.pixels) LineWidth.MEDIUM.pixels else width.pixels },
        label = { Text(stringResource(width.label)) },
    )
}

@Composable
private fun OpacityMenu(
    state: DrawingState,
) {
    var isOpen by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { isOpen = true }, enabled = !state.tool.isEraser) {
            Text(stringResource(Res.string.opacity, percentOf(state.opacity)))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            OPACITIES.forEach { opacity ->
                DropdownMenuItem(
                    text = { Text(percentOf(opacity)) },
                    onClick = {
                        state.opacity = opacity
                        isOpen = false
                    },
                )
            }
        }
    }
}

/** The highest layer comes first, as it lies on top. */
@Composable
private fun LayerMenu(
    state: DrawingState,
) {
    var isOpen by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { isOpen = true }) { Text(stringResource(Res.string.layer, state.layer + 1)) }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            Text(
                text = stringResource(Res.string.layers_text),
                modifier = Modifier.widthIn(max = 260.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            for (layer in LAYER_COUNT - 1 downTo 0) {
                val isHidden = layer in state.hiddenLayers
                DropdownMenuItem(
                    text = { Text(stringResource(Res.string.layer, layer + 1)) },
                    modifier = Modifier.semantics { selected = state.layer == layer },
                    leadingIcon = { RadioButton(state.layer == layer, onClick = null) },
                    trailingIcon = {
                        TextButton(onClick = { state.setLayerVisible(layer, isHidden) }) {
                            Text(stringResource(if (isHidden) Res.string.layer_show else Res.string.layer_hide))
                        }
                    },
                    onClick = {
                        state.layer = layer
                        isOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun PenMenu(
    pen: Pen,
    onChoose: (Pen) -> Unit,
) {
    var isOpen by remember { mutableStateOf(false) }

    Box {
        TextButton(onClick = { isOpen = true }) {
            Text(stringResource(Res.string.pen_style, stringResource(pen.label)))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            availablePens.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(stringResource(choice.label)) },
                    onClick = {
                        onChoose(choice)
                        isOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun InkButton(
    ink: Ink,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val name = stringResource(ink.label)
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = CircleShape,
            )
            .padding(8.dp),
    ) {
        Box(Modifier.fillMaxSize().background(ink.color, CircleShape))
    }
}

private val DrawingTool.label: StringResource
    get() = when (this) {
        DrawingTool.PENCIL -> Res.string.tool_pencil
        DrawingTool.MARKER -> Res.string.tool_marker
        DrawingTool.ERASER -> Res.string.tool_eraser
        DrawingTool.STROKE_ERASER -> Res.string.tool_stroke_eraser
    }

private val Pen.label: StringResource
    get() = when (this) {
        Pen.STANDARD -> Res.string.pen_standard
        Pen.FAST -> Res.string.pen_fast
        Pen.ANDROID_INK -> Res.string.pen_android_ink
    }

private fun percentOf(
    opacity: Float,
): String = "${(opacity * 100).roundToInt()}%"

private val OPACITIES = listOf(1f, 0.75f, 0.5f, 0.25f)
private val SIDE_BY_SIDE_WIDTH = 600.dp
private val SIDE_WIDTH = 280.dp
