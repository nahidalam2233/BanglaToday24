package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NewsCategories
import com.example.data.model.NewsCategory

private val ChipShape = RoundedCornerShape(14.dp)
private val ActiveBulletColor = Color(0xFFFFD54F)
private val ActiveBorderColor = Color(0xFFFFD54F).copy(alpha = 0.75f)
private val ActiveChipGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFE53935), Color(0xFFC62828))
)

@Composable
fun CategoryBar(
    categories: List<NewsCategory>,
    selectedCategoryUrl: String,
    onCategorySelected: (NewsCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    val selectedIndex = remember(categories, selectedCategoryUrl) {
        categories.indexOfFirst { NewsCategories.matchesUrl(it.url, selectedCategoryUrl) }
    }

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0 && selectedIndex < categories.size) {
            listState.animateScrollToItem(index = selectedIndex, scrollOffset = -80)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 0.5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            items(
                items = categories,
                key = { it.id },
                contentType = { "category_chip" }
            ) { category ->
                val isSelected = remember(selectedCategoryUrl, category.url) {
                    NewsCategories.matchesUrl(category.url, selectedCategoryUrl)
                }

                CategoryChip(
                    category = category,
                    isSelected = isSelected,
                    onClick = { onCategorySelected(category) }
                )
            }
        }
    }
}

@Composable
private fun CategoryChip(
    category: NewsCategory,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val chipScale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "chip_scale"
    )

    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 130, easing = FastOutSlowInEasing),
        label = "category_text"
    )

    val inactiveBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f)
    val inactiveBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = chipScale
                scaleY = chipScale
            }
            .height(29.dp)
            .clip(ChipShape)
            .then(
                if (isSelected) {
                    Modifier
                        .background(ActiveChipGradient)
                        .border(width = 0.75.dp, color = ActiveBorderColor, shape = ChipShape)
                } else {
                    Modifier
                        .background(inactiveBg)
                        .border(width = 0.5.dp, color = inactiveBorder, shape = ChipShape)
                }
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = if (isSelected) 11.dp else 9.5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(ActiveBulletColor)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }

            Text(
                text = category.nameBn,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                    fontSize = if (isSelected) 12.sp else 11.5.sp,
                    letterSpacing = if (isSelected) 0.1.sp else 0.sp
                ),
                color = textColor,
                maxLines = 1,
                modifier = Modifier.testTag("category_chip_${category.id}")
            )
        }
    }
}
