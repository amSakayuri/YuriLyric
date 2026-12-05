package cn.amsakayuri.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingColor(label: String, rgb: Int, modifier: Modifier, change: (Int) -> Unit) {
    var input by remember(rgb) { mutableStateOf(themeHex(rgb)) }
    val colors = MaterialTheme.colorScheme
    TextField(
        value = input,
        onValueChange = { typed ->
            val hex = typed.trim().removePrefix("#").uppercase()
            if (hex.length <= 6 && hex.all { it in '0'..'9' || it in 'A'..'F' }) {
                input = hex
                if (hex.length == 6) change(hex.toInt(16))
            }
        },
        label = { Text(label, maxLines = 1) },
        prefix = { Text("#") },
        trailingIcon = { Box(Modifier.size(17.dp).background(themeColor(rgb), CircleShape)) },
        singleLine = true,
        isError = input.length != 6,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = colors.surfaceContainerHighest,
            unfocusedContainerColor = colors.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}
