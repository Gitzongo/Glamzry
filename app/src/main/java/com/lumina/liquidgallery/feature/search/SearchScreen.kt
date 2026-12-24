package com.lumina.liquidgallery.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.MediaFilter
import com.lumina.liquidgallery.core.common.MediaItem
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import com.lumina.liquidgallery.core.ui.components.EmptyStateView
import com.lumina.liquidgallery.core.ui.components.GlassIconButton
import com.lumina.liquidgallery.core.ui.components.GlassPillChip

@Composable
fun SearchScreen(
    query: String,
    activeFilter: MediaFilter,
    quickTag: String?,
    results: List<MediaItem>,
    onQueryChange: (String) -> Unit,
    onFilterChange: (MediaFilter) -> Unit,
    onQuickTagChange: (String?) -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Floating Liquid Glass search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .liquidGlassSurface(shape = RoundedCornerShape(28.dp), cornerRadiusDp = 28.dp)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Name, album, month, year...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent
                ),
                modifier = Modifier.weight(1f)
            )
            if (query.isNotEmpty()) {
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    onClick = { onQueryChange("") },
                    size = 34.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter chips (Photos, Videos, Favorites + Swiss Army Knife quick filters)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassPillChip(
                label = "All",
                selected = activeFilter == MediaFilter.ALL && quickTag == null,
                onClick = {
                    onFilterChange(MediaFilter.ALL)
                    onQuickTagChange(null)
                }
            )
            GlassPillChip(
                label = "Photos",
                selected = activeFilter == MediaFilter.PHOTOS,
                leadingIcon = Icons.Rounded.Image,
                onClick = {
                    onFilterChange(MediaFilter.PHOTOS)
                    onQuickTagChange(null)
                }
            )
            GlassPillChip(
                label = "Videos",
                selected = activeFilter == MediaFilter.VIDEOS,
                leadingIcon = Icons.Rounded.Videocam,
                onClick = {
                    onFilterChange(MediaFilter.VIDEOS)
                    onQuickTagChange(null)
                }
            )
            GlassPillChip(
                label = "Favorites",
                selected = activeFilter == MediaFilter.FAVORITES,
                leadingIcon = Icons.Rounded.Favorite,
                onClick = {
                    onFilterChange(MediaFilter.FAVORITES)
                    onQuickTagChange(null)
                }
            )
            GlassPillChip(
                label = "Screenshots",
                selected = quickTag == "screenshots",
                onClick = {
                    onFilterChange(MediaFilter.ALL)
                    onQuickTagChange(if (quickTag == "screenshots") null else "screenshots")
                }
            )
            GlassPillChip(
                label = "Large >10MB",
                selected = quickTag == "large",
                onClick = {
                    onFilterChange(MediaFilter.ALL)
                    onQuickTagChange(if (quickTag == "large") null else "large")
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "${results.size} results",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp)
        )

        if (results.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.Search,
                title = "No matches found",
                subtitle = "Try searching by filename, folder name, month, or year."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 4.dp, end = 4.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                items(items = results, key = { "search_${if (it.isVideo) "v" else "i"}_${it.id}" }) { media ->
                    val request = remember(media.contentUri) {
                        ImageRequest.Builder(context)
                            .data(media.contentUri)
                            .size(Size(360, 360))
                            .build()
                    }
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onMediaClick(media) }
                    ) {
                        AsyncImage(
                            model = request,
                            contentDescription = media.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (media.isVideo) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(5.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.58f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = Formatters.formatDuration(media.durationMs),
                                    color = Color.White,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
