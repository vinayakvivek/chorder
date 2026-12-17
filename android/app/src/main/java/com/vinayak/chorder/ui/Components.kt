package com.vinayak.chorder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun style(size: TextUnit, weight: Int = 400, color: Color = Ink.text) =
    TextStyle(fontFamily = Atkinson, fontSize = size, fontWeight = FontWeight(weight), color = color)

@Composable
fun Title(text: String, size: TextUnit, modifier: Modifier = Modifier, lines: Int = Int.MAX_VALUE) =
    Text(text, modifier.semantics { heading() }, style = style(size, 700), maxLines = lines, overflow = TextOverflow.Ellipsis)

@Composable
fun RoundIcon(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color = Ink.text, fill: Color = Color.Transparent, enabled: Boolean = true) =
    Box(
        modifier.size(48.dp).clip(CircleShape).background(fill).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(24.dp), tint = tint) }

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, height: Dp = 56.dp, fill: Color = Ink.brass, ink: Color = Ink.ground) =
    Row(
        modifier.height(height).clip(RoundedCornerShape(if (height < 56.dp) 14.dp else 16.dp))
            .background(if (enabled) fill else Ink.raised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (height < 56.dp) 18.dp else 22.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        val shown = if (enabled) ink else Ink.quiet
        if (icon != null) { Icon(icon, null, Modifier.size(22.dp), tint = shown); Spacer(Modifier.width(8.dp)) }
        Text(text, style = style(if (height < 56.dp) 17.sp else 18.sp, 700, shown), maxLines = 1)
    }

/** A flat key: chord pad keys, pickers, small chips. */
@Composable
fun PadKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, fill: Color = Ink.raised, selected: Boolean = false, size: TextUnit = 18.sp, height: Dp = 48.dp, label: String? = null, ink: Color = Ink.text) =
    Box(
        modifier.height(height).clip(RoundedCornerShape(12.dp)).background(if (selected) Ink.brass else fill)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = style(size, 600, if (selected) Ink.ground else ink), maxLines = 1, softWrap = false) }

/** Equal-width cells, [columns] to a row. */
@Composable
fun <T> KeyGrid(items: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) =
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

@Composable
fun BareTextField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, hint: String = "",
    textStyle: TextStyle = style(18.sp), keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default,
) = BasicTextField(
    value, onChange, modifier.semantics { contentDescription = label }, singleLine = true, textStyle = textStyle,
    cursorBrush = SolidColor(Ink.brass), keyboardOptions = keyboard, keyboardActions = actions,
    decorationBox = { field ->
        Box(contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(hint, style = textStyle.copy(color = Ink.quiet, fontWeight = FontWeight.Normal), maxLines = 1)
            field()
        }
    },
)

@Composable
fun LabeledField(
    label: String, value: String, onChange: (String) -> Unit, hint: String, modifier: Modifier = Modifier,
    keyboard: KeyboardOptions = KeyboardOptions.Default, actions: KeyboardActions = KeyboardActions.Default,
) = Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Text(label, style = style(16.sp, color = Ink.lyric))
    BareTextField(
        value, onChange, label,
        Modifier.fillMaxWidth().height(52.dp).border(1.dp, Ink.barLine, RoundedCornerShape(12.dp))
            .background(Ink.ground, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
        hint, style(19.sp), keyboard, actions,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, spacing: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(
    onDismissRequest = onClose,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = Ink.surface, contentColor = Ink.text, dragHandle = null,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
) {
    Column(
        Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(spacing), content = content,
    )
}

@Composable
fun MenuItem(text: String, onClick: () -> Unit, detail: String? = null, color: Color = Ink.text) =
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, style = style(19.sp, 600, color))
        if (detail != null) Text(detail, style = style(16.sp, color = Ink.quiet))
    }
