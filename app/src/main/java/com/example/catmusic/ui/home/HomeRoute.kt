package com.example.catmusic.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.catmusic.domain.model.Slider
import kotlinx.coroutines.delay

@Composable
fun HomeRoute(
    onAlbumClick: (id: Long, title: String, picUrl: String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    HomeScreen(
        state = state,
        onRetry = viewModel::refresh,
        onAlbumClick = onAlbumClick,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onAlbumClick: (id: Long, title: String, picUrl: String) -> Unit,
) {
    when {
        state.isLoading -> {
            Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
            }
        }

        state.error != null -> {
            Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = "加载失败，请检查网络：${state.error}")
                Button(onClick = onRetry) { Text(text = "重试") }
            }
        }

        else -> {
            val sliders = remember(state.sliders) { state.sliders.take(6) }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (sliders.isNotEmpty()) {
                    item {
                        SliderCarousel(sliders = sliders)
                    }
                }
                item { Text(text = "推荐专辑") }
                items(state.albums) { album ->
                    Column(
                        modifier = Modifier
                            .clickable { onAlbumClick(album.id, album.title, album.picUrl) }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AsyncImage(
                            model = album.picUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1f),
                        )
                        Text(text = album.title)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SliderCarousel(sliders: List<Slider>) {
    val sliderCount = sliders.size
    if (sliderCount == 0) return

    val pageCount = remember(sliderCount) { Int.MAX_VALUE }
    val initialPage = remember(sliderCount) {
        val mid = Int.MAX_VALUE / 2
        mid - (mid % sliderCount)
    }
    val pagerState = rememberPagerState(initialPage = initialPage) { pageCount }

    val latestPagerState by rememberUpdatedState(pagerState)
    LaunchedEffect(sliderCount) {
        while (true) {
            delay(8_000)
            if (!latestPagerState.isScrollInProgress) {
                latestPagerState.animateScrollToPage(latestPagerState.currentPage + 1)
            }
        }
    }

    val activeIndex = ((pagerState.currentPage % sliderCount) + sliderCount) % sliderCount
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
    ) {
        HorizontalPager(state = pagerState) { page ->
            val slider = sliders[((page % sliderCount) + sliderCount) % sliderCount]
            AsyncImage(
                model = slider.picUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        }

        SliderDots(
            count = sliderCount,
            activeIndex = activeIndex,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .background(Color.Black.copy(alpha = 0.18f), RoundedCornerShape(999.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun SliderDots(
    count: Int,
    activeIndex: Int,
    modifier: Modifier = Modifier,
) {
    if (count <= 1) return

    fun circularDistance(a: Int, b: Int): Int {
        val diff = kotlin.math.abs(a - b)
        return minOf(diff, count - diff)
    }

    val dotMax = 7.dp
    val dotMid = 5.dp
    val dotSmall = 4.dp
    val dotTiny = 3.dp

    val spacing = 6.dp
    Box(modifier = modifier.wrapContentHeight()) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(count) { index ->
                val dist = circularDistance(index, activeIndex)
                val size = when (dist) {
                    0 -> dotMax
                    1 -> dotMid
                    2 -> dotSmall
                    else -> dotTiny
                }
                val alpha = when (dist) {
                    0 -> 0.90f
                    1 -> 0.70f
                    2 -> 0.55f
                    else -> 0.40f
                }
                Box(
                    modifier = Modifier
                        .size(size)
                        .background(Color(0xFFBDBDBD).copy(alpha = alpha), CircleShape)
                )
            }
        }
    }
}
