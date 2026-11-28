package com.ayush.blazesmpquests;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

public class QuestGUI implements Listener {

    private final BlazeSmpQuests plugin;
    private final QuestManager manager;

    public QuestGUI(BlazeSmpQuests plugin, QuestManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    public static class MenuHolder implements InventoryHolder {
        final String category;
        final int page;

        MenuHolder(String category, int page) {
            this.category = category;
            this.page = page;
        }

        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    public void openCategoryGUI(Player p) {
        Inventory inv = Bukkit.createInventory(new MenuHolder("MAIN", 0), 27, plugin.color("&6&l🔥 BLAZESMPQUESTS MENU 🔥"));
        ItemStack orangeGlass = makeItem(Material.ORANGE_STAINED_GLASS_PANE, " ", List.of());
        ItemStack blackGlass = makeItem(Material.BLACK_STAINED_GLASS_PANE, " ", List.of());

        for (int i = 0; i < 27; i++) {
            inv.setItem(i, (i < 9 || i >= 18) ? orangeGlass : blackGlass);
        }

        inv.setItem(10, makeItem(Material.SUNFLOWER, "&a&lDAILY QUESTS",
                List.of("&7Resets every 24 hours!", "&7Easy rewards to start your day.", "", "&e► Click to open")));
        inv.setItem(12, makeItem(Material.CLOCK, "&e&lWEEKLY QUESTS",
                List.of("&7Resets every 7 days!", "&7Medium grind, solid cash.", "", "&e► Click to open")));
        inv.setItem(14, makeItem(Material.ENDER_CHEST, "&6&lMONTHLY QUESTS",
                List.of("&7Resets every month!", "&7Hard quests & XP levels.", "", "&e► Click to open")));
        inv.setItem(16, makeItem(Material.DRAGON_HEAD, "&d&lPERMANENT & END WAR",
                List.of("&7Mythic, Extreme & End War Challenges!", "&cWin $100M+ & Dragon Crate Keys!", "", "&e► Click to open")));

        p.openInventory(inv);
        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 1f, 1.2f);
    }

    public void openQuestListGUI(Player p, String category, int page) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(category, page), 54,
                plugin.color("&6&lBLAZESMPQUESTS &8» &b&l" + category + " &7(P." + (page + 1) + ")"));

        ItemStack border = makeItem(Material.ORANGE_STAINED_GLASS_PANE, " ", List.of());
        for (int i = 0; i < 9; i++) inv.setItem(i, border);
        for (int i = 45; i < 54; i++) inv.setItem(i, border);

        List<Quest> filtered = manager.getQuests().values().stream()
                .filter(q -> q.category().equals(category))
                .toList();

        int perPage = 36;
        int start = page * perPage;

        for (int i = 0; i < perPage && (start + i) < filtered.size(); i++) {
            Quest q = filtered.get(start + i);
            int progress = manager.getProgress(p, q);
            boolean claimed = manager.isClaimed(p, q);
            String globalWinner = manager.getGlobalWinner(q.id());

            List<String> lore = new ArrayList<>();
            lore.add("&8Difficulty: " + getDiffBadge(q.difficulty()));
            lore.add("");
            lore.addAll(q.description());
            lore.add("");
            lore.add("&fProgress: &a" + Math.min(progress, q.amount()) + "&7/&e" + q.amount());
            lore.add("");
            lore.add("&6&lRewards:");
            if (q.money() > 0) lore.add(" &8• &a$" + String.format("%,.0f", q.money()));
            if (q.xpPoints() > 0) lore.add(" &8• &b" + q.xpPoints() + " XP Points");
            if (q.xpLevels() > 0) lore.add(" &8• &b" + q.xpLevels() + " XP Levels");
            if (!q.commands().isEmpty()) lore.add(" &8• &d5x Dragon Crate Keys!");
            lore.add("");

            if (q.oneTimeGlobal() && globalWinner != null) {
                lore.add("&c&lLOCKED! End War Winner: &e" + globalWinner);
            } else if (claimed) {
                lore.add("&a&l✔ COMPLETED & CLAIMED");
            } else if (progress >= q.amount()) {
                lore.add("&e&l► CLICK TO CLAIM REWARD!");
            } else {
                lore.add("&7Status: &cIn Progress");
            }

            inv.setItem(9 + i, makeItem(q.icon(), q.name(), lore));
        }

        inv.setItem(45, makeItem(Material.BARRIER, "&c&l← Back", List.of()));
        if (page > 0) inv.setItem(48, makeItem(Material.ARROW, "&ePrevious Page", List.of()));
        if (start + perPage < filtered.size()) inv.setItem(50, makeItem(Material.ARROW, "&eNext Page", List.of()));

        p.openInventory(inv);
    }

    private String getDiffBadge(String diff) {
        return switch (diff) {
            case "EASY" -> "&a&lEASY";
            case "NORMAL" -> "&e&lNORMAL";
            case "HARD" -> "&6&lHARD";
            case "MYTHIC" -> "&d&lMYTHIC";
            case "EXTREME" -> "&c&lEXTREME";
            case "CHALLENGE" -> "&4&l✦ CHALLENGE ✦";
            default -> "&7" + diff;
        };
    }

    private ItemStack makeItem(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(plugin.color(name));
            meta.lore(lore.stream().map(plugin::color).toList());
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!(e.getInventory().getHolder() instanceof MenuHolder holder)) return;

        e.setCancelled(true);
        if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof MenuHolder)) return;

        int slot = e.getSlot();
        if (holder.category.equals("MAIN")) {
            if (slot == 10) openQuestListGUI(p, "DAILY", 0);
            else if (slot == 12) openQuestListGUI(p, "WEEKLY", 0);
            else if (slot == 14) openQuestListGUI(p, "MONTHLY", 0);
            else if (slot == 16) openQuestListGUI(p, "PERMANENT", 0);
            return;
        }

        String cat = holder.category;
        int page = holder.page;

        if (slot == 45) {
            openCategoryGUI(p);
            return;
        }
        if (slot == 48 && page > 0) {
            openQuestListGUI(p, cat, page - 1);
            return;
        }
        if (slot == 50) {
            List<Quest> filtered = manager.getQuests().values().stream().filter(q -> q.category().equals(cat)).toList();
            if ((page + 1) * 36 < filtered.size()) {
                openQuestListGUI(p, cat, page + 1);
            }
            return;
        }

        if (slot >= 9 && slot < 45) {
            List<Quest> filtered = manager.getQuests().values().stream().filter(q -> q.category().equals(cat)).toList();
            int index = (page * 36) + (slot - 9);
            if (index >= filtered.size()) return;

            if (manager.claimQuest(p, filtered.get(index))) {
                openQuestListGUI(p, cat, page);
            }
        }
    }
                                 }
                                               
