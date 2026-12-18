package com.kyizz.kcalyou.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.theme.CardShape
import com.kyizz.kcalyou.ui.theme.KcalTheme
import com.kyizz.kcalyou.util.formatThousands

/**
 * Carte style CalAI : coins 24 dp, fond blanc (clair) / élevé (sombre),
 * bordure subtile et ombre douce pour un léger relief.
 */
@Composable
fun KcalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = KcalTheme.colors
    val base = modifier
        .shadow(
            elevation = if (colors.isDark) 0.dp else 8.dp,
            shape = CardShape,
            ambientColor = Color.Black.copy(alpha = 0.05f),
            spotColor = Color.Black.copy(alpha = 0.08f)
        )
        .clip(CardShape)
        .background(colors.cardBackground)
        .border(width = 1.dp, color = colors.cardBorder, shape = CardShape)
    val clickableModifier = if (onClick != null) base.clickable(onClick = onClick) else base

    Column(modifier = clickableModifier.padding(contentPadding), content = content)
}

/** "2 720" avec espace insécable fine, à la française. */
fun formatKcal(value: Int): String = value.formatThousands()
