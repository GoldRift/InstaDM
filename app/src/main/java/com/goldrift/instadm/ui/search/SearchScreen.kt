package com.goldrift.instadm.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.goldrift.instadm.R
import com.goldrift.instadm.ui.chat.initialsOf
import com.goldrift.instadm.ui.components.Avatar
import com.goldrift.instadm.ui.components.ExpressiveStateBadge
import com.goldrift.instadm.ui.components.SheetSearchTopBar
import com.goldrift.instadm.ui.components.SheetSurfaceScaffold
import com.goldrift.instadm.ui.components.sheetListBottomPadding
import com.goldrift.instadm.ui.theme.InstaDMTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import org.json.JSONObject

/** Wait for a pause in typing before querying Instagram. */
private const val SEARCH_DEBOUNCE_MS = 350L

/** One account returned by the Go core's user search. */
data class SearchUser(
    val fbid: String,
    val igId: String = "",
    val username: String,
    val name: String,
    val avatarUrl: String = "",
    val verified: Boolean = false,
) {
    val displayName: String get() = name.ifBlank { username }
}

/** Maps the `users` array of a search response; results without an FBID cannot be messaged. */
fun JSONObject.toSearchUsers(): List<SearchUser> {
    val array = optJSONArray("users") ?: return emptyList()
    return buildList {
        for (index in 0 until array.length()) {
            val user = array.optJSONObject(index) ?: continue
            val fbid = user.optLong("fbid").takeIf { it > 0 } ?: continue
            add(
                SearchUser(
                    fbid = fbid.toString(),
                    igId = user.optString("ig_id"),
                    username = user.optString("username"),
                    name = user.optString("name"),
                    avatarUrl = user.optString("avatar_url"),
                    verified = user.optBoolean("is_verified"),
                ),
            )
        }
    }
}

private sealed interface SearchResults {
    data object Idle : SearchResults
    data class Searching(val previous: List<SearchUser>? = null) : SearchResults
    data class Found(val users: List<SearchUser>) : SearchResults
    data class Failed(val message: String) : SearchResults
}

/**
 * Account search. Picking a result opens its chat: the existing conversation
 * when the inbox has one, otherwise a chat that starts on the first message.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchScreen(
    search: suspend (query: String) -> List<SearchUser>,
    onPick: (SearchUser) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onNewGroup: (() -> Unit)? = null,
    onViewAvatar: (String) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<SearchResults>(SearchResults.Idle) }
    var retryToken by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    // A changed query cancels the pending debounce, so only the last keystroke
    // reaches Instagram. retryToken re-runs the same query after a failure.
    LaunchedEffect(query, retryToken) {
        val needle = query.trim()
        if (needle.isEmpty()) {
            results = SearchResults.Idle
            return@LaunchedEffect
        }
        val previous = when (val current = results) {
            is SearchResults.Found -> current.users
            is SearchResults.Searching -> current.previous
            else -> null
        }
        results = SearchResults.Searching(previous)
        delay(SEARCH_DEBOUNCE_MS)
        // A re-typed query cancels the request in flight; that cancellation is
        // Compose leaving this effect, not a search failure, so it must not
        // become an error state.
        results = try {
            SearchResults.Found(search(needle))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            SearchResults.Failed(error.message.orEmpty())
        }
    }

    SheetSurfaceScaffold(
        modifier = modifier,
        surfaceModifier = Modifier.imePadding(),
        topBar = {
            SheetSearchTopBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = stringResource(R.string.search_hint),
                onBack = onBack,
                focusRequester = focusRequester,
                loading = results is SearchResults.Searching,
                action = if (onNewGroup != null) {
                    {
                        IconButton(
                            onClick = onNewGroup,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GroupAdd,
                                contentDescription = stringResource(R.string.search_new_group),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    null
                },
            )
        },
    ) {
        when (val state = results) {
            SearchResults.Idle -> SearchHint(
                badgeShape = MaterialShapes.Cookie7Sided.toShape(),
                badgeIcon = Icons.Rounded.PersonSearch,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                badgeIconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                text = stringResource(R.string.search_prompt),
            )

            is SearchResults.Searching -> if (state.previous.isNullOrEmpty()) {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val loading = stringResource(R.string.search_searching)
                    LoadingIndicator(
                        modifier = Modifier.semantics { contentDescription = loading },
                    )
                }
            } else {
                UserResults(
                    users = state.previous,
                    onPick = onPick,
                    onViewAvatar = onViewAvatar,
                )
            }

            is SearchResults.Failed -> SearchHint(
                badgeShape = MaterialShapes.SoftBurst.toShape(),
                badgeIcon = Icons.Rounded.CloudOff,
                badgeContainerColor = MaterialTheme.colorScheme.errorContainer,
                badgeIconTint = MaterialTheme.colorScheme.onErrorContainer,
                text = state.message.ifBlank { stringResource(R.string.search_error) },
                actionLabel = stringResource(R.string.inbox_retry),
                onAction = { retryToken++ },
            )

            is SearchResults.Found -> if (state.users.isEmpty()) {
                SearchHint(
                    badgeShape = MaterialShapes.Clover4Leaf.toShape(),
                    badgeIcon = Icons.Rounded.SearchOff,
                    badgeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    badgeIconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    text = stringResource(R.string.search_no_results, query.trim()),
                )
            } else {
                UserResults(
                    users = state.users,
                    onPick = onPick,
                    onViewAvatar = onViewAvatar,
                )
            }
        }
    }
}

@Composable
private fun UserResults(
    users: List<SearchUser>,
    onPick: (SearchUser) -> Unit,
    onViewAvatar: (String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = sheetListBottomPadding(extra = 16.dp),
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        itemsIndexed(
            items = users,
            key = { _, user -> user.fbid },
            contentType = { _, _ -> "user" },
        ) { index, user ->
            UserRow(
                user = user,
                shapes = ListItemDefaults.segmentedShapes(
                    index = index,
                    count = users.size,
                ),
                onClick = { onPick(user) },
                onViewAvatar = onViewAvatar,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UserRow(
    user: SearchUser,
    shapes: ListItemShapes,
    onClick: () -> Unit,
    onViewAvatar: (String) -> Unit,
) {
    val photoLabel = stringResource(R.string.profile_contact_photo, user.displayName)
    val viewAvatar = { onViewAvatar(user.avatarUrl) }
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = stringResource(R.string.profile_view_avatar),
                        onClick = viewAvatar,
                    )
                    .semantics { contentDescription = photoLabel },
            ) {
                Avatar(
                    initials = initialsOf(user.displayName),
                    size = 48.dp,
                    imageUrl = user.avatarUrl,
                    // Matches the draft chat header, which seeds on the same FBID.
                    colorSeed = user.fbid,
                )
            }
        },
        supportingContent = if (user.username.isNotBlank()) {
            {
                Text(
                    text = "@${user.username}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            null
        },
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (user.verified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = stringResource(R.string.search_verified),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchHint(
    badgeShape: Shape,
    badgeIcon: ImageVector,
    badgeContainerColor: Color,
    badgeIconTint: Color,
    text: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ExpressiveStateBadge(
            shape = badgeShape,
            icon = badgeIcon,
            containerColor = badgeContainerColor,
            iconTint = badgeIconTint,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null) {
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onAction,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Preview(name = "Search light", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun SearchLightPreview() {
    InstaDMTheme(darkTheme = false, dynamicColor = false) {
        SearchScreen(
            search = { sampleSearchUsers() },
            onPick = {},
            onBack = {},
        )
    }
}

private fun sampleSearchUsers(): List<SearchUser> = listOf(
    SearchUser(
        fbid = "1",
        username = "maya.chen",
        name = "Maya Chen",
        verified = true,
    ),
    SearchUser(fbid = "2", username = "maya.design", name = "Maya Design"),
    SearchUser(fbid = "3", username = "mayav.108", name = "Maya V"),
)
