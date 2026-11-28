package com.ayush.blazesmpquests;

import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.FurnaceExtractEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;

public class QuestListeners implements Listener {

    private final QuestManager manager;

    public QuestListeners(QuestManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        manager.addProgress(e.getPlayer(), "LOGIN", "NONE", 1);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        manager.addProgress(e.getPlayer(), "BREAK", e.getBlock().getType().name(), 1);
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer != null) {
            manager.addProgress(killer, "KILL", e.getEntityType().name(), 1);
        }
    }

    @EventHandler
    public void onCraft(CraftItemEvent e) {
        if (e.getWhoClicked() instanceof Player p) {
            int amount = e.getRecipe().getResult().getAmount();
            if (e.isShiftClick()) {
                int maxCraftable = Integer.MAX_VALUE;
                for (var item : e.getInventory().getMatrix()) {
                    if (item != null && !item.getType().isAir()) {
                        maxCraftable = Math.min(maxCraftable, item.getAmount());
                    }
                }
                if (maxCraftable != Integer.MAX_VALUE && maxCraftable > 0) {
                    amount *= maxCraftable;
                }
            }
            manager.addProgress(p, "CRAFT", e.getRecipe().getResult().getType().name(), Math.max(1, amount));
        }
    }

    @EventHandler
    public void onSmelt(FurnaceExtractEvent e) {
        manager.addProgress(e.getPlayer(), "SMELT", e.getItemType().name(), e.getItemAmount());
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p) {
            manager.addProgress(p, "PICKUP", e.getItem().getItemStack().getType().name(), e.getItem().getItemStack().getAmount());
        }
    }

    @EventHandler
    public void onFish(PlayerFishEvent e) {
        if (e.getState() == PlayerFishEvent.State.CAUGHT_FISH && e.getCaught() instanceof Item caughtItem) {
            manager.addProgress(e.getPlayer(), "FISH", caughtItem.getItemStack().getType().name(), caughtItem.getItemStack().getAmount());
        }
    }

    @EventHandler
    public void onEnchant(EnchantItemEvent e) {
        manager.addProgress(e.getEnchanter(), "ENCHANT", e.getItem().getType().name(), 1);
    }
            }
              
