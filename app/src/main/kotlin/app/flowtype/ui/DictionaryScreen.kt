package app.flowtype.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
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
import app.flowtype.core.Snippet
import app.flowtype.core.VocabularyEntry
import app.flowtype.data.SettingsStore

@Composable
fun DictionaryScreen(settings: SettingsStore) {
    var words by remember { mutableStateOf(settings.vocabulary) }
    var snippets by remember { mutableStateOf(settings.snippets) }

    fun saveWords(next: List<VocabularyEntry>) {
        words = next
        settings.vocabulary = next
    }

    fun saveSnippets(next: List<Snippet>) {
        snippets = next
        settings.snippets = next
    }

    Page {
        Section("Your words") {
            Hint("Names and terms, spelled your way. Also used to help the recognizer hear them.")
            words.forEach { entry ->
                Item("${entry.spoken} → ${entry.written}") { saveWords(words - entry) }
            }
            PairForm("Heard as", "Write as") { spoken, written ->
                saveWords(words.filterNot { it.spoken.equals(spoken, true) } + VocabularyEntry(spoken, written))
            }
        }
        Section("Snippets") {
            Hint("Say the short phrase, get the long text. Snippets are never sent to AI cleanup.")
            snippets.forEach { snippet ->
                Item("${snippet.trigger} → ${snippet.expansion}") { saveSnippets(snippets - snippet) }
            }
            PairForm("When I say", "Type this") { trigger, expansion ->
                saveSnippets(snippets.filterNot { it.trigger.equals(trigger, true) } + Snippet(trigger, expansion))
            }
        }
    }
}

@Composable
private fun Item(label: String, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        TextButton(onClick = onRemove) { Text("Remove") }
    }
}

@Composable
private fun PairForm(first: String, second: String, onAdd: (String, String) -> Unit) {
    var a by remember { mutableStateOf("") }
    var b by remember { mutableStateOf("") }
    OutlinedTextField(value = a, onValueChange = { a = it }, label = { Text(first) }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = b, onValueChange = { b = it }, label = { Text(second) }, modifier = Modifier.fillMaxWidth())
    Button(
        enabled = a.isNotBlank() && b.isNotBlank(),
        onClick = {
            onAdd(a.trim(), b.trim())
            a = ""
            b = ""
        },
    ) { Text("Add") }
}
