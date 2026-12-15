package com.denser.june.presentation.screens.home.tags

import com.denser.june.core.domain.model.enums.TagColor
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.denser.june.core.R
import com.denser.june.core.domain.model.Tag
import com.denser.june.core.domain.model.enums.TagCategory
import com.denser.june.presentation.components.*
import com.denser.june.presentation.components.tags.*
import com.denser.june.presentation.navigation.*
import com.denser.june.presentation.utils.*
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TagsPage(
    viewModel: TagsVM = koinViewModel()
) {
    val navigator = koinInject<AppNavigator>()

    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val tagsForCategory by viewModel.tagsForCategory.collectAsStateWithLifecycle()

    val currentCategorySpec = TagUiUtils.getCategoryUiSpec(selectedCategory)
    val categoriesAtBottom by viewModel.categoriesAtBottom.collectAsStateWithLifecycle()
    val bottomSelectorSpace = if (categoriesAtBottom) 64.dp else 0.dp
    val layoutClass = LocalJuneLayoutClass.current

    var tagToEdit by remember { mutableStateOf<Tag?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var tagToDelete by remember { mutableStateOf<Tag?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.createTagEvents.collect {
            showCreateSheet = true
        }
    }

    val existingTagNames = remember(allTags) {
        allTags?.map { it.name }?.toSet() ?: emptySet()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!categoriesAtBottom) {
            PrimaryTabRow(
                selectedTabIndex = selectedCategory.ordinal,
                containerColor = MaterialTheme.colorScheme.surface,
                divider = {}
            ) {
                TagCategory.entries.forEach { category ->
                    val spec = TagUiUtils.getCategoryUiSpec(category)
                    val isSelected = selectedCategory == category

                    Tab(
                        modifier = Modifier.clip(RoundedCornerShape(20.dp)),
                        selected = isSelected,
                        onClick = { viewModel.selectCategory(category) },
                        icon = {
                            Icon(
                                painter = painterResource(if (isSelected) spec.filledIconRes else spec.iconRes),
                                contentDescription = category.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        text = {
                            Text(
                                text = category.label,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        selectedContentColor = MaterialTheme.colorScheme.primary,
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        val gridModifier = if (layoutClass == JuneLayoutClass.Medium) {
            Modifier.widthIn(max = 760.dp).fillMaxWidth().weight(1f)
        } else {
            Modifier.fillMaxWidth().weight(1f)
        }

        when {
            tagsForCategory == null -> {
                JunePlaceholderPage(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = UiUtils.BOTTOM_BAR_PADDING + bottomSelectorSpace),
                    isLoading = true
                )
            }
            tagsForCategory!!.isEmpty() -> {
                JunePlaceholderPage(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = UiUtils.BOTTOM_BAR_PADDING + bottomSelectorSpace),
                    icon = currentCategorySpec.iconRes,
                    title = stringResource(R.string.no_tag_category_yet, selectedCategory.label.lowercase()),
                    subtitle = stringResource(currentCategorySpec.descriptionRes)
                )
            }
            else -> {
                val items = tagsForCategory!!
                val minCellSize = if (selectedCategory == TagCategory.People) 104.dp else 156.dp
                val gridGap = if (selectedCategory == TagCategory.People) 0.dp else 6.dp

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = minCellSize),
                    modifier = gridModifier,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = UiUtils.BOTTOM_BAR_PADDING + 24.dp + bottomSelectorSpace
                    ),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalArrangement = Arrangement.spacedBy(gridGap)
                ) {
                    items(items, key = { it.name }) { tag ->
                        when (selectedCategory) {
                            TagCategory.Spaces -> SpaceFolderGridCard(
                                tag = tag,
                                onClick = { navigator.navigateTo(Route.TagDetail(tag.name), isSingleTop = true) },
                                onEdit = { tagToEdit = tag },
                                onDelete = { tagToDelete = tag }
                            )
                            TagCategory.People -> PersonGridCard(
                                tag = tag,
                                onClick = { navigator.navigateTo(Route.TagDetail(tag.name), isSingleTop = true) },
                                onEdit = { tagToEdit = tag },
                                onDelete = { tagToDelete = tag }
                            )
                            TagCategory.Topics -> TopicGridCard(
                                tag = tag,
                                onClick = { navigator.navigateTo(Route.TagDetail(tag.name), isSingleTop = true) },
                                onEdit = { tagToEdit = tag },
                                onDelete = { tagToDelete = tag }
                            )
                        }
                    }
                }
            }
        }
    }

    if (categoriesAtBottom) {
        BottomTagCategorySelector(
            selectedCategory = selectedCategory,
            onSelect = viewModel::selectCategory,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp)
        )
    }
    }

    if (showCreateSheet || tagToEdit != null) {
        val editing = tagToEdit
        TagCustomizationSheet(
            existingTag = editing,
            initialCategory = editing?.category ?: selectedCategory,
            existingTagNames = existingTagNames,
            onDismiss = {
                showCreateSheet = false
                tagToEdit = null
            },
            onSave = { result ->
                viewModel.saveTag(
                    existingTag = editing,
                    canonicalName = result.canonicalName,
                    category = result.category,
                    displayName = result.displayName,
                    icon = result.icon,
                    imageFileName = result.imageFileName,
                    shape = result.shape,
                    color = result.color
                )
                showCreateSheet = false
                tagToEdit = null
            }
        )
    }

    tagToDelete?.let { target ->
        JuneActionSheet(
            onDismiss = { tagToDelete = null },
            onConfirm = {
                viewModel.deleteTag(target.name)
                tagToDelete = null
            },
            title = stringResource(R.string.delete_tag_title),
            description = "${stringResource(R.string.about_to_delete)} \"${target.effectiveLabel}\".\n\n${stringResource(R.string.delete_tag_warning)}",
            confirmButtonText = stringResource(R.string.action_delete),
            icon = R.drawable.delete_24px,
            isDestructive = true
        )
    }
}

@Composable
private fun SpaceFolderGridCard(
    tag: Tag,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TagSpaceCard(
        tag = tag,
        onClick = onClick,
        onLongClick = { menuExpanded = true },
        modifier = Modifier.fillMaxWidth(),
        topTrailingContent = {
            TagCardMenuButton(
                expanded = menuExpanded,
                iconSize = 18.dp,
                onOpen = { menuExpanded = true },
                onDismiss = { menuExpanded = false },
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    )
}

@Composable
private fun PersonGridCard(
    tag: Tag,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    TagPersonTile(
        tag = tag,
        onClick = onClick,
        onLongClick = { menuExpanded = true },
        modifier = Modifier.fillMaxWidth(),
        avatarOverlayContent = {
            TagActionsDropdownMenu(
                expanded = menuExpanded,
                onDismiss = { menuExpanded = false },
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TopicGridCard(
    tag: Tag,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(onClick = onClick, onLongClick = { menuExpanded = true }),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TagAvatar(tag = tag, size = 42.dp)
            Text(
                text = tag.effectiveLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TagCardMenuButton(
                expanded = menuExpanded,
                iconSize = 16.dp,
                onOpen = { menuExpanded = true },
                onDismiss = { menuExpanded = false },
                onEdit = onEdit,
                onDelete = onDelete
            )
        }
    }
}

@Composable
private fun TagCardMenuButton(
    expanded: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Box {
        IconButton(
            onClick = onOpen,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.more_vert_24px),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TagActionsDropdownMenu(
            expanded = expanded,
            onDismiss = onDismiss,
            onEdit = onEdit,
            onDelete = onDelete
        )
    }
}

/** Spaces / People / Topics as a floating pill just above the bottom bar, within thumb reach. */
@Composable
private fun BottomTagCategorySelector(
    selectedCategory: TagCategory,
    onSelect: (TagCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(horizontal = 16.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TagCategory.entries.forEach { category ->
                val spec = TagUiUtils.getCategoryUiSpec(category)
                val isSelected = selectedCategory == category
                val contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                        .selectable(selected = isSelected, role = androidx.compose.ui.semantics.Role.Tab) { onSelect(category) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        painter = painterResource(if (isSelected) spec.filledIconRes else spec.iconRes),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = category.label,
                        color = contentColor,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
