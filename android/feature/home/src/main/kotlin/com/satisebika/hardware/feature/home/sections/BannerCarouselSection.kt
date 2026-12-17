package com.satisebika.hardware.feature.home.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.satisebika.hardware.core.common.AppClock
import com.satisebika.hardware.core.designsystem.ArtKind
import com.satisebika.hardware.core.designsystem.Brand
import com.satisebika.hardware.core.designsystem.ProductArt
import com.satisebika.hardware.core.domain.ContentRepository
import com.satisebika.hardware.core.featureapi.AppNavigator
import com.satisebika.hardware.core.featureapi.HomeSectionRenderer
import com.satisebika.hardware.core.featureapi.Routes
import com.satisebika.hardware.core.localisation.LocalAppLanguage
import com.satisebika.hardware.core.localisation.resolve
import com.satisebika.hardware.core.model.Banner
import com.satisebika.hardware.core.model.FeatureKeys
import com.satisebika.hardware.core.model.HomeSection
import com.satisebika.hardware.core.model.HomeSectionTypes
import com.satisebika.hardware.core.model.LinkType
import com.satisebika.hardware.core.model.isWithinWindow
import com.satisebika.hardware.core.ui.ProductImage
import com.satisebika.hardware.feature.home.HomeStrings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Emits once at once and then every minute, so dated content appears and ends on time. */
internal fun minuteTicks(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(60_000)
    }
}

@HiltViewModel
class BannerCarouselViewModel @Inject constructor(content: ContentRepository, clock: AppClock) : ViewModel() {
    /** Banners that are switched on and inside their dates, in the owner's order. */
    val banners: StateFlow<List<Banner>> = combine(content.observeBanners(), minuteTicks()) { banners, _ ->
        val now = clock.now()
        banners.filter { it.active && isWithinWindow(now, it.startAt, it.endAt) }.sortedBy { it.sortOrder }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

class BannerCarouselRenderer @Inject constructor() : HomeSectionRenderer {
    override val type = HomeSectionTypes.BANNER_CAROUSEL
    override val flagKey = FeatureKeys.HOME_BANNERS

    @Composable
    override fun Content(section: HomeSection, navigator: AppNavigator) {
        val viewModel: BannerCarouselViewModel = hiltViewModel()
        val banners by viewModel.banners.collectAsStateWithLifecycle()
        // Until the owner adds banners, Home opens on the shop's own welcome card.
        if (banners.isEmpty()) {
            WelcomeHero(onBrowse = { navigator.openTab(Routes.CATALOGUE) })
            return
        }
        BannerCarousel(banners) { banner ->
            val id = banner.linkId ?: return@BannerCarousel
            when (banner.linkType) {
                LinkType.PRODUCT -> navigator.openProduct(id)
                LinkType.CATEGORY -> navigator.openCategory(id)
                LinkType.NONE -> Unit
            }
        }
    }
}

@Composable
private fun BannerCarousel(banners: List<Banner>, onOpen: (Banner) -> Unit) {
    val language = LocalAppLanguage.current
    val pager = rememberPagerState { banners.size }
    // Turn the page every few seconds, but not while the customer is swiping.
    LaunchedEffect(pager, banners.size) {
        if (banners.size < 2) return@LaunchedEffect
        while (true) {
            delay(AUTO_ADVANCE_MS)
            if (!pager.isScrollInProgress) pager.animateScrollToPage((pager.currentPage + 1) % banners.size)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 10.dp,
            key = { banners[it].id },
        ) { page ->
            val banner = banners[page]
            val headline = banner.headline.get(language)
            val tappable = banner.linkType != LinkType.NONE && banner.linkId != null
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(18.dp))
                    .then(if (tappable) Modifier.clickable { onOpen(banner) } else Modifier),
            ) {
                ProductImage(banner.imageUrl, Modifier.fillMaxSize(), iconSize = 40.dp)
                if (headline.isNotBlank()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomStart)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
                            .padding(start = 16.dp, end = 16.dp, top = 28.dp, bottom = 14.dp),
                    ) {
                        Text(headline, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (banners.size > 1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                repeat(banners.size) { index ->
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (index == pager.currentPage) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (index == pager.currentPage) Brand.Orange else MaterialTheme.colorScheme.outlineVariant),
                    )
                }
            }
        }
    }
}

private const val AUTO_ADVANCE_MS = 5_000L

/** The navy welcome card: what the shop sells, a button to the products, and drawn stock. */
@Composable
private fun WelcomeHero(onBrowse: () -> Unit) {
    Box(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Brand.Navy, Brand.NavyLight)))
            .heightIn(min = 168.dp),
    ) {
        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            ProductArt(ArtKind.TANK, Modifier.size(78.dp))
            ProductArt(ArtKind.CEMENT, Modifier.size(64.dp))
        }
        Column(
            Modifier.fillMaxWidth(0.66f).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                HomeStrings.heroTitle.resolve(),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                HomeStrings.heroBody.resolve(),
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = onBrowse,
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Orange, contentColor = Color.White),
                modifier = Modifier.padding(top = 4.dp).heightIn(min = 44.dp),
            ) {
                Text(HomeStrings.heroButton.resolve())
            }
        }
    }
}
