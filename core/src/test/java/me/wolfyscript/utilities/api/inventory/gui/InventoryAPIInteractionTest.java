/*
 *       WolfyUtilities, APIs and Utilities for Minecraft Spigot plugins
 *                      Copyright (C) 2021  WolfyScript
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package me.wolfyscript.utilities.api.inventory.gui;

import me.wolfyscript.utilities.api.inventory.gui.cache.CustomCache;
import me.wolfyscript.utilities.api.nms.inventory.GUIInventory;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class InventoryAPIInteractionTest {

    private final InventoryAPI<CustomCache> api = mock();
    private final GUIInventory<CustomCache> inventory = mock();
    private final GuiHandler<CustomCache> handler = mock();
    private final GuiWindow<CustomCache> window = mock();

    @BeforeEach
    void setUp() {
        when(inventory.getWindow()).thenReturn(window);
    }

    @Test
    void handledClickPreservesPriorCancellationAndSkipsDefaultUpdate() {
        InventoryClickEvent event = mock();
        when(event.isCancelled()).thenReturn(true);
        when(window.interceptInteraction(handler, inventory, event)).thenAnswer(invocation -> {
            assertTrue(event.isCancelled());
            return true;
        });

        doCallRealMethod().when(api).onClick(handler, inventory, event);
        api.onClick(handler, inventory, event);

        verify(event).isCancelled();
        verify(window).interceptInteraction(handler, inventory, event);
        verifyNoMoreInteractions(event, window);
    }

    @Test
    void handledDragSkipsDefaultSlotChecksAndKeepsWindowDecision() {
        InventoryDragEvent event = mock();
        when(window.interceptInteraction(handler, inventory, event)).thenAnswer(invocation -> {
            event.setCancelled(true);
            return true;
        });

        doCallRealMethod().when(api).onDrag(handler, inventory, event);
        api.onDrag(handler, inventory, event);

        verify(event).setCancelled(true);
        verify(window).interceptInteraction(handler, inventory, event);
        verifyNoMoreInteractions(event, window);
    }

    @Test
    void defaultWindowAllowsOrdinaryBottomInventoryClick() {
        InventoryClickEvent event = mock();
        Inventory top = mock();
        Inventory bottom = mock();
        when(event.getClickedInventory()).thenReturn(bottom);
        when(inventory.inventory()).thenReturn(top);
        when(event.getAction()).thenReturn(InventoryAction.PICKUP_ALL);
        when(window.interceptInteraction(handler, inventory, event)).thenCallRealMethod();

        doCallRealMethod().when(api).onClick(handler, inventory, event);
        api.onClick(handler, inventory, event);

        verify(event).setCancelled(false);
    }
}
