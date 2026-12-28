package com.kyizz.kcalyou.ui.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.ui.components.KcalCard
import com.kyizz.kcalyou.ui.mascot.Pierrot
import com.kyizz.kcalyou.ui.mascot.PierrotMascot
import com.kyizz.kcalyou.ui.mascot.PierrotMood
import com.kyizz.kcalyou.ui.theme.KcalTheme

/**
 * versionCode dont l'écran Nouveautés présente le contenu. À CHAQUE mise à jour : incrémenter
 * versionCode / versionName (app/build.gradle.kts), ajouter une entrée en tête de [Releases]
 * et mettre cette constante à jour : l'écran s'affichera une fois après la mise à jour.
 */
const val WHATS_NEW_VERSION = 8

private data class Feature(val emoji: String, val title: String, val description: String)

private data class Release(val code: Int, val name: String, val features: List<Feature>)

private val FeaturesV25 = listOf(
    Feature("🔬", "Des estimations plus honnêtes", "L'IA pèse chaque aliment séparément au lieu de donner un total « moyen », et l'app fait l'addition. Les portions supposées s'affichent avec le résultat : si l'une est fausse, tu le vois tout de suite."),
    Feature("🎯", "Un objectif calé sur ton corps", "Avec tes repas et 2 à 3 pesées par semaine, l'app mesure ta dépense réelle et corrige la formule petit à petit. La fiabilité de la mesure est affichée dans les réglages."),
    Feature("🏃", "Le sport n'est plus compté deux fois", "Ton niveau d'activité contient déjà tes séances habituelles : seul le sport en plus agrandit maintenant ton objectif du jour. Et les calories d'une séance ne comptent plus celles que tu aurais brûlées au repos."),
    Feature("🥑", "Des macros rééquilibrées", "Les lipides passent à environ 35 % des calories et les glucides redescendent, dans les repères de l'Anses. Tes objectifs sont recalculés, sauf si tu les as personnalisés."),
    Feature("🔔", "Des rappels qui s'effacent", "Repas noté ? Son rappel disparaît, même si tu as ouvert l'app sans passer par la notification. Les autres rappels restent."),
    Feature("💬", "${Pierrot.NAME} regarde ton assiette", "Il parle de ton dernier repas, de tes macros du jour, de ta semaine, de ton sport et de la tendance de ton poids, selon ton objectif à toi. Et il ne te demande plus de compenser après un écart.")
)

private val FeaturesV24 = listOf(
    Feature("🎅", "${Pierrot.NAME} s'habille pour les fêtes", "Bonnet de père Noël en décembre, chapeau de fête le 1er janvier, oreilles de lapin et œufs à Pâques, fleurs au printemps, serviette et parasol en été, feuilles mortes à l'automne… et quelques surprises (Chandeleur, Saint-Valentin, poisson d'avril, fête de la musique, Halloween)."),
    Feature("📋", "Dupliquer un repas", "Tu manges souvent la même chose ? Touche « Dupliquer un repas », choisis le jour puis le repas : il est recopié tel quel, sans repasser par l'IA. Le crayon reste là pour ajuster les quantités avant l'ajout.")
)

private val FeaturesV23 = listOf(
    Feature("🪨", "Un ${Pierrot.NAME} plus naturel", "Une vraie roche, avec des angles, des facettes et du grain. Ses humeurs sont plus expressives : yeux fermés quand il dort, fissures marquées quand il a faim, sourire gêné 😅 quand ça déborde un peu, colère qui craquelle en cas de gros excès, et fierté quand la série continue."),
    Feature("💬", "${Pierrot.NAME} a plus de choses à dire", "En haut de l'écran, il ne reste que sa bulle. Il t'y dit combien il te reste, ce qui manque en protéines, si tu dépasses, ce que ton sport t'a apporté… La réplique change toute seule, ou quand tu le touches.")
)

private val FeaturesV22 = listOf(
    Feature("🗓️", "Des rappels jour par jour", "Choisis une heure différente pour chaque jour (par exemple 12:30 le lundi, 13:30 le samedi). Touche un jour, règle l'heure, et applique-la en un geste à la semaine, au week-end ou à tous les jours."),
    Feature("🎯", "Des objectifs plus clairs", "Dans les réglages, « Objectifs quotidiens » montre les objectifs de ton accueil : choisis simplement entre Automatique et Personnalisés."),
    Feature("🧭", "Une visite guidée revue", "Elle présente maintenant ${Pierrot.NAME}, l'activité physique, la progression et les réglages. Relance-la depuis les réglages."),
    Feature("📂", "Des nouveautés mieux rangées", "Les notes des versions précédentes sont repliées : déplie-les si tu veux les relire.")
)

private val FeaturesV21 = listOf(
    Feature("🗣️", "${Pierrot.NAME} te parle", "Il s'installe tout en haut de l'écran : c'est lui qui t'accueille et commente ta journée dans sa bulle. Touche-le pour changer de réplique."),
    Feature("🍗", "Des objectifs de macros plus justes", "Protéines selon ton niveau d'activité : 1,5 g/kg maximum si tu es sédentaire, jusqu'à 2 g/kg si tu es très actif. Plus de glucides pour tout le monde (au moins 40 % des calories). Tes objectifs ont été recalculés automatiquement, sauf si tu les as personnalisés."),
    Feature("🎯", "Objectif atteint pile", "À 15 kcal près, l'anneau se remplit entièrement et se chevauche lui-même avec une ombre, sans changer de couleur."),
    Feature("🪨", "${Pierrot.NAME} moins écrasé", "En cas de gros excès, il reste bien un galet : un peu tassé, mais toujours en surchauffe.")
)

private val FeaturesV2 = listOf(
    Feature("🪨", "Voici ${Pierrot.NAME}, ta mascotte", "Il réagit à ta journée : endormi le matin, fier quand tu atteins ton objectif, en surchauffe si tu dépasses… Penche ton téléphone pour voir ses yeux rouler, et touche-le !"),
    Feature("✏️", "Tu valides avant d'ajouter", "Le résultat de l'IA s'affiche avant l'enregistrement. Un seul crayon pour corriger le nom, les calories et les macros d'un coup. Le crayon est aussi dans la fiche de chaque repas."),
    Feature("📝", "Ta saisie n'est plus perdue", "Fenêtre fermée par erreur ? Ta description, ta photo ou ton résultat sont gardés : il suffit de toucher « Reprendre »."),
    Feature("🔔", "Des rappels sur mesure", "Choisis l'heure et les jours de la semaine de chaque rappel de repas."),
    Feature("🏃", "L'activité physique compte", "Ajoute ton sport : l'IA estime les calories dépensées, et ce bonus élargit ton objectif dans l'anneau, en menthe."),
    Feature("⚖️", "Suis ta progression", "Poids, IMC, composition corporelle et courbe d'évolution, au même endroit."),
    Feature("🧹", "Une galerie qui reste propre", "Les photos choisies dans ta galerie sont nettoyées le lendemain : la copie de l'app est effacée, et l'original peut aller à la corbeille si tu confirmes."),
    Feature("💎", "Un anneau plus premium", "Dégradés de teintes voisines, dépassement qui se pose en arrondi sur l'objectif et rougit petit à petit."),
    Feature("⚙️", "Des réglages complets", "Thème, objectifs personnalisés, part du bonus sport, rappels intelligents…")
)

/** Historique des versions, la plus récente en premier. */
private val Releases = listOf(
    Release(8, "2.5", FeaturesV25),
    Release(7, "2.4.1", FeaturesV24),
    Release(5, "2.3", FeaturesV23),
    Release(4, "2.2", FeaturesV22),
    Release(3, "2.1", FeaturesV21),
    Release(2, "2.0", FeaturesV2)
)

/** Écran "Nouveautés" affiché une fois après la mise à jour vers la V2 (et accessible depuis les réglages). */
@Composable
fun WhatsNewScreen(onDone: () -> Unit) {
    val colors = KcalTheme.colors
    var taps by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(150.dp)
                    .clip(CircleShape)
                    .background(colors.selectedContainer)
                    .clickable { taps++ }
            ) {
                PierrotMascot(
                    mood = PierrotMood.OBJECTIF,
                    size = 130.dp,
                    tapCount = taps,
                    modifier = Modifier.clip(CircleShape)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Touche ${Pierrot.NAME} 👆",
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .padding(4.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text("Kcalyou ${Releases.first().name}", style = MaterialTheme.typography.displaySmall)
            Text(
                "Les nouveautés de cette mise à jour",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.muted,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            // Version en cours dépliée ; versions précédentes de la même version majeure repliées
            // (menu déroulant) ; les versions majeures antérieures ne sont plus affichées.
            val latest = Releases.first()
            val major = latest.name.substringBefore('.')
            latest.features.forEach { FeatureCard(it) }
            Releases.drop(1).filter { it.name.substringBefore('.') == major }.forEach { release ->
                var expanded by rememberSaveable(release.code) { mutableStateOf(false) }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        "Nouveautés de la version ${release.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${release.features.size}", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Replier" else "Déplier"
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column(Modifier.padding(top = 8.dp)) {
                        release.features.forEach { FeatureCard(it) }
                    }
                }
            }

            // Les humeurs de Pierrot
            Spacer(Modifier.height(10.dp))
            Text(
                "Les humeurs de ${Pierrot.NAME}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            PierrotMood.entries.chunked(4).forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    row.forEach { mood ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.cardBackground)
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                        ) {
                            PierrotMascot(mood = mood, size = 64.dp)
                            Text(
                                mood.label,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                color = colors.muted
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        Button(
            onClick = onDone,
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(vertical = 18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text("C'est parti !", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun FeatureCard(feature: Feature) {
    val colors = KcalTheme.colors
    KcalCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) { Text(feature.emoji, fontSize = 22.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(feature.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(feature.description, style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}