package com.kyizz.kcalyou.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kyizz.kcalyou.ui.theme.KcalTheme

/** Garde uniquement les chiffres et un seul séparateur décimal (virgule ou point). */
fun filterDecimal(input: String, maxLength: Int = 6, allowDecimal: Boolean = true): String {
    var separatorSeen = false
    return input.filter { c ->
        when {
            c.isDigit() -> true
            allowDecimal && (c == ',' || c == '.') && !separatorSeen -> {
                separatorSeen = true
                true
            }
            else -> false
        }
    }.take(maxLength)
}

/** Lit un décimal saisi à la française ("72,5"). */
fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

/** Champ numérique avec unité (kg, %, cm…) et message d'erreur. */
@Composable
fun UnitTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    unit: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    errorText: String? = null,
    allowDecimal: Boolean = true,
    placeholder: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(filterDecimal(it, allowDecimal = allowDecimal)) },
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        suffix = { Text(unit) },
        singleLine = true,
        isError = isError,
        supportingText = if (isError && errorText != null) {
            { Text(errorText) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = ImeAction.Next
        ),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = KcalTheme.colors.cardBackground,
            unfocusedContainerColor = KcalTheme.colors.cardBackground,
            errorContainerColor = KcalTheme.colors.cardBackground
        ),
        textStyle = MaterialTheme.typography.titleMedium,
        modifier = modifier.fillMaxWidth()
    )
}
