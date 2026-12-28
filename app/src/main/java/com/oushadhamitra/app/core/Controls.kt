package com.oushadhamitra.app.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*

@Composable
fun Theme(mode: String, body: @Composable () -> Unit) {
    val scheme =
        if (mode == "Dark" || (mode != "Light" && isSystemInDarkTheme()))
            darkColorScheme(primary = Color(0xff74dfb5), secondary = Color(0xffa7c8ff))
        else
            lightColorScheme(
                primary = Color(0xff087f5b),
                secondary = Color(0xff2563eb),
                surface = Color.White,
                background = Color(0xfff5f8f7),
                onBackground = Color(0xff172b25),
                onSurface = Color(0xff172b25),
                error = Color(0xffb91c1c),
            )
    MaterialTheme(colorScheme = scheme) {
        ProvideTextStyle(
            MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 27.sp)
        ) {
            body()
        }
    }
}

@Composable
fun Title(s: String) =
    Text(
        s,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
    )

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun Act(label: String, primary: Boolean = false, click: () -> Unit) {
    val m = Modifier.fillMaxWidth().heightIn(min = 56.dp)
    if (primary) Button(click, m) { Text(label, fontSize = 18.sp) }
    else OutlinedButton(click, m) { Text(label, fontSize = 17.sp) }
}

@Composable
fun Field(label: String, value: String, set: (String) -> Unit) =
    OutlinedTextField(
        value,
        set,
        Modifier.fillMaxWidth(),
        label = { Text(label) },
        shape = RoundedCornerShape(14.dp),
    )

@Composable
fun Pick(label: String, value: String, options: List<String>, set: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Act("$label  ·  ${value.ifBlank{"Choose"}}  ▾") { open = true }
        DropdownMenu(open, { open = false }) {
            options.forEach { v ->
                DropdownMenuItem(
                    { Text(v) },
                    {
                        open = false
                        set(v)
                    },
                )
            }
        }
    }
}
