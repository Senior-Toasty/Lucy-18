package com.lucy.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManagerSheet(
    categories: List<CategoryEntity>,
    onCreateCategory: suspend (name: String, icon: String, colorHex: String) -> AppResult<CategoryEntity>,
    onUpdateCategory: suspend (id: String, name: String, icon: String, colorHex: String) -> AppResult<CategoryEntity>,
    onDeleteCategory: suspend (id: String) -> AppResult<Unit>,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showForm by rememberSaveable { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<CategoryEntity?>(null) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val tonal = LocalLucyTonalColors.current

    val filteredCategories = remember(categories, searchQuery) {
        val needle = searchQuery.trim()
        if (needle.isEmpty()) {
            categories
        } else {
            categories.filter { it.name.contains(needle, ignoreCase = true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = tonal.cardElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Categories (${categories.size})",
                    style = MaterialTheme.typography.titleLarge.tabular(),
                    fontWeight = FontWeight.Bold,
                )
                OutlinedButton(
                    onClick = {
                        editingCategory = null
                        errorMessage = null
                        showForm = true
                    },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(text = "New", modifier = Modifier.padding(start = 4.dp))
                }
            }

            if (errorMessage != null) {
                LucyFeedbackBanner(
                    message = errorMessage!!,
                    isError = true,
                    onDismiss = { errorMessage = null },
                )
            }

            if (showForm) {
                CategoryEditorForm(
                    initial = editingCategory,
                    onSave = { name, icon, color ->
                        scope.launch {
                            val res = if (editingCategory == null) {
                                onCreateCategory(name, icon, color)
                            } else {
                                onUpdateCategory(editingCategory!!.id, name, icon, color)
                            }
                            when (res) {
                                is AppResult.Success -> {
                                    showForm = false
                                    editingCategory = null
                                    errorMessage = null
                                }
                                is AppResult.Failure -> {
                                    errorMessage = res.error.userMessage
                                }
                            }
                        }
                    },
                    onCancel = {
                        showForm = false
                        editingCategory = null
                        errorMessage = null
                    },
                )
            }

            if (categories.size > 5) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Filter categories") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.defaultMinSize(
                                    minWidth = LucyDimens.MinTouchTarget,
                                    minHeight = LucyDimens.MinTouchTarget,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear category filter",
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    colors = lucyTonalFieldColors(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_manager_search"),
                )
            }

            if (filteredCategories.isEmpty()) {
                LucyGroupedSection(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (categories.size > 5) Modifier.height(320.dp) else Modifier,
                        ),
                    containerColor = tonal.containerLow,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No categories match \"${searchQuery.trim()}\"."
                            } else {
                                "No categories yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (searchQuery.isNotBlank()) {
                            OutlinedButton(
                                onClick = { searchQuery = "" },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                            ) {
                                Text("Clear Filter")
                            }
                        }
                    }
                }
            } else {
                LucyGroupedSection(modifier = Modifier.fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (categories.size > 5) Modifier.height(320.dp) else Modifier.heightIn(max = 360.dp),
                            ),
                    ) {
                        itemsIndexed(filteredCategories, key = { _, cat -> cat.id }) { index, category ->
                        val swatch = GoalStyleCatalog.parseHexColor(category.color)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatch.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = category.icon)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    LucyStatusTag(
                                        text = if (category.isDefault) "Default" else "Custom",
                                        containerColor = swatch.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingCategory = category
                                        errorMessage = null
                                        showForm = true
                                    },
                                    modifier = Modifier.defaultMinSize(
                                        minWidth = LucyDimens.MinTouchTarget,
                                        minHeight = LucyDimens.MinTouchTarget,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = "Edit ${category.name}",
                                    )
                                }
                                if (!category.isDefault) {
                                    IconButton(
                                        onClick = { deleteCandidate = category },
                                        modifier = Modifier.defaultMinSize(
                                            minWidth = LucyDimens.MinTouchTarget,
                                            minHeight = LucyDimens.MinTouchTarget,
                                        ),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete ${category.name}",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                        if (index < filteredCategories.lastIndex) {
                            LucyHairlineDivider(insetStart = 62.dp)
                        }
                    }
                }
            }
            }
        }
    }

    if (deleteCandidate != null) {
        val target = deleteCandidate!!
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = tonal.cardElevated,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete category?") },
            text = {
                Text("\"${target.name}\" will be removed. Existing transactions in this category will remain preserved as Uncategorized.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            when (val res = onDeleteCategory(target.id)) {
                                is AppResult.Success -> errorMessage = null
                                is AppResult.Failure -> errorMessage = res.error.userMessage
                            }
                            deleteCandidate = null
                        }
                    },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteCandidate = null },
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CategoryEditorForm(
    initial: CategoryEntity?,
    onSave: (name: String, icon: String, colorHex: String) -> Unit,
    onCancel: () -> Unit,
) {
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var icon by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.icon ?: GoalStyleCatalog.CATEGORY_EMOJI_PRESETS.first())
    }
    var colorHex by rememberSaveable(initial?.id) {
        mutableStateOf(initial?.color ?: GoalStyleCatalog.CATEGORY_COLORS.first().hex)
    }

    val tonal = LocalLucyTonalColors.current
    LucyGroupedSection(
        modifier = Modifier.fillMaxWidth(),
        containerColor = tonal.containerLow,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (initial == null) "New Category" else "Edit Category",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Category name") },
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                colors = lucyTonalFieldColors(containerColor = tonal.cardElevated),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(text = "Icon", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GoalStyleCatalog.CATEGORY_EMOJI_PRESETS.forEach { preset ->
                    val selected = icon == preset
                    Box(
                        modifier = Modifier
                            .size(LucyDimens.MinTouchTarget)
                            .clip(CircleShape)
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            )
                            .border(
                                width = if (selected) 2.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = CircleShape,
                            )
                            .clickable { icon = preset },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(text = preset)
                    }
                }
            }
            Text(text = "Color", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GoalStyleCatalog.CATEGORY_COLORS.forEach { swatch ->
                    val selected = colorHex.equals(swatch.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(LucyDimens.MinTouchTarget)
                            .clip(CircleShape)
                            .semantics { contentDescription = swatch.label }
                            .clickable { colorHex = swatch.hex },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch.color)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = { onSave(name, icon, colorHex) },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text(if (initial == null) "Create" else "Save")
                }
            }
        }
    }
}
