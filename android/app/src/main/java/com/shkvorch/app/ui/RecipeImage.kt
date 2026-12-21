package com.shkvorch.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.SoupKitchen
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import coil.request.ImageRequest
import com.shkvorch.app.data.MealCategory
import com.shkvorch.app.data.Recipe

// upload.wikimedia.org requires a browser-like, identifying User-Agent.
// Without it Coil (OkHttp) gets HTTP 403 from Wikimedia's robot policy.
private const val IMAGE_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14; ShkvorchRecipeApp/1.4; +https://github.com/yctuk/Shkvorch)"

/**
 * One image slot for every recipe surface.
 *
 * Order of preference:
 * 1. A non-blank remote imageUrl — loaded by Coil with crossfade, shimmer while loading.
 * 2. A bundled photo (the 12 demo recipes).
 * 3. [RecipeImagePlaceholder] — served warm gradient + category icon when there is no photo
 *    or when Coil reports an error, including broken links.
 */
@Composable
fun RecipeImage(
    recipe: Recipe,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val imageUrl = recipe.imageUrl?.trim().orEmpty()
    val imageDescription = "Фото рецепта: ${recipe.title}"

    when {
        imageUrl.isNotEmpty() -> {
            val context = LocalContext.current
            val request = remember(imageUrl, context) {
                ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .addHeader("User-Agent", IMAGE_USER_AGENT)
                    .build()
            }
            SubcomposeAsyncImage(
                model = request,
                contentDescription = imageDescription,
                contentScale = contentScale,
                modifier = modifier.clipToBounds(),
                loading = {
                    RecipeImageShimmer(modifier = Modifier.fillMaxSize())
                },
                error = {
                    RecipeImagePlaceholder(
                        recipeId = recipe.id,
                        recipeTitle = recipe.title,
                        category = recipe.category,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                success = {
                    SubcomposeAsyncImageContent()
                }
            )
        }

        recipe.imageRes != 0 -> {
            Image(
                painter = painterResource(recipe.imageRes),
                contentDescription = imageDescription,
                contentScale = contentScale,
                modifier = modifier.clipToBounds()
            )
        }

        else -> {
            RecipeImagePlaceholder(
                recipeId = recipe.id,
                recipeTitle = recipe.title,
                category = recipe.category,
                modifier = modifier
            )
        }
    }
}

private data class RecipeImagePalette(
    val start: Color,
    val end: Color,
    val ink: Color
)

private val recipeImagePalettes = listOf(
    // warm sand
    RecipeImagePalette(
        start = Color(0xFFF4E5CE),
        end = Color(0xFFE2C6A0),
        ink = Color(0xFF785333)
    ),
    // soft terracotta
    RecipeImagePalette(
        start = Color(0xFFF4DDD1),
        end = Color(0xFFDDAF99),
        ink = Color(0xFF7E4837)
    ),
    // olive
    RecipeImagePalette(
        start = Color(0xFFE9EBD6),
        end = Color(0xFFC4CFA8),
        ink = Color(0xFF53603E)
    ),
    // cream / honey
    RecipeImagePalette(
        start = Color(0xFFFBF0DA),
        end = Color(0xFFE9D5B4),
        ink = Color(0xFF82673E)
    ),
    // dusty rose
    RecipeImagePalette(
        start = Color(0xFFF2E3DC),
        end = Color(0xFFD8BCB4),
        ink = Color(0xFF6E514A)
    )
)

/**
 * Unified illustrated fallback used for every recipe without a usable photo.
 * The warm palette is chosen deterministically from the recipe's id and title.
 */
@Composable
fun RecipeImagePlaceholder(
    recipeId: String,
    recipeTitle: String,
    category: MealCategory,
    modifier: Modifier = Modifier
) {
    val palette = remember(recipeId, recipeTitle) {
        val seed = "$recipeId|$recipeTitle".hashCode() and Int.MAX_VALUE
        recipeImagePalettes[seed % recipeImagePalettes.size]
    }

    BoxWithConstraints(
        modifier = modifier
            .clipToBounds()
            .background(Brush.linearGradient(listOf(palette.start, palette.end)))
            .semantics { contentDescription = "Фото рецепта недоступно" },
        contentAlignment = Alignment.Center
    ) {
        val compact = maxHeight < 84.dp || maxWidth < 84.dp
        val iconSize = if (compact) 17.dp else 26.dp
        val badgeSize = if (compact) 27.dp else 42.dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(palette.ink.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = placeholderIcon(category),
                    contentDescription = null,
                    tint = palette.ink.copy(alpha = 0.82f),
                    modifier = Modifier.size(iconSize)
                )
            }
            if (!compact) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Без фото",
                    color = palette.ink.copy(alpha = 0.82f),
                    fontFamily = AppSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    letterSpacing = 0.65.sp
                )
            }
        }
    }
}

private fun placeholderIcon(category: MealCategory): ImageVector = when (category) {
    MealCategory.BREAKFAST -> Icons.Rounded.FreeBreakfast
    MealCategory.LUNCH -> Icons.Rounded.SoupKitchen
    MealCategory.DINNER -> Icons.Rounded.DinnerDining
}

/**
 * Soft warm pulse with a slow diagonal highlight while Coil is loading a photo.
 */
@Composable
private fun RecipeImageShimmer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "recipeImageShimmer")
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerPulse"
    )
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerSweep"
    )

    Canvas(
        modifier = modifier
            .clipToBounds()
            .background(Color(0xFFF4E9D9))
    ) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFF5EBDD), Color(0xFFE9D6BD)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        val band = size.width * 0.55f
        val bandStart = -band + (size.width + band * 2f) * sweep
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.38f * pulse),
                    Color.Transparent
                ),
                start = Offset(bandStart, 0f),
                end = Offset(bandStart + band, size.height)
            )
        )
    }
}
