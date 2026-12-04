package com.omararbulu.omlauncher

import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

data class Habit(val id: Long, val label: String, val moment: Int)

object Moments {
    val names = listOf("Mañana", "Tarde", "Noche")

    /** Mañana 5:30–12:00, tarde 12:00–18:30, noche 18:30–5:30 (los mismos cortes del paisaje). */
    fun of(now: LocalDateTime): Int {
        val m = now.hour * 60 + now.minute
        return when (m) {
            in 330 until 720 -> 0
            in 720 until 1110 -> 1
            else -> 2
        }
    }

    /** El momento actual primero, luego los demás en orden del día. */
    fun order(current: Int): List<Int> = listOf(current) + (0..2).filter { it != current }
}

/** Hábitos y marcas del día. Las marcas se reinician cada día. */
class HabitStore(context: Context) {
    private val sp = context.getSharedPreferences("om_habits", Context.MODE_PRIVATE)
    var habits by mutableStateOf(load()); private set
    var done by mutableStateOf(readDone()); private set
    private var doneDate = sp.getString("doneDate", "") ?: ""

    fun ensureDay(date: LocalDate) {
        val key = date.toString()
        if (key == doneDate) return
        doneDate = key
        done = emptySet()
        saveDone()
    }

    fun toggle(id: Long) {
        ensureDay(LocalDate.now())
        done = if (id in done) done - id else done + id
        saveDone()
    }

    fun add(label: String, moment: Int) {
        val t = label.trim()
        if (t.isEmpty()) return
        habits = habits + Habit(System.currentTimeMillis(), t, moment)
        save()
    }

    fun update(id: Long, label: String, moment: Int) {
        val t = label.trim()
        if (t.isEmpty()) return
        habits = habits.map { if (it.id == id) it.copy(label = t, moment = moment) else it }
        save()
    }

    fun remove(id: Long) {
        habits = habits.filterNot { it.id == id }
        done = done - id
        save()
        saveDone()
    }

    private fun readDone(): Set<Long> =
        (sp.getString("done", "") ?: "").split(",").mapNotNull { it.toLongOrNull() }.toSet()

    private fun saveDone() {
        sp.edit().putString("doneDate", doneDate).putString("done", done.joinToString(",")).apply()
    }

    private fun load(): List<Habit> = runCatching {
        val arr = JSONArray(sp.getString("habits", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Habit(o.getLong("id"), o.getString("label"), o.optInt("moment", 0).coerceIn(0, 2))
        }
    }.getOrDefault(emptyList())

    private fun save() {
        val arr = JSONArray()
        habits.forEach { arr.put(JSONObject().put("id", it.id).put("label", it.label).put("moment", it.moment)) }
        sp.edit().putString("habits", arr.toString()).apply()
    }
}

private class HabitEdit(val habit: Habit?, val moment: Int)

/** Cuarta página: hábitos de mañana, tarde y noche. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitsScreen(paper: Paper, now: LocalDateTime, store: HabitStore) {
    val ink = paper.ink
    val haptic = LocalHapticFeedback.current
    val current = Moments.of(now)
    val habits = store.habits
    val done = store.done
    val doneCount = habits.count { it.id in done }
    var editing by remember { mutableStateOf<HabitEdit?>(null) }

    Box(Modifier.fillMaxSize().background(paper.overlay)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 36.dp, bottom = 72.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Hábitos", fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp, color = ink.main,
                    )
                    val summary = if (habits.isEmpty()) "" else " · $doneCount de ${habits.size} hechos hoy"
                    Text(
                        Fmt.dayMonth(now.toLocalDate()) + summary,
                        fontSize = 15.sp, fontWeight = FontWeight.Medium, color = paper.muted,
                    )
                    if (habits.isEmpty()) {
                        Text(
                            "Agrega tus hábitos en cada momento del día. Tócalos para marcarlos; las marcas se reinician cada día.",
                            fontSize = 15.sp, lineHeight = 21.sp, color = paper.muted,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                }
            }

            Moments.order(current).forEach { moment ->
                val list = habits.filter { it.moment == moment }
                item(key = "title$moment") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        val title = Moments.names[moment] + if (moment == current) " · ahora" else ""
                        Text(
                            title.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp, color = paper.muted, modifier = Modifier.weight(1f),
                        )
                        if (list.isNotEmpty()) {
                            Text(
                                "${list.count { it.id in done }} de ${list.size}",
                                fontSize = 13.sp, fontWeight = FontWeight.Medium, color = paper.muted,
                            )
                        }
                    }
                }
                list.forEach { habit ->
                    item(key = habit.id) {
                        HabitRow(
                            habit = habit,
                            checked = habit.id in done,
                            paper = paper,
                            onToggle = { store.toggle(habit.id) },
                            onEdit = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                editing = HabitEdit(habit, habit.moment)
                            },
                        )
                    }
                }
                item(key = "add$moment") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { editing = HabitEdit(null, moment) }
                            .padding(bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PlusIcon(paper.muted, Modifier.size(22.dp))
                        Text("Agregar", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = paper.muted)
                    }
                }
            }
        }

        PageDots(
            active = 3, color = ink.main,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp),
        )
    }

    editing?.let { edit ->
        HabitDialog(
            initialLabel = edit.habit?.label ?: "",
            initialMoment = edit.moment,
            isNew = edit.habit == null,
            onDismiss = { editing = null },
            onSave = { label, moment ->
                val h = edit.habit
                if (h == null) store.add(label, moment) else store.update(h.id, label, moment)
                editing = null
            },
            onDelete = {
                edit.habit?.let { store.remove(it.id) }
                editing = null
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitRow(habit: Habit, checked: Boolean, paper: Paper, onToggle: () -> Unit, onEdit: () -> Unit) {
    val ink = paper.ink
    val ring = if (checked) paper.muted else ink.main
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(onClick = onToggle, onLongClick = onEdit)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) paper.muted else Color.Transparent)
                .border(2.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) CheckIcon(if (ink.light) Charcoal else Color.White, Modifier.size(13.dp))
        }
        Text(
            habit.label,
            fontSize = 17.sp, lineHeight = 23.sp,
            fontWeight = if (checked) FontWeight.Normal else FontWeight.Medium,
            color = if (checked) paper.muted else ink.main,
            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
        )
    }
}

@Composable
private fun HabitDialog(
    initialLabel: String,
    initialMoment: Int,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
    onDelete: () -> Unit,
) {
    var label by remember { mutableStateOf(initialLabel) }
    var moment by remember { mutableStateOf(initialMoment) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SheetBg,
        title = {
            Text(if (isNew) "Nuevo hábito" else "Editar hábito", fontFamily = Outfit, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = Outfit, fontSize = 17.sp, color = Charcoal),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SheetChip).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Moments.names.forEachIndexed { i, name ->
                        val on = i == moment
                        Box(
                            Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (on) Charcoal else Color.Transparent)
                                .clickable { moment = i },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                name, fontFamily = Outfit, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                                color = if (on) Color.White else Charcoal,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(label, moment) }, enabled = label.isNotBlank()) {
                Text("Guardar", fontFamily = Outfit, color = Charcoal)
            }
        },
        dismissButton = {
            if (isNew) {
                TextButton(onClick = onDismiss) { Text("Cancelar", fontFamily = Outfit, color = Charcoal) }
            } else {
                TextButton(onClick = onDelete) { Text("Eliminar", fontFamily = Outfit, color = Clay) }
            }
        },
    )
}
