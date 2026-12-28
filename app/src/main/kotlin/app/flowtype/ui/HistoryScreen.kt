package app.flowtype.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.flowtype.data.Dictation
import app.flowtype.data.HistoryStore
import app.flowtype.util.copyText

@Composable
fun HistoryScreen(history: HistoryStore, resumes: Int) {
    var query by remember { mutableStateOf("") }
    var changes by remember { mutableIntStateOf(0) }
    var confirmClear by remember { mutableStateOf(false) }
    val items = remember(query, changes, resumes) { history.recent(query) }

    LazyColumn(Modifier.padding(SPACE), verticalArrangement = Arrangement.spacedBy(SPACE)) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search history") },
                modifier = Modifier.fillMaxWidth(),
            )
            Row {
                TextButton(onClick = { changes++ }) { Text("Refresh") }
                TextButton(onClick = { confirmClear = true }, enabled = items.isNotEmpty()) { Text("Clear all") }
            }
            if (items.isEmpty()) Hint("Nothing here yet. Dictations are kept on this phone only.")
        }
        items(items, key = { it.id }) { item ->
            Entry(item) {
                history.delete(item.id)
                changes++
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete all history?") },
            text = { Text("This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    history.clear()
                    confirmClear = false
                    changes++
                }) { Text("Delete all") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Keep") } },
        )
    }
}

@Composable
private fun Entry(item: Dictation, onDelete: () -> Unit) {
    val context = LocalContext.current
    var showRaw by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(SPACE), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (showRaw) item.raw else item.text)
            Hint(listOfNotNull(DateUtils.getRelativeTimeSpanString(item.createdAt).toString(), item.app).joinToString(" · "))
            Row {
                TextButton(onClick = { context.copyText(if (showRaw) item.raw else item.text) }) { Text("Copy") }
                TextButton(onClick = { showRaw = !showRaw }) { Text(if (showRaw) "Cleaned" else "As heard") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
