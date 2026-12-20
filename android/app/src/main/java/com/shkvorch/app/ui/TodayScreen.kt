package com.shkvorch.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.AppTab
import com.shkvorch.app.data.AppViewModel
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe

@Composable
fun TodayScreen(
    vm: AppViewModel,
    onOpenRecipe: (Recipe) -> Unit,
    onMessage: (String) -> Unit
) {
    val state = vm.uiState
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
    ) {
        TopBar(onProfileClick = { vm.selectTab(AppTab.PROFILE) })
        Spacer(Modifier.height(4.dp))

        AppEyebrow(todayEyebrow(), color = Muted)
        Spacer(Modifier.height(9.dp))
        Text(
            text = "${greetingForNow()}.",
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 31.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.8).sp
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = "Один рецепт для обеда или ужина — и несколько идей, чтобы утро было вкусным.",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 12.5.sp,
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(24.dp))
        DailySection(vm = vm, onOpenRecipe = onOpenRecipe, onMessage = onMessage)

        Spacer(Modifier.height(25.dp))
        BreakfastSection(vm = vm, onOpenRecipe = onOpenRecipe)
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun DailySection(
    vm: AppViewModel,
    onOpenRecipe: (Recipe) -> Unit,
    onMessage: (String) -> Unit
) {
    val state = vm.uiState
    val recipe = vm.dailyRecipe(state.meal)
    val isFavorite = recipe.id in state.favorites

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppEyebrow("Блюдо дня")
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Обед или ужин?",
                    color = Ink,
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 23.sp,
                    lineHeight = 26.sp,
                    letterSpacing = (-0.45).sp
                )
            }
            MealSwitch(
                selected = state.meal,
                onSelect = vm::selectMeal
            )
        }
        Spacer(Modifier.height(12.dp))

        HeroCard(
            recipe = recipe,
            isFavorite = isFavorite,
            showKcal = state.showKcal,
            onOpen = { onOpenRecipe(recipe) },
            onFavorite = {
                val added = vm.toggleFavorite(recipe.id)
                onMessage(if (added) "Добавлено в избранное" else "Убрано из избранного")
            },
            onSwap = {
                vm.swapDaily(recipe.category)
                onMessage("На сегодня выбрано другое блюдо")
            }
        )
        Spacer(Modifier.height(9.dp))
        Row(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                Modifier
                    .padding(top = 5.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Tomato)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = "Подборка зависит от даты. Не подошло — нажмите кнопку обновления, и мы покажем другое блюдо.",
                color = Muted,
                fontFamily = AppSans,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
private fun MealSwitch(
    selected: MealCategory,
    onSelect: (MealCategory) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFFECE5D9))
            .padding(3.dp)
    ) {
        listOf(MealCategory.LUNCH to "Обед", MealCategory.DINNER to "Ужин").forEach { (meal, label) ->
            val active = selected == meal
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) CardColor else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(meal) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (active) Ink else Muted,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
private fun HeroCard(
    recipe: Recipe,
    isFavorite: Boolean,
    showKcal: Boolean,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onSwap: () -> Unit
) {
    val shape = RoundedCornerShape(27.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 14.dp,
                shape = shape,
                ambientColor = Color(0x303F2F1F),
                spotColor = Color(0x303F2F1F)
            )
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onOpen)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(228.dp)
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
                                0.0f to Color.Black.copy(alpha = 0.26f),
                                0.28f to Color.Transparent,
                                0.50f to Color.Black.copy(alpha = 0.04f),
                                1.0f to Color.Black.copy(alpha = 0.82f)
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SelectionChip()
                    Spacer(Modifier.weight(1f))
                    FavoriteIconButton(
                        isFavorite = isFavorite,
                        onClick = onFavorite
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 16.dp, end = 16.dp, bottom = 13.dp)
                ) {
                    Text(
                        text = "${recipe.category.label} · ${recipe.timeMinutes} минут".uppercase(),
                        color = Color.White.copy(alpha = 0.88f),
                        fontFamily = AppSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.2.sp,
                        lineHeight = 12.sp
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = recipe.heroTitle,
                        color = Color(0xFFFFFDF8),
                        fontFamily = AppSerif,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 26.sp,
                        lineHeight = 28.sp,
                        letterSpacing = (-0.65).sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 11.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroFacts(
                    time = recipe.timeMinutes,
                    servings = recipe.baseServings,
                    kcal = recipe.kcal,
                    showKcal = showKcal
                )
                Spacer(Modifier.weight(1f))
                RoundIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Заменить блюдо дня",
                    onClick = onSwap,
                    containerColor = PaperDeep,
                    iconTint = InkSoft,
                    size = 36.dp,
                    iconSize = 17.dp,
                    borderColor = Line
                )
                Spacer(Modifier.width(7.dp))
                RoundIconButton(
                    icon = Icons.Rounded.ArrowForward,
                    contentDescription = "Открыть рецепт",
                    onClick = onOpen,
                    containerColor = Ink,
                    iconTint = Paper,
                    size = 38.dp,
                    iconSize = 18.dp
                )
            }
        }
    }
}

@Composable
private fun SelectionChip() {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(CardColor.copy(alpha = 0.93f))
            .padding(horizontal = 11.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Tomato)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Выбор на сегодня",
            color = Ink,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            lineHeight = 11.sp
        )
    }
}

@Composable
private fun HeroFacts(
    time: Int,
    servings: Int,
    kcal: Int?,
    showKcal: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Fact(value = time.toString(), label = "мин")
        FactDot()
        Fact(value = servings.toString(), label = "порц.")
        if (showKcal && kcal != null) {
            FactDot()
            Fact(value = kcal.toString(), label = "ккал")
        }
    }
}

@Composable
private fun Fact(value: String, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = value,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 20.sp,
            letterSpacing = (-0.4).sp
        )
        Spacer(Modifier.width(3.dp))
        Text(
            text = label,
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.5.sp,
            lineHeight = 12.sp
        )
    }
}

@Composable
private fun FactDot() {
    Box(
        Modifier
            .size(3.dp)
            .clip(CircleShape)
            .background(Muted.copy(alpha = 0.5f))
    )
}

@Composable
private fun BreakfastSection(
    vm: AppViewModel,
    onOpenRecipe: (Recipe) -> Unit
) {
    val state = vm.uiState
    val breakfasts = vm.breakfastRecipes()

    Column {
        AppEyebrow("С утра пораньше")
        Spacer(Modifier.height(5.dp))
        Text(
            text = "Идеи для завтрака",
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 23.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.45).sp
        )
        Spacer(Modifier.height(10.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(breakfasts, key = { it.id }) { recipe ->
                BreakfastCard(
                    recipe = recipe,
                    showKcal = state.showKcal,
                    onOpen = { onOpenRecipe(recipe) }
                )
            }
        }

        Spacer(Modifier.height(7.dp))
        Row(
            modifier = Modifier
                .clickable(role = Role.Button) { vm.openBreakfastCatalog() }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Все завтраки · ${breakfasts.size}",
                color = Ink,
                fontFamily = AppSans,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                textDecoration = TextDecoration.Underline
            )
            Spacer(Modifier.width(5.dp))
            Icon(
                imageVector = Icons.Rounded.ArrowForward,
                contentDescription = null,
                tint = Ink,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun BreakfastCard(
    recipe: Recipe,
    showKcal: Boolean,
    onOpen: () -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val tag = recipe.tags.firstOrNull()?.replaceFirstChar { it.titlecase() } ?: ""
    var meta = tag
    if (showKcal && recipe.kcal != null) meta = "${recipe.kcal} ккал · $tag"

    Column(
        modifier = Modifier
            .width(174.dp)
            .shadow(
                elevation = 7.dp,
                shape = shape,
                ambientColor = Color(0x263F2F1F),
                spotColor = Color(0x263F2F1F)
            )
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Line, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 11.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.38f)
                .clip(RoundedCornerShape(16.dp))
        ) {
            Image(
                painter = painterResource(recipe.imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(CardColor.copy(alpha = 0.93f))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "${recipe.timeMinutes} мин",
                    color = Ink,
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    lineHeight = 11.sp
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = recipe.title,
            color = Ink,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.5.sp,
            lineHeight = 19.sp,
            letterSpacing = (-0.25).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .heightIn(min = 38.dp)
                .padding(horizontal = 3.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = meta,
            color = Muted,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 9.5.sp,
            lineHeight = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 3.dp)
        )
    }
}
