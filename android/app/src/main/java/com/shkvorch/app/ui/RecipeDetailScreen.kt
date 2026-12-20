package com.shkvorch.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.Ingredient
import com.shkvorch.app.data.Recipe
import com.shkvorch.app.domain.RecipeRules

@Composable
fun RecipeDetailScreen(
    recipe: Recipe,
    isFavorite: Boolean,
    showKcal: Boolean,
    onBack: () -> Unit,
    onFavorite: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()
    var servings by rememberSaveable(recipe.id) { mutableStateOf(recipe.baseServings) }
    val maxServings = remember(recipe.id) { maxOf(8, recipe.baseServings) }
    val checked = remember(recipe.id) {
        mutableStateListOf<Boolean>().apply {
            repeat(recipe.ingredients.size) { add(false) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Paper)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(282.dp)
            ) {
                Image(
                    painter = painterResource(recipe.imageRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.34f),
                                0.25f to Color.Transparent,
                                0.64f to Color.Transparent,
                                1.0f to Color.Black.copy(alpha = 0.26f)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RoundIconButton(
                        icon = Icons.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        onClick = onBack,
                        containerColor = CardColor.copy(alpha = 0.94f)
                    )
                    FavoriteIconButton(
                        isFavorite = isFavorite,
                        onClick = onFavorite
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset(y = (-28).dp)
                    .clip(RoundedCornerShape(topStart = 29.dp, topEnd = 29.dp))
                    .background(Paper)
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    TagPill(
                        text = recipe.category.label.uppercase(),
                        background = TomatoSoft,
                        foreground = TomatoDark
                    )
                    TagPill(
                        text = (recipe.tags.firstOrNull() ?: "").replaceFirstChar { it.titlecase() }.uppercase(),
                        background = OliveSoft,
                        foreground = Olive
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = recipe.title,
                    color = Ink,
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 31.sp,
                    lineHeight = 33.sp,
                    letterSpacing = (-0.9).sp
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = recipe.description,
                    color = InkSoft,
                    fontFamily = AppSans,
                    fontSize = 12.8.sp,
                    lineHeight = 21.sp
                )
                Spacer(Modifier.height(18.dp))

                StatStrip(recipe = recipe, showKcal = showKcal)
                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ингредиенты",
                        color = Ink,
                        fontFamily = AppSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.weight(1f)
                    )
                    ServingsControl(
                        servings = servings,
                        maxServings = maxServings,
                        onDecrease = { servings = (servings - 1).coerceAtLeast(1) },
                        onIncrease = { servings = (servings + 1).coerceAtMost(maxServings) }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column {
                    recipe.ingredients.forEachIndexed { index, ingredient ->
                        IngredientRow(
                            ingredient = ingredient,
                            amount = RecipeRules.formatAmount(recipe, ingredient, servings),
                            checked = checked[index],
                            onToggle = { checked[index] = !checked[index] }
                        )
                        if (index != recipe.ingredients.lastIndex) AppDivider()
                    }
                }

                Spacer(Modifier.height(23.dp))
                Text(
                    text = "Приготовление",
                    color = Ink,
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.4).sp
                )
                Spacer(Modifier.height(11.dp))
                Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
                    recipe.steps.forEachIndexed { index, step ->
                        StepRow(number = index + 1, text = step)
                    }
                }

                recipe.tip?.let { tip ->
                    Spacer(Modifier.height(23.dp))
                    TipCard(tip = tip)
                }

                Spacer(Modifier.height(19.dp))
                SourceBox(
                    sourceName = recipe.sourceName,
                    onOpenSource = { runCatching { uriHandler.openUri(recipe.sourceUrl) } }
                )

                Spacer(Modifier.height(138.dp))
            }
        }

        DetailActionBar(
            isFavorite = isFavorite,
            onFavorite = onFavorite,
            onOpenSource = { runCatching { uriHandler.openUri(recipe.sourceUrl) } },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun TagPill(text: String, background: Color, foreground: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(background)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = foreground,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
            lineHeight = 11.sp
        )
    }
}

@Composable
private fun StatStrip(recipe: Recipe, showKcal: Boolean) {
    Column {
        AppDivider(color = LineStrong)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatCell(
                value = recipe.timeMinutes.toString(),
                label = "минут",
                modifier = Modifier.weight(1f)
            )
            StatSeparator()
            StatCell(
                value = recipe.baseServings.toString(),
                label = RecipeRules.pluralWord(recipe.baseServings, "порция", "порции", "порций"),
                modifier = Modifier.weight(1f)
            )
            val kcal = recipe.kcal
            if (showKcal && kcal != null) {
                StatSeparator()
                StatCell(
                    value = kcal.toString(),
                    label = "ккал / порция",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        AppDivider(color = LineStrong)
    }
}

@Composable
private fun StatSeparator() {
    Box(
        Modifier
            .width(1.dp)
            .height(38.dp)
            .background(Line)
    )
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.4).sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = label.uppercase(),
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 8.5.sp,
            letterSpacing = 0.7.sp,
            lineHeight = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ServingsControl(
    servings: Int,
    maxServings: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFFEEE7DB))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = servings > 1, role = Role.Button, onClick = onDecrease),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Уменьшить количество порций",
                tint = Ink.copy(alpha = if (servings > 1) 1f else 0.3f),
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = RecipeRules.plural(servings, "порция", "порции", "порций"),
            color = InkSoft,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = servings < maxServings, role = Role.Button, onClick = onIncrease),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Увеличить количество порций",
                tint = Ink.copy(alpha = if (servings < maxServings) 1f else 0.3f),
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun IngredientRow(
    ingredient: Ingredient,
    amount: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (checked) Olive else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (checked) Olive else Color(0xFFB9AFA0),
                    shape = RoundedCornerShape(6.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color(0xFFFFFDF8),
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = ingredient.name,
            color = if (checked) Muted else Ink,
            fontFamily = AppSans,
            fontSize = 12.3.sp,
            lineHeight = 18.sp,
            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = amount,
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(CardColor)
                .border(1.dp, LineStrong, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number.toString().padStart(2, '0'),
                color = TomatoDark,
                fontFamily = AppSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.width(11.dp))
        Text(
            text = text,
            color = InkSoft,
            fontFamily = AppSans,
            fontSize = 12.5.sp,
            lineHeight = 20.5.sp,
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun TipCard(tip: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OliveSoft)
            .padding(start = 13.dp, end = 13.dp, top = 13.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(25.dp)
                .clip(CircleShape)
                .background(Olive.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Eco,
                contentDescription = null,
                tint = Olive,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "СОВЕТ",
                color = Olive,
                fontFamily = AppSans,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 1.15.sp,
                lineHeight = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = tip,
                color = Color(0xFF304E39),
                fontFamily = AppSans,
                fontSize = 11.5.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun SourceBox(sourceName: String, onOpenSource: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, LineStrong, RoundedCornerShape(18.dp))
            .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 11.dp)
    ) {
        Text(
            text = "ИСТОЧНИК",
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 1.2.sp,
            lineHeight = 12.sp
        )
        Spacer(Modifier.height(5.dp))
        Row(
            modifier = Modifier.clickable(role = Role.Button, onClick = onOpenSource),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sourceName,
                color = Ink,
                fontFamily = AppSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textDecoration = TextDecoration.Underline
            )
            Spacer(Modifier.width(5.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(13.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Рецепт адаптирован для приложения. Ссылка откроется в браузере.",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 9.5.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun DetailActionBar(
    isFavorite: Boolean,
    onFavorite: () -> Unit,
    onOpenSource: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Paper.copy(alpha = 0f),
                        Paper.copy(alpha = 0.95f),
                        Paper
                    )
                )
            )
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 17.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FavoriteIconButton(
            isFavorite = isFavorite,
            onClick = onFavorite,
            containerColor = CardColor,
            size = 48.dp,
            iconSize = 20.dp,
            borderColor = LineStrong
        )
        Spacer(Modifier.width(9.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Ink)
                .clickable(role = Role.Button, onClick = onOpenSource)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Открыть источник",
                color = Paper,
                fontFamily = AppSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                tint = Paper,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
