package com.shkvorch.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shkvorch.app.data.PhotoCredit
import com.shkvorch.app.data.RecipesData
import com.shkvorch.app.domain.RecipeRules

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    recipeCount: Int,
    usingSeedFallback: Boolean,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 29.dp, topEnd = 29.dp),
        containerColor = Color(0xFFFBF7EF),
        contentColor = Ink
    ) {
        AboutSheetContent(
            recipeCount = recipeCount,
            usingSeedFallback = usingSeedFallback,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun AboutSheetContent(
    recipeCount: Int,
    usingSeedFallback: Boolean,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var showSources by rememberSaveable { mutableStateOf(false) }
    var showCredits by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 27.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                AppEyebrow("ШКВОРЧ")
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "О приложении",
                    color = Ink,
                    fontFamily = AppSerif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 25.sp,
                    lineHeight = 28.sp,
                    letterSpacing = (-0.6).sp
                )
            }
            RoundIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Закрыть",
                onClick = onDismiss,
                containerColor = PaperDeep,
                size = 32.dp,
                iconSize = 15.dp
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            text = "«Шкворч» — спокойный помощник в ежедневной еде. Сейчас в базе ${RecipeRules.plural(recipeCount, "рецепт", "рецепта", "рецептов")}: блюдо дня, быстрый каталог и подборка на каждый день. " +
                if (usingSeedFallback) {
                    "Показаны встроенные демо-рецепты, полная база загружается с GitHub."
                } else {
                    "Полная база кэшируется на устройстве и работает без интернета."
                },
            color = InkSoft,
            fontFamily = AppSans,
            fontSize = 12.5.sp,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeatureTile(recipeCount.toString(), "рецептов в базе", Modifier.weight(1f))
            FeatureTile("5", "идей для завтрака каждый день", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeatureTile("14", "дней без повторов подборки", Modifier.weight(1f))
            FeatureTile("0", "регистраций и аккаунтов", Modifier.weight(1f))
        }

        AboutHeading("Как всё устроено")
        AboutBullet("Рецепты адаптированы из открытых публикаций; у каждого есть ссылка на первоисточник.")
        AboutBullet("Блюдо дня не повторяется 14 дней: перед выбором исключаются рецепты, показанные за последние 14 дней. Ручные замены тоже учитываются в истории.")
        AboutBullet("Пять идей завтрака выбираются каждый день из быстрых рецептов до 20 минут.")
        AboutBullet("База загружается по HTTPS с GitHub и хранится в локальной БД Room. Без сети доступен кэш или 12 встроенных демо-рецептов.")
        AboutBullet("Если фото рецепта нет или оно не загрузилось, показывается тёплая заглушка с иконкой категории; во время загрузки — мягкий шиммер.")
        AboutBullet("Избранное и настройки хранятся на устройстве. Приложение не требует регистрации.")

        AboutHeading("Данные и лицензии")
        Text(
            text = "Каталог собран из открытого датасета chipslays/russian-recipes-parser (в README заявлена MIT-лицензия). Исходные публикации были на vkuso.ru; этот сайт сейчас не открывается, поэтому ссылки ведут на запись в датасете и на исходный URL. Тексты очищены и адаптированы. Фото импортированных рецептов подбираются через Wikimedia Commons API; если подходящего файла нет, показывается заглушка. Автор и лицензия — на странице файла в Commons (поле imagePageUrl в данных). Перед публикацией проверьте права на тексты и добавьте атрибуцию фотографий.",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 10.5.sp,
            lineHeight = 17.sp
        )
        Spacer(Modifier.height(9.dp))
        Text(
            text = "chipslays/russian-recipes-parser",
            color = TomatoDark,
            fontFamily = AppSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            lineHeight = 16.sp,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.clickable(role = Role.Button) {
                runCatching { uriHandler.openUri("https://github.com/chipslays/russian-recipes-parser") }
            }
        )
        Spacer(Modifier.height(9.dp))

        ExpandableSection(
            title = "Встроенные демо-рецепты и источники",
            count = RecipesData.recipes.size,
            expanded = showSources,
            onToggle = { showSources = !showSources }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RecipesData.recipes.forEach { recipe ->
                    Column {
                        Text(
                            text = recipe.title,
                            color = Muted,
                            fontFamily = AppSans,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        )
                        Text(
                            text = recipe.sourceName,
                            color = TomatoDark,
                            fontFamily = AppSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            lineHeight = 16.sp,
                            textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable(role = Role.Button) {
                                runCatching { uriHandler.openUri(recipe.sourceUrl) }
                            }
                        )
                    }
                }
            }
        }

        ExpandableSection(
            title = "Фотографии и лицензии",
            count = RecipesData.photoCredits.size,
            expanded = showCredits,
            onToggle = { showCredits = !showCredits }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RecipesData.photoCredits.forEach { credit ->
                    CreditBlock(credit = credit, onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } })
                }
            }
        }

        Spacer(Modifier.height(15.dp))
        Text(
            text = "ШКВОРЧ · версия 1.4.0 · 2026",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 9.5.sp,
            letterSpacing = 0.3.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun FeatureTile(number: String, caption: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(CardColor)
            .border(1.dp, Line, shape)
            .padding(start = 12.dp, end = 12.dp, top = 11.dp, bottom = 10.dp)
    ) {
        Text(
            text = number,
            color = TomatoDark,
            fontFamily = AppSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 23.sp,
            letterSpacing = (-0.5).sp
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = caption,
            color = Muted,
            fontFamily = AppSans,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

@Composable
private fun AboutHeading(text: String) {
    Text(
        text = text,
        color = Ink,
        fontFamily = AppSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.3).sp,
        modifier = Modifier.padding(top = 19.dp, bottom = 7.dp)
    )
}

@Composable
private fun AboutBullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 6.dp)
                .size(4.dp)
                .clip(CircleShape)
                .background(Tomato)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = InkSoft,
            fontFamily = AppSans,
            fontSize = 11.5.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun ExpandableSection(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    AppDivider(color = LineStrong)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Ink,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 11.5.sp,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(21.dp)
                .clip(CircleShape)
                .background(PaperDeep),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = count.toString(),
                color = Muted,
                fontFamily = AppSans,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = Muted,
            modifier = Modifier.size(18.dp)
        )
    }
    if (expanded) {
        Box(modifier = Modifier.padding(bottom = 8.dp)) { content() }
    }
    AppDivider()
}

@Composable
private fun CreditBlock(credit: PhotoCredit, onOpenUrl: (String) -> Unit) {
    Column {
        Text(
            text = credit.label,
            color = InkSoft,
            fontFamily = AppSans,
            fontWeight = FontWeight.Bold,
            fontSize = 10.5.sp,
            lineHeight = 15.sp
        )
        Text(
            text = "${credit.author} · ${credit.license}",
            color = Muted,
            fontFamily = AppSans,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
        if (credit.licenseUrl != null || credit.pageUrl != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (credit.licenseUrl != null) {
                    Text(
                        text = "лицензия",
                        color = TomatoDark,
                        fontFamily = AppSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable(role = Role.Button) {
                            onOpenUrl(credit.licenseUrl)
                        }
                    )
                }
                if (credit.pageUrl != null) {
                    Text(
                        text = "источник фото",
                        color = TomatoDark,
                        fontFamily = AppSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable(role = Role.Button) {
                            onOpenUrl(credit.pageUrl)
                        }
                    )
                }
            }
        }
    }
}
