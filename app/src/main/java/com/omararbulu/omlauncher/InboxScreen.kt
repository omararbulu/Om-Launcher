package com.omararbulu.omlauncher

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private val DoneGreen = Color(0xFF2F6B4F)

/** Tercera página: apuntes y notas de voz guardados con el botón +. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun InboxScreen(
    paper: Paper,
    now: LocalDateTime,
    is24: Boolean,
    store: InboxStore,
    player: InboxPlayer,
    onCapture: () -> Unit,
) {
    val ink = paper.ink
    val haptic = LocalHapticFeedback.current
    val card = if (ink.light) Color(0x1FFFFFFF) else Color.White
    var editing by remember { mutableStateOf<InboxItem?>(null) }
    val count = store.items.size

    Box(Modifier.fillMaxSize().background(paper.overlay)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 36.dp, bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Bandeja", fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp, color = ink.main,
                    )
                    val label = when (count) {
                        0 -> "Vacía"
                        1 -> "1 apunte"
                        else -> "$count apuntes"
                    }
                    Text(
                        "$label · lo anotado cuando el cuaderno no está",
                        fontSize = 15.sp, fontWeight = FontWeight.Medium, color = paper.muted,
                    )
                }
            }

            if (count == 0) {
                item(key = "empty") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            "Toca + en el inicio para anotar algo, o mantenlo presionado para grabar una nota de voz.",
                            fontSize = 16.sp, lineHeight = 23.sp, color = paper.muted,
                        )
                        Text(
                            "Anotar ahora", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = paper.accent,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onCapture() }
                                .padding(vertical = 10.dp, horizontal = 2.dp),
                        )
                    }
                }
            }

            items(store.items, key = { it.id }) { item ->
                val state = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        if (value == SwipeToDismissBoxValue.EndToStart) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (player.playingId == item.id) player.stop()
                            store.remove(item.id)
                            true
                        } else {
                            false
                        }
                    },
                )
                SwipeToDismissBox(
                    state = state,
                    enableDismissFromStartToEnd = false,
                    backgroundContent = {
                        Box(
                            Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(DoneGreen),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Column(
                                Modifier.padding(end = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                CheckIcon(Color.White, Modifier.size(22.dp))
                                Text("Listo", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                            }
                        }
                    },
                ) {
                    InboxCard(
                        item = item,
                        paper = paper,
                        card = card,
                        stamp = Fmt.stamp(item.createdAt, now, is24),
                        playing = player.playingId == item.id,
                        onClick = { if (item.isAudio) player.toggle(item, store.audioFile(item)) },
                        onLongClick = {
                            if (!item.isAudio) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                editing = item
                            }
                        },
                    )
                }
            }

            if (count > 0) {
                item(key = "hint") {
                    Text(
                        "Desliza a la izquierda cuando ya no lo necesites o lo pases al cuaderno. Mantén presionado un apunte para editarlo.",
                        fontSize = 14.sp, lineHeight = 20.sp, color = paper.muted,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }

        PageDots(
            active = 2, color = ink.main,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
        )
    }

    editing?.let { item ->
        EditNoteDialog(
            initial = item.text,
            onDismiss = { editing = null },
            onSave = {
                store.updateText(item.id, it)
                editing = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InboxCard(
    item: InboxItem,
    paper: Paper,
    card: Color,
    stamp: String,
    playing: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ink = paper.ink
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(card)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.isAudio) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(ink.main),
                contentAlignment = Alignment.Center,
            ) {
                val iconColor = if (ink.light) Charcoal else Color.White
                if (playing) StopIcon(iconColor, Modifier.size(18.dp)) else PlayIcon(iconColor, Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (item.isAudio) "Nota de voz · ${Fmt.mmss(item.durationMs)}" else item.text,
                fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium, color = ink.main,
            )
            Text(stamp, fontSize = 13.sp, color = paper.muted)
        }
    }
}

@Composable
private fun EditNoteDialog(initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBg,
        title = { Text("Editar apunte", fontFamily = Outfit, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(fontFamily = Outfit, fontSize = 17.sp, color = Charcoal),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) {
                Text("Guardar", fontFamily = Outfit, color = Charcoal)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", fontFamily = Outfit, color = Charcoal) }
        },
    )
}

/** Hoja para escribir un apunte rápido. Se abre al tocar +. */
@Composable
fun CaptureSheet(onSave: (String) -> Unit, onClose: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focus.requestFocus() }
    }
    BackHandler { onClose() }
    fun save() {
        if (text.isNotBlank()) onSave(text)
        onClose()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x73141618))
            .clickable(indication = null, interactionSource = null) { onClose() },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(SheetBg)
                .clickable(indication = null, interactionSource = null) { }
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "A LA BANDEJA", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
                color = Color(0xFF5B6370),
            )
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(fontFamily = Outfit, fontSize = 18.sp, color = Charcoal, lineHeight = 24.sp),
                cursorBrush = SolidColor(Clay),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .border(2.dp, Charcoal, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .focusRequester(focus),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Mantén el + para grabar un audio", fontSize = 14.sp, color = Muted,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                PillButton("Guardar", filled = true, enabled = text.isNotBlank(), modifier = Modifier.width(128.dp)) {
                    save()
                }
            }
        }
    }
}

/** Pantalla mientras se graba una nota de voz con el + presionado. */
@Composable
fun RecordOverlay(recorder: VoiceRecorder) {
    if (!recorder.recording) return
    val levels = remember { mutableStateListOf<Float>().apply { repeat(26) { add(0.06f) } } }
    var elapsed by remember { mutableLongStateOf(0L) }
    LaunchedEffect(recorder.startedAt) {
        while (true) {
            elapsed = SystemClock.elapsedRealtime() - recorder.startedAt
            levels.removeAt(0)
            levels.add(recorder.level())
            delay(90)
        }
    }
    val cancelling = recorder.cancelling
    val light = Color(0xFFEDE9E2)
    val soft = Color(0xFFC9C4BC)

    Box(Modifier.fillMaxSize().background(Color(0xD9141618))) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                if (cancelling) "SUELTA PARA DESCARTAR" else "GRABANDO NOTA DE VOZ",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp,
                color = if (cancelling) Color(0xFFF2A58E) else soft,
            )
            Text(Fmt.mmss(elapsed), fontSize = 64.sp, lineHeight = 66.sp, fontWeight = FontWeight.SemiBold, color = light)
            Row(
                Modifier.height(52.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                levels.forEach { lv ->
                    Box(
                        Modifier.width(4.dp).height((6 + lv * 44).dp).clip(RoundedCornerShape(2.dp))
                            .background(if (cancelling) Color(0xFF6B717B) else Color(0xFFF2BFA2)),
                    )
                }
            }
            Text(
                "Suelta para guardar en la bandeja.\nDesliza a la izquierda para descartar.",
                fontSize = 17.sp, lineHeight = 24.sp, color = Color(0xFFDAD5CC), textAlign = TextAlign.Center,
            )
        }
    }
}
