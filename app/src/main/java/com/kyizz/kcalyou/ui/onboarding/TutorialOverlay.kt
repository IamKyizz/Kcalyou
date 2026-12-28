package com.kyizz.kcalyou.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** Éléments du Dashboard mis en avant par la visite guidée. */
enum class TutorialTarget { PIERROT, CALORIES, MACROS, WEEK, MEALS, ACTIVITY, TOOLS }

data class TutorialStep(val target: TutorialTarget, val title: String, val message: String)

/**
 * Visite guidée du premier lancement (à mettre à jour à chaque version pour présenter les
 * nouveautés importantes, en restant courte).
 */
val TutorialSteps = listOf(
    TutorialStep(
        TutorialTarget.PIERROT,
        "Voici ${com.kyizz.kcalyou.ui.mascot.Pierrot.NAME} 🪨",
        "Ta mascotte : dans sa bulle, il te dit où tu en es (calories restantes, protéines, dépassement…) et il change d'humeur selon tes repas. Touche-le, penche ton téléphone pour voir ses yeux rouler, et guette ses tenues de saison 🎅"
    ),
    TutorialStep(
        TutorialTarget.CALORIES,
        "Tes calories du jour 🔥",
        "L'anneau se remplit à chaque repas : ambre en dessous de l'objectif, vert quand il est atteint, puis de plus en plus rouge si tu dépasses."
    ),
    TutorialStep(
        TutorialTarget.MACROS,
        "Tes macros",
        "Protéines, glucides et lipides ont chacun leur anneau. Les protéines restent vertes même au-delà de l'objectif."
    ),
    TutorialStep(
        TutorialTarget.WEEK,
        "Ta semaine",
        "Chaque mini-anneau résume une journée. Touche un jour pour revoir son historique."
    ),
    TutorialStep(
        TutorialTarget.MEALS,
        "Ajoute un repas ➕",
        "Photo, texte ou voix : l'IA pèse chaque aliment et te montre les portions qu'elle a supposées. Tu vérifies avant l'ajout et corriges tout d'un coup au crayon. Déjà mangé la même chose ? « Dupliquer un repas » le recopie sans l'IA."
    ),
    TutorialStep(
        TutorialTarget.ACTIVITY,
        "Du sport ? 🏃",
        "Ajoute ton activité ici : l'IA estime les calories dépensées. Ton sport habituel est déjà compris dans ton objectif : seul le surplus l'agrandit (la partie menthe de l'anneau)."
    ),
    TutorialStep(
        TutorialTarget.TOOLS,
        "Progression et réglages",
        "⚖️ Ton poids, ta composition et ta courbe : pèse-toi 2 à 3 fois par semaine, ton objectif s'ajustera à ta dépense réelle. ⚙️ Tes rappels de repas, tes objectifs et le thème de l'app."
    )
)

/** Positions (coordonnées racine) des éléments ciblés, alimentées par [tutorialTarget]. */
@Stable
class TutorialTargetsState {
    val bounds = mutableStateMapOf<TutorialTarget, Rect>()
}

@Composable
fun rememberTutorialTargetsState(): TutorialTargetsState = remember { TutorialTargetsState() }

/** Enregistre la position d'un élément du Dashboard pour la visite guidée. */
fun Modifier.tutorialTarget(state: TutorialTargetsState, target: TutorialTarget): Modifier =
    this.onGloballyPositioned { coordinates ->
        state.bounds[target] = coordinates.boundsInRoot()
    }

/**
 * Overlay de la visite guidée : voile sombre percé autour de l'élément ciblé (animé d'un élément
 * à l'autre) et bulle explicative avec "Passer" / "Suivant". Bloque les interactions dessous.
 */
@Composable
fun TutorialOverlay(
    stepIndex: Int,
    targets: TutorialTargetsState,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val step = TutorialSteps[stepIndex.coerceIn(0, TutorialSteps.lastIndex)]
    val isLast = stepIndex >= TutorialSteps.lastIndex
    val density = LocalDensity.current

    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(Size.Zero) }
    var bubbleHeight by remember { mutableStateOf(0) }

    val paddingPx = with(density) { 8.dp.toPx() }
    val rawTarget = targets.bounds[step.target]
    val targetRect = rawTarget?.let {
        Rect(
            left = it.left - overlayOrigin.x - paddingPx,
            top = it.top - overlayOrigin.y - paddingPx,
            right = it.right - overlayOrigin.x + paddingPx,
            bottom = it.bottom - overlayOrigin.y + paddingPx
        )
    }
    val animatedRect by animateRectAsState(
        targetValue = targetRect ?: Rect(
            overlaySize.width / 2f, overlaySize.height / 2f,
            overlaySize.width / 2f, overlaySize.height / 2f
        ),
        animationSpec = tween(450),
        label = "tutorialHole"
    )

    BackHandler(onBack = onSkip)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                overlayOrigin = it.positionInRoot()
                overlaySize = Size(it.size.width.toFloat(), it.size.height.toFloat())
            }
            // Absorbe tous les gestes : le Dashboard n'est pas utilisable pendant la visite.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        val cornerPx = with(density) { 26.dp.toPx() }
        val strokePx = with(density) { 2.dp.toPx() }
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        ) {
            drawRect(Color.Black.copy(alpha = 0.66f))
            if (animatedRect.width > 1f) {
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = animatedRect.topLeft,
                    size = animatedRect.size,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    blendMode = BlendMode.Clear
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = animatedRect.topLeft,
                    size = animatedRect.size,
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = strokePx)
                )
            }
        }

        // Bulle : sous la cible si elle est dans la moitié haute, au-dessus sinon.
        val gapPx = with(density) { 16.dp.toPx() }
        val marginPx = with(density) { 24.dp.toPx() }
        val bubbleY: Float = when {
            targetRect == null -> (overlaySize.height - bubbleHeight) / 2f
            targetRect.center.y < overlaySize.height / 2f ->
                (targetRect.bottom + gapPx).coerceAtMost(overlaySize.height - bubbleHeight - marginPx)
            else -> (targetRect.top - gapPx - bubbleHeight).coerceAtLeast(marginPx)
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .offset { IntOffset(0, bubbleY.roundToInt()) }
                .onSizeChanged { bubbleHeight = it.height }
                .align(Alignment.TopStart)
        ) {
            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(250)).togetherWith(fadeOut(tween(150))) },
                label = "tutorialBubble"
            ) { current ->
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "${TutorialSteps.indexOf(current) + 1} / ${TutorialSteps.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(text = current.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!isLast) {
                            TextButton(onClick = onSkip) { Text("Passer") }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(onClick = onNext, shape = RoundedCornerShape(20.dp)) {
                            Text(if (isLast) "C'est compris !" else "Suivant")
                        }
                    }
                }
            }
        }
    }
}
