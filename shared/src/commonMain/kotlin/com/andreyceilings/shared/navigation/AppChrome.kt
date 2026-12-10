package com.andreyceilings.shared.navigation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Surface
import com.andreyceilings.shared.adaptive.AdaptiveNavigation
import com.andreyceilings.shared.resources.adaptive_expand_navigation
import com.andreyceilings.shared.resources.adaptive_collapse_navigation
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.ripple
import com.andreyceilings.shared.ui.HoverActionTooltip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import com.andreyceilings.shared.theme.CeilingsEdge
import com.andreyceilings.shared.theme.CeilingsEdgeDefaults
import com.andreyceilings.shared.theme.CeilingsEdgeGradient
import com.andreyceilings.shared.ui.ceilingsFloatingOutlineAlpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreyceilings.shared.resources.Res
import com.andreyceilings.shared.resources.route_create_object
import com.andreyceilings.shared.resources.route_calendar
import com.andreyceilings.shared.resources.route_prices
import com.andreyceilings.shared.resources.route_estimates
import com.andreyceilings.shared.resources.route_objects
import com.andreyceilings.shared.resources.route_dashboard
import com.andreyceilings.shared.resources.app_name
import com.andreyceilings.shared.resources.app_tagline
import com.andreyceilings.shared.resources.navigate_action
import com.andreyceilings.shared.resources.quick_calculator
import com.andreyceilings.shared.resources.quick_calculator_short
import com.andreyceilings.shared.resources.p6c_ceilings
import com.andreyceilings.shared.resources.p6c_new_measurement
import com.andreyceilings.shared.resources.settings_action
import com.andreyceilings.shared.calendar.LocalCalendarIntegrationWarnings
import com.andreyceilings.shared.ui.IntegrationWarningDot
import org.jetbrains.compose.resources.stringResource

/**
 * Stable cross-platform navigation descriptor. UI and navigation behavior are common CMP.
 * Android/Windows/iOS hosts choose which destinations are actually implemented.
 * Quick creation is optional; the host owns the real create workflow.
 */
data class AppDestination(
    val id: String,
    val title: String,
    val caption: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val quickCreateLabel: String? = null,
    val actionOnly: Boolean = false
)

@Composable
fun appRouteDisplayTitle(route: AppRoute): String =
    when (route) {
        AppRoute.MEASUREMENTS -> stringResource(Res.string.p6c_ceilings)
        AppRoute.CALCULATOR -> stringResource(Res.string.quick_calculator)
        AppRoute.DASHBOARD -> stringResource(Res.string.route_dashboard)
        AppRoute.OBJECTS -> stringResource(Res.string.route_objects)
        AppRoute.ESTIMATES -> stringResource(Res.string.route_estimates)
        AppRoute.PRICES -> stringResource(Res.string.route_prices)
        AppRoute.SETTINGS -> stringResource(Res.string.settings_action)
        AppRoute.CALENDAR -> stringResource(Res.string.route_calendar)
    }

@Composable
fun calculatorNavigationCaption(): String = stringResource(Res.string.quick_calculator_short)

@Composable
fun objectQuickCreateLabel(): String = stringResource(Res.string.route_create_object)

@Composable
fun measurementQuickCreateLabel(): String = stringResource(Res.string.p6c_new_measurement)

enum class NavigationFeedback { TAP, LONG_PRESS }

val FloatingBarHeight = 64.dp
val AppHeaderHeight = 56.dp

/**
 * Floating Material 3 navigation surface used by the Android and desktop hosts.
 * Touch areas are full-height. Only the original ripple on the icon pill is drawn;
 * active state changes immediately, without extra transition animations.
 */
@Composable
fun AppFloatingNavigation(
    selectedId: String,
    destinations: List<AppDestination>,
    darkTheme: Boolean,
    onSelect: (String) -> Unit,
    onQuickCreate: (String) -> Unit,
    modifier: Modifier = Modifier,
    onFeedback: (NavigationFeedback) -> Unit = {},
    navigationInset: Dp = 0.dp,
    interactive: Boolean = true,
) {
    val oval = RoundedCornerShape(32.dp)
    val surface = if (darkTheme) {
        lerp(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surfaceVariant, 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = MaterialTheme.colorScheme.outline.copy(
        alpha = ceilingsFloatingOutlineAlpha(darkTheme)
    )

    NavigationBar(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = navigationInset)
            .height(FloatingBarHeight)
            .shadow(if (darkTheme) 8.dp else 6.dp, oval, clip = false)
            .clip(oval)
            .background(surface)
            .border(1.dp, borderColor, oval),
        windowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { item ->
                AppFloatingItem(
                    destination = item,
                    selected = !item.actionOnly && selectedId == item.id,
                    interactive = interactive,
                    onSelect = {
                        onFeedback(NavigationFeedback.TAP)
                        if (item.actionOnly) onQuickCreate(item.id) else onSelect(item.id)
                    },
                    onQuickCreate = {
                        onFeedback(NavigationFeedback.LONG_PRESS)
                        onQuickCreate(item.id)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppFloatingItem(
    destination: AppDestination,
    selected: Boolean,
    interactive: Boolean,
    onSelect: () -> Unit,
    onQuickCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactions = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val indicatorColor = if (destination.actionOnly) scheme.primaryContainer else if (selected) {
        lerp(scheme.primaryContainer, scheme.primary, 0.18f)
    } else {
        Color.Transparent
    }
    val contentColor = if (destination.actionOnly) scheme.onPrimaryContainer else if (selected) scheme.primary else scheme.onSurfaceVariant

    if (destination.actionOnly) {
        Box(modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(indicatorColor)
                .combinedClickable(interactionSource = interactions, indication = ripple(bounded = true),
                    enabled = interactive && destination.enabled, role = Role.Button, onClickLabel = destination.title,
                    onClick = onSelect),
                contentAlignment = Alignment.Center) {
                Icon(destination.icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(32.dp))
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxHeight()
            .testTag("navigation-${destination.id}")
            .semantics { if (!destination.actionOnly) this.selected = selected }
            .combinedClickable(
                interactionSource = interactions,
                indication = null,
                enabled = interactive && destination.enabled,
                role = if (destination.actionOnly) Role.Button else Role.Tab,
                onClickLabel = if (destination.actionOnly) destination.title else stringResource(Res.string.navigate_action, destination.title),
                onLongClickLabel = destination.quickCreateLabel,
                onLongClick = if (destination.quickCreateLabel != null) onQuickCreate else null,
                onClick = onSelect
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.fillMaxWidth(0.86f).height(32.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(indicatorColor)
                .indication(interactions, ripple(bounded = false)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                destination.icon,
                contentDescription = null,
                tint = if (destination.enabled) contentColor else contentColor.copy(alpha = 0.38f),
                modifier = Modifier.widthIn(min = 22.dp).height(22.dp)
            )
        }
        if (destination.caption.isNotEmpty()) Text(
            destination.caption,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = (-0.25).sp),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (destination.enabled) contentColor else contentColor.copy(alpha = 0.38f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Shared side representation of the same destinations and callbacks as the
 * compact bar. No route state, subscriptions or editor ownership here.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AppSideNavigation(
    layout: AdaptiveNavigation,
    selectedId: String,
    destinations: List<AppDestination>,
    onSelect: (String) -> Unit,
    onQuickCreate: (String) -> Unit,
    topInset: Dp,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onFeedback: (NavigationFeedback) -> Unit = {},
    width: Dp = layout.widthDp.dp,
    onToggleExpanded: (() -> Unit)? = null,
) {
    require(layout != AdaptiveNavigation.BOTTOM)
    val expanded = layout == AdaptiveNavigation.EXPANDED
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.width(width).fillMaxHeight(),
        color = scheme.surface,
        contentColor = scheme.onSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(top = topInset, bottom = bottomInset)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            if (onToggleExpanded != null) {
                val label = stringResource(if (expanded) Res.string.adaptive_collapse_navigation
                    else Res.string.adaptive_expand_navigation)
                IconButton(onClick = onToggleExpanded, enabled = interactive) {
                    Icon(Icons.Default.Menu, contentDescription = label)
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally) {
            destinations.forEach { destination ->
                val selected = !destination.actionOnly && selectedId == destination.id
                val foreground = when {
                    destination.actionOnly -> scheme.onPrimaryContainer
                    selected -> scheme.primary
                    else -> scheme.onSurfaceVariant
                }.let { if (destination.enabled) it else it.copy(alpha = 0.38f) }
                val background = when {
                    destination.actionOnly -> scheme.primaryContainer
                    selected -> scheme.primaryContainer.copy(alpha = 0.7f)
                    else -> Color.Transparent
                }
                val clickLabel = if (destination.actionOnly) destination.title
                    else stringResource(Res.string.navigate_action, destination.title)
                val destinationContent: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                        .testTag("navigation-${destination.id}")
                        .clip(RoundedCornerShape(18.dp)).background(background)
                        .semantics { if (!destination.actionOnly) this.selected = selected }
                        .combinedClickable(
                            enabled = interactive && destination.enabled,
                            role = if (destination.actionOnly) Role.Button else Role.Tab,
                            onClickLabel = clickLabel,
                            onLongClickLabel = destination.quickCreateLabel,
                            onLongClick = if (destination.quickCreateLabel != null) ({
                                onFeedback(NavigationFeedback.LONG_PRESS)
                                onQuickCreate(destination.id)
                            }) else null,
                            onClick = {
                                onFeedback(NavigationFeedback.TAP)
                                if (destination.actionOnly) onQuickCreate(destination.id)
                                else onSelect(destination.id)
                            },
                        ).padding(horizontal = if (expanded) 12.dp else 0.dp, vertical = 8.dp),
                    horizontalArrangement = if (expanded) Arrangement.spacedBy(12.dp) else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(destination.icon, contentDescription = if (expanded) null else destination.title,
                        tint = foreground, modifier = Modifier.size(24.dp))
                    if (expanded) Text(
                        destination.title, color = foreground,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                }
                HoverActionTooltip(destination.title,
                    enabled = !expanded && interactive && destination.enabled,
                    content = destinationContent)
            }
            }
        }
    }
}

/**
 * The app title, material actions and gradient drawing now live in commonMain.
 * Insets, scroll behavior and optional platform actions come from the host.
 *
 * As the bar collapses, the gradient contracts towards the *bottom of the status
 * bar* (rather than sliding into or underneath it). No system window APIs here.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppHeader(
    collapsedFraction: Float,
    shadeOpacity: Float,
    statusBarHeight: Dp,
    windowInsets: WindowInsets,
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    onSettings: (() -> Unit)? = null,
    drawGradient: Boolean = true,
    settingsEnabled: Boolean = true,
    extraActions: @Composable () -> Unit = {}
) {
    val fadeColor = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxWidth().height(statusBarHeight + AppHeaderHeight)) {
        if (drawGradient) CeilingsEdgeGradient(
            edge = CeilingsEdge.TOP,
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth()
                .height(statusBarHeight + AppHeaderHeight + CeilingsEdgeDefaults.FadeHeight),
            color = fadeColor,
            edgeAlpha = shadeOpacity,
            collapse = collapsedFraction,
            safeInset = statusBarHeight
        )
        TopAppBar(
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            expandedHeight = AppHeaderHeight,
            windowInsets = windowInsets,
            scrollBehavior = scrollBehavior,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
                titleContentColor = MaterialTheme.colorScheme.onBackground,
                navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                actionIconContentColor = MaterialTheme.colorScheme.onBackground
            ),
            title = {
                Column {
                    Text(stringResource(Res.string.app_name), fontWeight = FontWeight.Bold)
                    Text(stringResource(Res.string.app_tagline), style = MaterialTheme.typography.labelSmall)
                }
            },
            actions = {
                extraActions()
                if (onSettings != null) {
                    val warning = LocalCalendarIntegrationWarnings.current.any
                    IconButton(onClick = onSettings, enabled = settingsEnabled) {
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(Res.string.settings_action))
                            if (warning) IntegrationWarningDot(Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            }
        )
    }
}
