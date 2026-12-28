package com.kyizz.kcalyou.ui.apikey

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.data.ai.ApiKeyStore
import com.kyizz.kcalyou.ui.ApiKeyUiState
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.mascot.Pierrot
import com.kyizz.kcalyou.ui.mascot.PierrotMascot
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import com.kyizz.kcalyou.ui.theme.KcalTheme

const val API_KEY_URL = "https://aistudio.google.com/apikey"

private val Steps = listOf(
    "Ouvre Google AI Studio avec le bouton ci-dessous et connecte-toi à ton compte Google (Google demande d'avoir 18 ans).",
    "Accepte les conditions si on te les montre, puis touche « Créer une clé API » (« Create API key »). Si on te demande un projet, laisse celui proposé ou crées-en un.",
    "Ouvre la clé et touche « Copier » (« Copy key »). La liste n'en montre qu'un bout : il faut la clé entière.",
    "Reviens ici et touche l'icône 📋 du champ ci-dessous pour coller ta clé."
)

/**
 * Ajout de la clé API Gemini, avec le tutoriel. Étape obligatoire tant qu'il n'y a pas de clé
 * ([onBack] null) ; depuis les réglages, sert à remplacer la clé.
 */
@Composable
fun ApiKeyScreen(
    state: ApiKeyUiState,
    currentKey: String,
    onSave: (key: String, force: Boolean) -> Unit,
    onEdit: () -> Unit,
    onBack: (() -> Unit)?
) {
    val colors = KcalTheme.colors
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var text by rememberSaveable { mutableStateOf("") }
    var linkFailed by rememberSaveable { mutableStateOf(false) }
    val canSave = ApiKeyStore.looksComplete(text) && !state.isChecking

    if (onBack != null) BackHandler { onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .systemBarsPadding()
            .imePadding()
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(4.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PierrotMascot(mood = PierrotMood.RYTHME, size = 84.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    if (onBack == null) "Dernière étape : ta clé Gemini" else "Ta clé Gemini",
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                if (currentKey.isEmpty()) {
                    "C'est elle qui permet à l'IA d'analyser tes repas. Tu la crées gratuitement chez Google, en deux minutes, une seule fois : les mises à jour de l'app la gardent."
                } else {
                    "Clé enregistrée : ${ApiKeyStore.masked(currentKey)}. Colle une nouvelle clé pour la remplacer."
                },
                style = MaterialTheme.typography.bodyLarge,
                color = colors.muted
            )
            Spacer(Modifier.height(20.dp))

            KcalCard(contentPadding = PaddingValues(16.dp)) {
                Steps.forEachIndexed { index, step ->
                    if (index > 0) Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(colors.selectedContainer)
                        ) {
                            Text("${index + 1}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(step, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(16.dp))
                FilledTonalButton(
                    onClick = { linkFailed = runCatching { uriHandler.openUri(API_KEY_URL) }.isFailure },
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ouvrir Google AI Studio") }
                if (linkFailed) {
                    Text(
                        "Aucun navigateur trouvé. L'adresse : aistudio.google.com/apikey",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it.take(300)
                    onEdit()
                },
                label = { Text("Clé API Gemini") },
                singleLine = true,
                isError = state.error != null,
                enabled = !state.isChecking,
                trailingIcon = {
                    IconButton(
                        enabled = !state.isChecking,
                        onClick = {
                            readClipboard(context)?.let {
                                text = ApiKeyStore.clean(it).take(300)
                                onEdit()
                            }
                        }
                    ) { Icon(Icons.Rounded.ContentPaste, contentDescription = "Coller la clé") }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(text, false) }),
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.cardBackground,
                    unfocusedContainerColor = colors.cardBackground
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (state.error != null) {
                Spacer(Modifier.height(6.dp))
                Text(state.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (state.canForce) {
                TextButton(onClick = { onSave(text, true) }) { Text("Enregistrer sans vérifier") }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "🔒 Ta clé reste sur ce téléphone et n'est envoyée qu'à Google, avec les repas que tu analyses. Ne la partage avec personne, même pas ${Pierrot.NAME}.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted
            )
        }

        Button(
            onClick = { onSave(text, false) },
            enabled = canSave,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            if (state.isChecking) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Vérification…", style = MaterialTheme.typography.titleMedium)
            } else {
                Text("Vérifier et enregistrer", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun readClipboard(context: Context): String? =
    context.getSystemService(ClipboardManager::class.java)
        ?.primaryClip
        ?.takeIf { it.itemCount > 0 }
        ?.getItemAt(0)
        ?.coerceToText(context)
        ?.toString()
        ?.takeIf { it.isNotBlank() }
