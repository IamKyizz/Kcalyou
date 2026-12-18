package com.kyizz.kcalyou.ui.components

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyizz.kcalyou.ui.DayTotals
import com.kyizz.kcalyou.ui.theme.KcalTheme

/** Petite carte d'un macronutriment : anneau animé + grammage. */
@Composable
fun MacroCard(
    label: String,
    emoji: String,
    consumed: Int,
    target: Int,
    modifier: Modifier = Modifier,
    isProtein: Boolean = false,
    animationDelayMs: Int = 0
) {
    val progress = if (target > 0) consumed.toFloat() / target else 0f
    val animatedConsumed by animateIntAsState(consumed, tween(900), label = "macro")

    KcalCard(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = KcalTheme.colors.muted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Spacer(Modifier.height(10.dp))
        AnimatedRing(
            progress = progress,
            size = 62.dp,
            strokeWidth = 7.dp,
            isProtein = isProtein,
            animationDelayMs = animationDelayMs,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(text = emoji, fontSize = 20.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "$animatedConsumed",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text(
                text = " / ${target} g",
                style = MaterialTheme.typography.labelMedium,
                color = KcalTheme.colors.muted,
                maxLines = 1
            )
        }
    }
}

/** Les 3 cartes côte à côte : Protéines, Glucides, Lipides. */
@Composable
fun MacrosRow(
    totals: DayTotals,
    proteinesCibles: Int,
    glucidesCibles: Int,
    lipidesCibles: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MacroCard(
            label = "Protéines",
            emoji = "🍗",
            consumed = totals.proteines,
            target = proteinesCibles,
            isProtein = true,
            animationDelayMs = 100,
            modifier = Modifier.weight(1f)
        )
        MacroCard(
            label = "Glucides",
            emoji = "🍞",
            consumed = totals.glucides,
            target = glucidesCibles,
            animationDelayMs = 200,
            modifier = Modifier.weight(1f)
        )
        MacroCard(
            label = "Lipides",
            emoji = "🥑",
            consumed = totals.lipides,
            target = lipidesCibles,
            animationDelayMs = 300,
            modifier = Modifier.weight(1f)
        )
    }
}
