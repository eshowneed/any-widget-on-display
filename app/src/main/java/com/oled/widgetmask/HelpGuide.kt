package com.oled.widgetmask

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class HelpGuideItem(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val body: String
)

data class HelpGuideSection(
    val title: String,
    val accent: Color,
    val icon: ImageVector,
    val items: List<HelpGuideItem>
)

private val HelpCyan = Color(0xFF00E5FF)
private val HelpBlue = Color(0xFF4A90E2)
private val HelpGreen = Color(0xFF7CFFB2)
private val HelpAmber = Color(0xFFFFC107)
private val HelpViolet = Color(0xFFB388FF)
private val HelpOrange = Color(0xFFFF8A65)
private val HelpRed = Color(0xFFFF5252)

/** Shared, organized mask instructions used by BOTH the in-mask Help sheet and Settings guide. */
fun buildMaskHelpSections(): List<HelpGuideSection> = listOf(
    HelpGuideSection(
        title = "1. Select, Lock & Exit",
        accent = HelpCyan,
        icon = Icons.Filled.HelpOutline,
        items = listOf(
            HelpGuideItem(Icons.Filled.CropFree, HelpCyan, "Select a canvas", "In view mode long-press a widget (or long-press empty space first) to select its blue canvas frame and open the editor panel."),
            HelpGuideItem(Icons.Filled.DragIndicator, HelpBlue, "Move or fold the panel", "Drag the top 'Photo Editor' header bar to move the panel away from the widget. The arrow folds/unfolds the panel."),
            HelpGuideItem(Icons.Filled.Check, HelpGreen, "Done / lock selection", "Tap Done (or tap empty black space) to lock edits and exit edit mode while staying on the mask."),
            HelpGuideItem(Icons.Filled.Close, HelpOrange, "Exit the mask", "Double-tap empty black space or press the system Back button to leave the mask.")
        )
    ),
    HelpGuideSection(
        title = "2. Canvas Frame vs Widget Inside",
        accent = HelpBlue,
        icon = Icons.Filled.OpenWith,
        items = listOf(
            HelpGuideItem(Icons.Filled.OpenWith, HelpGreen, "Move widget INSIDE canvas", "Whenever the canvas is selected (in ANY tab: Crop, Transform, Look, Text), drag inside the frame to reposition the widget inside the canvas. One Undo restores it."),
            HelpGuideItem(Icons.Filled.DragIndicator, HelpBlue, "Move the whole CANVAS frame", "Drag the blue 'MOVE CANVAS' pill to move the outer frame on the black mask. You can also use Crop 'Drag: Canvas' or Transform 'Canvas:' arrows."),
            HelpGuideItem(Icons.Filled.CropFree, HelpBlue, "Resize the CANVAS frame", "Outside the Crop tab, drag any blue corner handle to resize the outer canvas. Blue corners never collide with cyan crop knobs."),
            HelpGuideItem(Icons.Filled.AlignHorizontalCenter, HelpBlue, "Align & nudge", "Transform tab H / V centers the canvas on screen; Canvas arrows nudge the frame 10dp; 'In frame:' arrows nudge widget content 10dp.")
        )
    ),
    HelpGuideSection(
        title = "3. Exact Crop Window",
        accent = HelpGreen,
        icon = Icons.Filled.Crop,
        items = listOf(
            HelpGuideItem(Icons.Filled.Crop, HelpGreen, "What you see IS what you get", "Crop tab hides pixels outside the cyan frame live. The pixels inside the cyan frame during crop are identical to after Apply — no zoom-to-fit, no shift."),
            HelpGuideItem(Icons.Filled.CenterFocusStrong, HelpCyan, "4 big corner knobs", "Drag any of the 4 large glowing cyan corner circles to resize the window. Corners have priority over widget pan — your finger never accidentally drags the widget."),
            HelpGuideItem(Icons.Filled.CropFree, HelpGreen, "Move or resize the window", "Drag a cyan border line to move the whole crop window. Or switch the 'Drag:' chips to Window (inside moves window), Widget (inside slides widget), or Canvas (inside moves canvas)."),
            HelpGuideItem(Icons.Filled.ZoomIn, HelpAmber, "Two-finger pan & presets", "Two-finger drag anywhere slides the widget under the window. Use Full / 1:1 / 16:9 / 4:3 presets, zoom +/-, Center widget, then Apply to save or Cancel to revert.")
        )
    ),
    HelpGuideSection(
        title = "4. Transform & Look",
        accent = HelpAmber,
        icon = Icons.Filled.ZoomIn,
        items = listOf(
            HelpGuideItem(Icons.Filled.ZoomIn, HelpAmber, "Zoom inside fixed canvas", "Zoom (slider or +/-) scales the widget inside the fixed canvas frame without changing the canvas size."),
            HelpGuideItem(Icons.Filled.AspectRatio, HelpAmber, "Content vs Frame scale", "'Content' fits widget inside the canvas and scales text/icons with frame size; 'Frame' keeps native widget dp size."),
            HelpGuideItem(Icons.Filled.RotateRight, HelpOrange, "Rotate & flip", "Rotate slider or -90 / 0 / +90 chips rotate the frame; Flip H and Flip V mirror widget content inside the window."),
            HelpGuideItem(Icons.Filled.Opacity, HelpViolet, "Opacity & rounded corners", "Look tab sliders adjust widget opacity and corner roundness independently of crop.")
        )
    ),
    HelpGuideSection(
        title = "5. Color Picker & Input Text",
        accent = HelpViolet,
        icon = Icons.Filled.Palette,
        items = listOf(
            HelpGuideItem(Icons.Filled.Palette, HelpViolet, "Color picker on ALL colors", "Background, Widget text & icons, and Input text (caption) each have a color swatch button opening the full picker: color square, rainbow hue bar, transparency slider, hex code and presets."),
            HelpGuideItem(Icons.Filled.Check, HelpGreen, "Live preview, safe Cancel", "Colors preview live on the widget while you pick. Apply saves as ONE undo step; Cancel or tapping outside restores the previous color."),
            HelpGuideItem(Icons.Filled.TextFields, HelpAmber, "Input text (caption)", "Text tab adds input text on top of the widget. Its 'Input text color' picker colors this text. Drag the text directly on the mask to move it; adjust Size or tap Center / Clear."),
            HelpGuideItem(Icons.Filled.Palette, HelpCyan, "Quick presets & Auto", "Auto restores the widget's own background or text colors; the small color dots apply instant one-tap presets (all undoable).")
        )
    ),
    HelpGuideSection(
        title = "6. Undo, Refresh & Remove",
        accent = HelpGreen,
        icon = Icons.Filled.Undo,
        items = listOf(
            HelpGuideItem(Icons.Filled.Undo, HelpCyan, "Undo remembers everything", "Undo steps back through your last 40 edits per widget even after Done and reselecting — and survives closing/reopening the app. Slider drags, pans and color picks count as one step."),
            HelpGuideItem(Icons.Filled.Refresh, HelpGreen, "Refresh widget content", "Reloads fresh content from the widget's source app when a widget shows stale data."),
            HelpGuideItem(Icons.Filled.RestartAlt, HelpAmber, "Reset to defaults", "Restores crop, position, zoom, colors, opacity, rotation and caption to defaults. Reset itself can be Undone."),
            HelpGuideItem(Icons.Filled.DeleteOutline, HelpRed, "Remove from mask", "Removes this widget from the mask (asks for confirmation first).")
        )
    )
)

/** Non-scrolling list of help cards — caller wraps in scrollable container (never nested scroll). */
@Composable
fun HelpGuideSections(sections: List<HelpGuideSection> = buildMaskHelpSections()) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sections.forEach { section ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF0C1520))
                    .border(1.dp, section.accent.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                    .padding(11.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(section.accent.copy(alpha = 0.16f))
                            .border(1.dp, section.accent.copy(alpha = 0.5f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(section.icon, contentDescription = null, tint = section.accent, modifier = Modifier.size(17.dp))
                    }
                    Text(
                        text = section.title,
                        color = section.accent,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                section.items.forEach { item ->
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(item.tint.copy(alpha = 0.14f))
                                .border(1.dp, item.tint.copy(alpha = 0.4f), RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(2.dp))
                            Text(item.body, color = Color(0xFFB8C7DA), fontSize = 11.5.sp, lineHeight = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BoxScope.MaskHelpOverlay(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)
    val maxCardH = (LocalConfiguration.current.screenHeightDp.dp - 40.dp).coerceAtLeast(300.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.84f))
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxCardH)
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .pointerInput(Unit) { detectTapGestures { } }
                .border(1.dp, HelpCyan.copy(alpha = 0.6f), RoundedCornerShape(20.dp)),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF080E16)),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(HelpCyan.copy(alpha = 0.16f))
                            .border(1.dp, HelpCyan.copy(alpha = 0.5f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = null, tint = HelpCyan, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mask Controls Guide", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text("6 sections · Tap outside or X to close", color = Color(0xFF9AA7B8), fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "Close help", tint = Color(0xFF9AA7B8), modifier = Modifier.size(18.dp))
                    }
                }
                HelpGuideSections()
                Spacer(Modifier.height(2.dp))
            }
        }
    }
}
