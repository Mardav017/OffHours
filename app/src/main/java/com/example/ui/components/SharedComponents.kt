package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.scheduling.IstTime
import com.example.ui.theme.OffHoursTheme
import com.example.ui.viewmodel.MainTab

/**
 * Editorial monochrome card surface with subtle topographic wave artwork.
 */
@Composable
fun WaveSurfaceCard(
    modifier: Modifier = Modifier,
    darkStyle: Boolean = true,
    cornerRadius: Dp = 26.dp,
    waveAlpha: Float = 0.42f,
    content: @Composable BoxScope.() -> Unit
) {
    val extras = OffHoursTheme.colors
    val bgColor = if (darkStyle) extras.heroSurface else MaterialTheme.colorScheme.surface
    val waveRes = if (darkStyle) R.drawable.img_wave_dark else R.drawable.img_wave_light
    val borderColor = if (darkStyle) Color.Transparent else MaterialTheme.colorScheme.outlineVariant

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(bgColor)
            .then(
                if (!darkStyle) Modifier.border(1.dp, borderColor, RoundedCornerShape(cornerRadius))
                else Modifier
            )
    ) {
        Image(
            painter = painterResource(id = waveRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .alpha(waveAlpha)
        )
        content()
    }
}

/**
 * 7-day horizontal date strip with a tall high-contrast capsule pill on the selected day.
 */
@Composable
fun WeekDateStrip(
    selectedDate: IstTime.IstDate,
    todayDate: IstTime.IstDate,
    onDateSelected: (IstTime.IstDate) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekDates = IstTime.weekDatesAround(selectedDate)
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        weekDates.forEach { date ->
            val isSelected = date == selectedDate
            val isToday = date == todayDate
            val pillBg = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
            val primaryInk = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
            val secondaryInk = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurfaceVariant

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(pillBg)
                    .clickable { onDateSelected(date) }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("day_pill_${date.toIsoString()}"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = IstTime.shortDayName(date),
                        style = MaterialTheme.typography.labelSmall,
                        color = secondaryInk,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = date.day.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = primaryInk
                    )
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isSelected && isToday -> MaterialTheme.colorScheme.onPrimary
                                    isToday -> MaterialTheme.colorScheme.primary
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * Accessible 48dp circular completion checkbox.
 */
@Composable
fun RoundTaskCheckbox(
    checked: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    tintOnChecked: Color = OffHoursTheme.colors.doneGreen,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) tintOnChecked else Color.Transparent)
                .border(
                    width = if (checked) 0.dp else 1.8.dp,
                    color = if (checked) Color.Transparent else borderColor,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = contentDescription,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun PriorityDot(priority: Int, modifier: Modifier = Modifier) {
    val extras = OffHoursTheme.colors
    val color = when (priority) {
        1 -> extras.priorityHigh
        2 -> extras.priorityMedium
        else -> extras.priorityLow
    }
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Custom docked bottom navigation bar with a centered circular "+" Quick Add button
 * and active dot indicators, respecting system navigation bar insets.
 */
@Composable
fun OffHoursBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = OffHoursTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, extras.hairline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(68.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = "Today",
                    selected = activeTab == MainTab.Today,
                    onClick = { onSelectTab(MainTab.Today) },
                    activeIcon = Icons.Filled.CalendarToday,
                    inactiveIcon = Icons.Outlined.CalendarToday,
                    testTag = "nav_today",
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = "Tasks",
                    selected = activeTab == MainTab.Tasks,
                    onClick = { onSelectTab(MainTab.Tasks) },
                    activeIcon = Icons.Filled.Checklist,
                    inactiveIcon = Icons.Outlined.Checklist,
                    testTag = "nav_tasks",
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(68.dp))
                BottomNavItem(
                    label = "Assistant",
                    selected = activeTab == MainTab.Assistant,
                    onClick = { onSelectTab(MainTab.Assistant) },
                    activeIcon = Icons.Filled.AutoAwesome,
                    inactiveIcon = Icons.Outlined.AutoAwesome,
                    testTag = "nav_assistant",
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = "Settings",
                    selected = activeTab == MainTab.Settings,
                    onClick = { onSelectTab(MainTab.Settings) },
                    activeIcon = Icons.Filled.Settings,
                    inactiveIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings",
                    modifier = Modifier.weight(1f)
                )
            }

            // Center elevated circular Quick Add button with soft ring halo
            Box(
                modifier = Modifier
                    .offset(y = (-6).dp)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onQuickAdd)
                        .testTag("fab_quick_add"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add task",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    inactiveIcon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val color = if (selected) MaterialTheme.colorScheme.primary else OffHoursTheme.colors.inkTertiary
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = if (selected) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = color,
            maxLines = 1,
            softWrap = false
        )
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (selected) color else Color.Transparent)
        )
    }
}

@Composable
fun OffHoursNavRail(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        header = {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onQuickAdd)
                    .testTag("rail_quick_add"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add task",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    ) {
        val items = listOf(
            Triple(MainTab.Today, "Today", Icons.Filled.CalendarToday to Icons.Outlined.CalendarToday),
            Triple(MainTab.Tasks, "Tasks", Icons.Filled.Checklist to Icons.Outlined.Checklist),
            Triple(MainTab.Assistant, "AI", Icons.Filled.AutoAwesome to Icons.Outlined.AutoAwesome),
            Triple(MainTab.Settings, "Settings", Icons.Filled.Settings to Icons.Outlined.Settings)
        )
        items.forEach { (tab, label, icons) ->
            val selected = activeTab == tab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    Icon(
                        imageVector = if (selected) icons.first else icons.second,
                        contentDescription = label
                    )
                },
                label = { Text(label) }
            )
        }
    }
}
