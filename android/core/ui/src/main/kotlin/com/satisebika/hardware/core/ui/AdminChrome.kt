package com.satisebika.hardware.core.ui

import com.satisebika.hardware.core.designsystem.SatisebikaHeader
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.localisation.Formatting
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve

/** Colours the admin screens share, matching the design. */
object AdminColors {
    /** Second-line text on the blue header. */
    val Muted = Color(0xFFD6E0FA)
    /** A lighter blue panel on the blue header. */
    val BlueRaised = Color(0xFF2E5FD9)
    val Page = Color(0xFFF3F5F9)
    val Line = Color(0xFFE1E6EF)
    val Green = Color(0xFF1B7A45)
    val GreenTint = Color(0xFFE3F4EA)
    val Red = Color(0xFFA3261B)
    val RedTint = Color(0xFFFDE4E1)
    val OrangeText = Color(0xFFC24E0C)
    val OrangeSoft = Color(0xFFFFE7D8)
    val GoldTint = Color(0xFFFFF3CC)
    val GoldText = Color(0xFF8A6200)
    val Blue = Color(0xFF1D5FA8)
    val BlueTint = Color(0xFFE6F1FB)
    val Purple = Color(0xFF6B3FA0)
    val PurpleTint = Color(0xFFF3E8FF)
}

/**
 * The blue block at the top of an admin tab: a title, a short line under it, buttons on the
 * right and anything else (a search box) below. It reaches up behind the status bar.
 */
@Composable
fun AdminHero(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    bottomPadding: Dp = 14.dp,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(SatisebikaHeader.color)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() },
                )
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = AdminColors.Muted)
                }
            }
            actions()
        }
        content()
    }
}

/** The white search box that sits inside [AdminHero]. */
@Composable
fun AdminSearchBox(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Outlined.Close, contentDescription = AdminUiStrings.cancel.resolve())
                }
            }
        },
        placeholder = { Text(placeholder) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = Brand.Ink,
            unfocusedTextColor = Brand.Ink,
            cursorColor = Brand.Blue,
        ),
    )
}

/** A filter pill with an optional count: blue when chosen, white with a border when not. */
@Composable
fun AdminChip(label: String, selected: Boolean, onClick: () -> Unit, count: Int? = null) {
    val language = LocalAppLanguage.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(17.dp),
        color = if (selected) Brand.Blue else Color.White,
        contentColor = if (selected) Color.White else Brand.Blue,
        border = if (selected) null else BorderStroke(1.dp, AdminColors.Line),
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            if (count != null) {
                Text(
                    Formatting.digits(count.toString(), language),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** A row of [AdminChip]s that scrolls sideways. */
@Composable
fun AdminChipRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(PaddingValues(horizontal = 16.dp, vertical = 12.dp)),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** A small rounded label, such as an enquiry's status or "low stock". */
@Composable
fun StatusPill(text: String, color: Color, background: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier
            .background(background, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
    )
}
