package net.runelite.mp.ui

import android.graphics.BitmapFactory
import java.awt.event.KeyEvent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.runelite.mp.ui.bridge.PinnedKeys
import net.runelite.mp.ui.bridge.ModifierState
import net.runelite.mp.ui.bridge.KeyDispatch
import net.runelite.mp.ui.bridge.NavBarBridge
import net.runelite.mp.ui.bridge.NavEntry

/** Special key used for the built-in "Plugins" icon (our Compose plugin list).
 *  Not registered through RuneLite's ClientToolbar — we synthesise it locally. */
internal const val NAV_KEY_PLUGINS = "__compose__plugins"

/**
 * Vertical icon column that lists every nav button RuneLite plugins have registered,
 * plus a built-in "Plugins" wrench at the top for our Compose plugin list. The
 * currently-selected key drives what the right-hand content area renders (see
 * [WindowImpl]).
 *
 * Click behaviour:
 *  - Our synthetic "Plugins" icon → flip the selection to it; content area shows the
 *    Compose plugin list.
 *  - Any RL [NavEntry] with a panel opens in the shared Swing host.
 *  - Action-only RL nav (no panel) → fire its onClick. Selection state is unchanged.
 */
@Composable
internal fun NavIconStrip(
    width: androidx.compose.ui.unit.Dp,
    selected: String?,
    showHideButton: Boolean = false,
    onHideSidebar: () -> Unit = {},
    onSelect: (String?) -> Unit,
)
{
    val pluginsIcon = remember {
        NavBarBridge::class.java.getResourceAsStream("/net/runelite/client/plugins/config/config_icon.png")
            ?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    }
    val hideSidebarIcon = remember {
        NavBarBridge::class.java.getResourceAsStream("/net/runelite/client/ui/open_rs.png")
            ?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
    }
    val entries = remember { mutableStateListOf<NavEntry>() }
    LaunchedEffect(Unit)
    {
        // Re-poll the entry list periodically — plugins that register late (Adventure
        // Guide on QH boot, etc.) appear without a restart this way.
        while (true)
        {
            val next = NavBarBridge.list()
            val same = next.size == entries.size && next.indices.all { entries[it].key == next[it].key }
            if (!same)
            {
                entries.clear()
                entries.addAll(next)
            }
            delay(1500)
        }
    }

    val pins = PinnedKeys.settings.value
    BoxWithConstraints(Modifier.width(width).fillMaxHeight()) {
        val maxKeysHeight = maxHeight * 0.5f
        Column(
            modifier = Modifier
                .width(width)
                .fillMaxHeight()
                .background(RlPalette.DarkerGray)
                .border(1.dp, RlPalette.SurfaceBorder),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(4.dp))
            if (showHideButton)
            {
                IconButton(
                    label = ">",
                    tooltip = "Hide sidebar",
                    active = false,
                    iconBitmap = hideSidebarIcon,
                    onClick = onHideSidebar,
                )
                Spacer(Modifier.height(4.dp))
            }
            // Our built-in Plugins icon — always at the top. Re-tapping the active icon
            // collapses the panel (state → null) so the user can reclaim the screen
            // without losing context.
            IconButton(
                label = "P",
                tooltip = "Plugins",
                active = selected == NAV_KEY_PLUGINS,
                iconBitmap = pluginsIcon,
            ) {
                if (selected == NAV_KEY_PLUGINS)
                {
                    onSelect(null)
                }
                else
                {
                    onSelect(NAV_KEY_PLUGINS)
                }
            }
            Spacer(Modifier.height(4.dp))
            if (!pins.atBottom) PinnedKeyChips(pins.keys, maxKeysHeight)
            // Not while the mobile interface is on screen, which has its own.
            if (!net.runelite.mp.ui.bridge.SoftKeyboardController.hasGameButton.value)
            {
                ModifierChip(label = "⌨️", state = net.runelite.mp.ui.bridge.SoftKeyboardController.isKeyboardVisible.value) {
                    net.runelite.mp.ui.bridge.SoftKeyboardController.toggle()
                }
                Spacer(Modifier.height(4.dp))
            }
            // Only while a same-version watch has RuneLite open. Engaging it points the
            // Plugins screen at the watch (and tints the chrome blue) until tapped again.
            if (net.runelite.mp.wear.WatchLink.watch != null)
            {
                val link = net.runelite.mp.wear.WatchLink
                ModifierChip(label = "⌚", state = link.configuring) {
                    link.configuring = !link.configuring
                    if (link.configuring && selected != NAV_KEY_PLUGINS)
                    {
                        onSelect(NAV_KEY_PLUGINS)
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            // RL-registered nav buttons. The list scrolls when it overflows the column height.
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                items(entries, key = { it.key }) { entry ->
                    val isActive = selected == entry.key
                    IconButton(
                        label = entry.initial,
                        tooltip = entry.tooltip,
                        active = isActive,
                        iconBitmap = entry.icon,
                    ) {
                        if (isActive)
                        {
                            // Re-tapping closes the selected panel.
                            onSelect(null)
                        }
                        else
                        {
                            if (entry.hasPanel)
                            {
                                // The shared host owns rendering and activation of the original panel.
                                onSelect(entry.key)
                            }
                            else
                            {
                                entry.onClick()
                            }
                        }
                    }
                }
            }
            if (pins.atBottom) PinnedKeyChips(pins.keys, maxKeysHeight)
        }
    }
}

@Composable
private fun PinnedKeyChips(keys: List<String>, maxHeight: androidx.compose.ui.unit.Dp) {
    if (keys.isEmpty()) return
    LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 4.dp),
    ) {
        items(keys, key = { it }) { key ->
            val modifier = ModifierState.Key.entries.firstOrNull { it.label == key }
            ModifierChip(key, modifier != null && ModifierState.isHeld(modifier)) {
                if (modifier != null) ModifierState.toggle(modifier)
                else when (key) {
                    "Space" -> KeyDispatch.sendSpace()
                    "Enter" -> KeyDispatch.sendEnter()
                    "Esc" -> KeyDispatch.sendEscape()
                    "↑" -> KeyDispatch.sendKey(KeyEvent.VK_UP)
                    "↓" -> KeyDispatch.sendKey(KeyEvent.VK_DOWN)
                    "←" -> KeyDispatch.sendKey(KeyEvent.VK_LEFT)
                    "→" -> KeyDispatch.sendKey(KeyEvent.VK_RIGHT)
                    else -> KeyDispatch.sendChar(key.single())
                }
            }
        }
    }
}

/**
 * Toolbar key chip; sticky modifiers use the active state.
 * Amber fill when engaged so the user can see the modifier is "down" at a glance.
 * Uses a 48 dp touch target with a visible boundary even when released.
 */
@Composable
private fun ModifierChip(label: String, state: Boolean, onClick: () -> Unit)
{
    val bg = if (state) RlPalette.AccentSurface else Color.Transparent
    val borderColor = if (state) RlPalette.Accent else RlPalette.SurfaceBorder
    Box(
        Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(2.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (state) RlPalette.Accent else RlPalette.TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun IconButton(
    label: String,
    tooltip: String,
    active: Boolean,
    iconBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    onClick: () -> Unit,
)
{
    val bg = if (active) RlPalette.AccentSurface else Color.Transparent
    val border = if (active) RlPalette.Accent else Color.Transparent
    Box(
        Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(2.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (iconBitmap != null)
        {
            Image(
                bitmap = iconBitmap,
                contentDescription = tooltip,
                contentScale = ContentScale.Fit,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
                modifier = Modifier.size(20.dp),
            )
        }
        else
        {
            // Fallback to the first letter of the tooltip when the BufferedImage→Bitmap
            // pass returned null (icon resource missing on the host side, etc.).
            Text(
                label,
                color = if (active) Color.White else RlPalette.TextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
