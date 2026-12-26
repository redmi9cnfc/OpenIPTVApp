package com.kraftplay.openiptv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class KeyboardLayoutMode { RU, EN, NUM, SYM }

data class CarKeyboardRequest(
    val initialText: String,
    val inputType: String = "text",
    val onTextChange: ((String) -> Unit)? = null,
    val onConfirm: (String) -> Unit = {}
)

object CarKeyboardController {
    var activeRequest by mutableStateOf<CarKeyboardRequest?>(null)
        private set

    fun show(
        initialText: String,
        inputType: String = "text",
        onTextChange: ((String) -> Unit)? = null,
        onConfirm: (String) -> Unit = {}
    ) {
        activeRequest = CarKeyboardRequest(initialText, inputType, onTextChange, onConfirm)
    }

    fun dismiss() {
        activeRequest = null
    }
}

@Composable
fun CarKeyboardHost() {
    val req = CarKeyboardController.activeRequest
    if (req != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { CarKeyboardController.dismiss() }
                )
        ) {
            CarOnScreenKeyboardDialog(
                initialText = req.initialText,
                inputType = req.inputType,
                onDismiss = { CarKeyboardController.dismiss() },
                onTextChange = req.onTextChange,
                onConfirm = { text ->
                    req.onConfirm(text)
                    CarKeyboardController.dismiss()
                }
            )
        }
    }
}

@Composable
fun rememberCarKeyboardInteractionSource(
    isAuto: Boolean,
    currentValue: String,
    inputType: String = "text",
    onValueChange: (String) -> Unit,
    onConfirm: (String) -> Unit = onValueChange
): MutableInteractionSource {
    val interactionSource = remember { MutableInteractionSource() }
    val currentValState by rememberUpdatedState(currentValue)
    val onValChangeState by rememberUpdatedState(onValueChange)
    val onConfirmState by rememberUpdatedState(onConfirm)
    LaunchedEffect(interactionSource, isAuto) {
        if (!isAuto) return@LaunchedEffect
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release || interaction is FocusInteraction.Focus) {
                CarKeyboardController.show(
                    initialText = currentValState,
                    inputType = inputType,
                    onTextChange = { onValChangeState(it) },
                    onConfirm = { onConfirmState(it) }
                )
            }
        }
    }
    return interactionSource
}

@Composable
fun CarOnScreenKeyboardDialog(
    initialText: String = "",
    inputType: String = "text",
    onDismiss: () -> Unit,
    onTextChange: ((String) -> Unit)? = null,
    onConfirm: (String) -> Unit
) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf(initialText) }
    var isCaps by remember { mutableStateOf(false) }

    val cleanInputType = remember(inputType) { inputType.lowercase() }
    val isPasswordType = remember(cleanInputType) {
        cleanInputType.contains("password") || cleanInputType.contains("pass")
    }
    val isEmailType = remember(cleanInputType) {
        cleanInputType.contains("email")
    }
    val isSearchType = remember(cleanInputType) {
        cleanInputType.contains("search")
    }
    var isPasswordVisible by remember { mutableStateOf(!isPasswordType) }

    var layoutMode by remember(cleanInputType) {
        mutableStateOf(
            when {
                cleanInputType.contains("number") || cleanInputType.contains("tel") || cleanInputType.contains("digit") || cleanInputType.contains("phone") -> KeyboardLayoutMode.NUM
                cleanInputType.contains("email") || isPasswordType || cleanInputType.contains("url") -> KeyboardLayoutMode.EN
                else -> KeyboardLayoutMode.RU
            }
        )
    }

    val updateText: (String) -> Unit = { newText ->
        inputText = newText
        onTextChange?.invoke(newText)
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
            color = Color(0xF2181820),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header & Input Display Field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF2B2B36))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val displayText = if (isPasswordType && !isPasswordVisible) {
                            "•".repeat(inputText.length).ifEmpty { tr("Введите пароль...") }
                        } else if (isEmailType) {
                            inputText.ifEmpty { tr("Введите почту...") }
                        } else {
                            inputText.ifEmpty { tr("Введите текст...") }
                        }

                        Text(
                            text = displayText,
                            color = if (inputText.isEmpty()) Color.Gray else Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )

                        if (isPasswordType) {
                            IconButton(
                                onClick = { isPasswordVisible = !isPasswordVisible },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle Password Visibility",
                                    tint = Color.Gray
                                )
                            }
                        }

                        if (inputText.isNotEmpty()) {
                            IconButton(
                                onClick = { updateText("") },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.Gray)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            com.kraftplay.openiptv.util.VoiceInputHelper.startSpeechRecognition(
                                context = context,
                                onResult = { spoken -> updateText(spoken) }
                            )
                        },
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF00A2E8))
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Mic", tint = Color.White)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Keyboard Layout Rows
                val rows = when (layoutMode) {
                    KeyboardLayoutMode.RU -> listOf(
                        listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ъ"),
                        listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                        listOf("⇧", "я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "⌫")
                    )
                    KeyboardLayoutMode.EN -> listOf(
                        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                        listOf("⇧", "z", "x", "c", "v", "b", "n", "m", "⌫")
                    )
                    KeyboardLayoutMode.NUM -> listOf(
                        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                        listOf("@", ".", "-", "_", "/", ":", ";", "(", ")", "%"),
                        listOf("#+=", "+", "=", "*", "\"", "'", "?", ",", "⌫")
                    )
                    KeyboardLayoutMode.SYM -> listOf(
                        listOf("~", "`", "|", "•", "√", "π", "÷", "×", "§", "Δ"),
                        listOf("£", "€", "$", "¥", "^", "°", "=", "{", "}", "\\"),
                        listOf("123", "%", "©", "®", "™", "[", "]", "<", ">", "⌫")
                    )
                }

                for (row in rows) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        for (key in row) {
                            val isSpecial = key in listOf("⇧", "⌫", "#+=", "123")
                            val keyWeight = if (isSpecial) 1.3f else 1.0f
                            val keyText = if (isCaps && !isSpecial) key.uppercase() else key

                            Box(
                                modifier = Modifier
                                    .weight(keyWeight)
                                    .height(42.dp)
                                    .padding(horizontal = 2.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSpecial) Color(0xFF3B3B4A) else Color(0xFF2B2B36))
                                    .clickable {
                                        when (key) {
                                            "⇧" -> isCaps = !isCaps
                                            "⌫" -> if (inputText.isNotEmpty()) updateText(inputText.dropLast(1))
                                            "#+=" -> layoutMode = KeyboardLayoutMode.SYM
                                            "123" -> layoutMode = KeyboardLayoutMode.NUM
                                            else -> {
                                                updateText(inputText + keyText)
                                                if (isCaps) isCaps = false
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (key) {
                                    "⇧" -> Icon(
                                        Icons.Default.KeyboardCapslock,
                                        contentDescription = "Caps",
                                        tint = if (isCaps) Color(0xFFFF9800) else Color.White
                                    )
                                    "⌫" -> Icon(
                                        Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Delete",
                                        tint = Color.White
                                    )
                                    else -> Text(
                                        text = keyText,
                                        fontSize = if (key.length > 2) 13.sp else 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom Action Bar (Language, Symbols, Space, Confirm)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Language Switch Button (RU / EN)
                    Box(
                        modifier = Modifier
                            .weight(1.1f)
                            .height(44.dp)
                            .padding(end = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF3B3B4A))
                            .clickable {
                                layoutMode = if (layoutMode == KeyboardLayoutMode.RU) KeyboardLayoutMode.EN else KeyboardLayoutMode.RU
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (layoutMode == KeyboardLayoutMode.RU) "RU" else "EN",
                            fontWeight = FontWeight.Bold,
                            color = if (layoutMode == KeyboardLayoutMode.RU || layoutMode == KeyboardLayoutMode.EN) Color(0xFFFF9800) else Color.White,
                            fontSize = 15.sp
                        )
                    }

                    // Number / Symbol Switch Button (123 / !@#)
                    Box(
                        modifier = Modifier
                            .weight(1.1f)
                            .height(44.dp)
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF3B3B4A))
                            .clickable {
                                layoutMode = if (layoutMode == KeyboardLayoutMode.NUM || layoutMode == KeyboardLayoutMode.SYM) {
                                    KeyboardLayoutMode.RU
                                } else {
                                    KeyboardLayoutMode.NUM
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (layoutMode == KeyboardLayoutMode.NUM || layoutMode == KeyboardLayoutMode.SYM) "ABC" else "123 / !@#",
                            fontWeight = FontWeight.Bold,
                            color = if (layoutMode == KeyboardLayoutMode.NUM || layoutMode == KeyboardLayoutMode.SYM) Color(0xFFFF9800) else Color.White,
                            fontSize = 14.sp
                        )
                    }

                    // Space Key
                    Box(
                        modifier = Modifier
                            .weight(2.2f)
                            .height(44.dp)
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF2B2B36))
                            .clickable { updateText(inputText + " ") },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(tr("Пробел"), color = Color.Gray, fontSize = 14.sp)
                    }

                    // Confirm / Done Button
                    Button(
                        onClick = {
                            onConfirm(inputText)
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .height(44.dp)
                            .padding(start = 3.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSearchType) tr("Найти") else tr("ОК"),
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
