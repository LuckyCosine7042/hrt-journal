package com.isaakhanimann.journal.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JournalTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
) {
    Column(modifier) {
        CenterAlignedTopAppBar(title = { ProvideTextStyle(MaterialTheme.typography.titleMedium) { title() } },
            navigationIcon = navigationIcon, actions = actions, colors = colors)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f), thickness = .5.dp)
    }
}

@Composable
internal fun JournalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    elevation: CardElevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val edge = BorderStroke(.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    if (onClick == null) Card(modifier, shape, colors, elevation, border = edge, content = content)
    else Card(onClick, modifier, shape = shape, colors = colors, elevation = elevation, border = edge, content = content)
}

@Composable
internal fun JournalField(
    value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier,
    enabled: Boolean = true, textStyle: TextStyle = LocalTextStyle.current,
    label: (@Composable () -> Unit)? = null, placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null, trailingIcon: (@Composable () -> Unit)? = null,
    suffix: (@Composable () -> Unit)? = null, isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default, singleLine: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val lift = animateFloatAsState(if (focused) 1f else 0f,
        if (LocalJournalMotion.current) spring(dampingRatio = .86f, stiffness = 500f) else snap(), label = "Field focus")
    OutlinedTextField(value, onValueChange, modifier.graphicsLayer {
        translationY = -1.5.dp.toPx() * lift.value
    }, interactionSource = interaction, enabled = enabled, textStyle = textStyle,
        label = label, placeholder = placeholder, leadingIcon = leadingIcon, trailingIcon = trailingIcon,
        suffix = suffix, isError = isError, visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions, keyboardActions = keyboardActions, singleLine = singleLine,
        shape = shape, colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = scheme.surfaceContainer,
            focusedContainerColor = scheme.surfaceContainerLow, unfocusedBorderColor = scheme.surfaceContainer,
            focusedBorderColor = scheme.primary))
}

@Composable
internal fun JournalSegments(labels: List<String>, selected: Int, modifier: Modifier = Modifier, choose: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = LocalJournalMotion.current
    BoxWithConstraints(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .background(scheme.surfaceContainer).padding(3.dp)) {
        val width = maxWidth / labels.size
        val position by animateDpAsState(width * selected,
            if (motion) spring(dampingRatio = .82f, stiffness = 480f) else snap(), label = "Selected segment")
        Box(Modifier.matchParentSize()) {
            Surface(Modifier.offset(x = position).width(width).fillMaxHeight(), shape = MaterialTheme.shapes.small,
                color = scheme.surfaceContainerLow, shadowElevation = 1.dp) {}
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                Box(Modifier.weight(1f).heightIn(min = 44.dp).selectable(selected == index,
                    interactionSource = null, indication = null, role = Role.Tab,
                    onClick = { if (index != selected) choose(index) }).padding(horizontal = 2.dp),
                    contentAlignment = Alignment.Center) {
                    Text(label, style = MaterialTheme.typography.labelLarge,
                        color = if (index == selected) scheme.primary else scheme.onSurfaceVariant)
                }
            }
        }
    }
}
