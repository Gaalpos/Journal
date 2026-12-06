package com.denser.june.presentation.screens.settings.tiles

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import com.denser.june.core.R
import com.denser.june.core.utils.Constants
import org.koin.compose.koinInject
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

private data class DeveloperLink(
    @param:DrawableRes val iconRes: Int,
    val contentDescription: String,
    val url: String,
)

/** The people behind the app: the fork's maintainer first, then June's original developer. */
@Composable
fun DeveloperTile() {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        DeveloperCard(
            name = Constants.FORK_DEVELOPER_NAME,
            role = stringResource(R.string.fork_maintainer),
            imageUrl = Constants.FORK_DEVELOPER_IMAGE,
            links = listOf(
                DeveloperLink(
                    iconRes = R.drawable.github,
                    contentDescription = stringResource(R.string.brand_github),
                    url = Constants.FORK_DEVELOPER_GITHUB_URL,
                ),
                DeveloperLink(
                    iconRes = R.drawable.language_24px,
                    contentDescription = stringResource(R.string.brand_website),
                    url = Constants.FORK_DEVELOPER_WEBSITE,
                ),
                DeveloperLink(
                    iconRes = R.drawable.bluesky,
                    contentDescription = stringResource(R.string.brand_bluesky),
                    url = Constants.FORK_DEVELOPER_BLUESKY_URL,
                ),
                DeveloperLink(
                    iconRes = R.drawable.ko_fi,
                    contentDescription = stringResource(R.string.brand_ko_fi),
                    url = Constants.FORK_DEVELOPER_KOFI_URL,
                ),
            ),
        )
        DeveloperCard(
            name = Constants.DEVELOPER_NAME,
            role = stringResource(R.string.original_developer),
            imageUrl = Constants.DEVELOPER_IMAGE,
            links = listOf(
                DeveloperLink(
                    iconRes = R.drawable.github,
                    contentDescription = stringResource(R.string.brand_github),
                    url = Constants.DEVELOPER_GITHUB_URL,
                ),
                DeveloperLink(
                    iconRes = R.drawable.buy_me_a_coffee,
                    contentDescription = stringResource(R.string.brand_buy_me_a_coffee),
                    url = Constants.BUY_ME_A_COFFEE_URL,
                ),
                DeveloperLink(
                    iconRes = R.drawable.alternate_email_24px,
                    contentDescription = stringResource(R.string.brand_email),
                    url = Constants.DEVELOPER_EMAIL,
                ),
            ),
        )
    }
}

@Composable
private fun DeveloperCard(
    name: String,
    role: String,
    imageUrl: String,
    links: List<DeveloperLink>,
) {
    val uriHandler = LocalUriHandler.current
    val imageLoader = koinInject<ImageLoader>()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                AsyncImage(
                    model = imageUrl,
                    imageLoader = imageLoader,
                    contentDescription = "Developer Profile Picture",
                    placeholder = painterResource(R.drawable.person_24px_fill),
                    error = painterResource(R.drawable.person_24px_fill),
                    fallback = painterResource(R.drawable.person_24px_fill),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = role,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 64.dp)
            ) {
                links.forEach { link ->
                    FilledTonalButton(
                        onClick = { uriHandler.openUri(link.url) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(
                            painter = painterResource(link.iconRes),
                            contentDescription = link.contentDescription,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
