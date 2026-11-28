package com.ayush.blazesmpquests;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.*;

public class QuestManager {

    private final BlazeSmpQuests plugin;
    private File dataFile;
    private FileConfiguration dataConfig;
    private final Map<String, Quest> quests = new LinkedHashMap<>();

    public QuestManager(BlazeSmpQuests plugin) {
        this.plugin = plugin;
        generateDefaultQuestsIfMissing();
        loadDataFile();
        loadQuests();
    }

    public Map<String, Quest> getQuests() {
        return quests;
    }

    private void loadDataFile() {
        dataFile = new File(plugin.getDataFolder(), "playerdata.yml");
        if (!dataFile.exists()) {
            try {
                dataFile.createNewFile();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        dataConfig = YamlConfiguration.loadConfiguration(dataFile);
    }

    public void saveData() {
        try {
            dataConfig.save(dataFile);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void loadQuests() {
        quests.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("quests");
        if (sec == null) return;

        for (String id : sec.getKeys(false)) {
            ConfigurationSection q = sec.getConfigurationSection(id);
            if (q == null) continue;

            Material mat = Material.matchMaterial(q.getString("icon", "PAPER"));
            if (mat == null || !mat.isItem()) mat = Material.PAPER;

            quests.put(id, new Quest(
                    id,
                    q.getString("category", "DAILY").toUpperCase(),
                    q.getString("difficulty", "EASY").toUpperCase(),
                    mat,
                    q.getString("name", id),
                    q.getStringList("description"),
                    q.getString("type", "BREAK").toUpperCase(),
                    q.getString("target", "NONE").toUpperCase(),
                    q.getInt("amount", 1),
                    q.getDouble("money", 0),
                    q.getInt("xp-points", 0),
                    q.getInt("xp-levels", 0),
                    q.getStringList("commands"),
                    q.getBoolean("one-time-global", false)
            ));
        }
    }

    private String getPeriodKey(String category) {
        LocalDate now = LocalDate.now();
        return switch (category) {
            case "DAILY" -> now.toString();
            case "WEEKLY" -> now.getYear() + "-W" + now.get(WeekFields.ISO.weekOfWeekBasedYear());
            case "MONTHLY" -> now.getYear() + "-M" + now.getMonthValue();
            default -> "PERMANENT";
        };
    }

    public void checkReset(Player p, Quest q) {
        String path = "players." + p.getUniqueId() + "." + q.id();
        String currentPeriod = getPeriodKey(q.category());
        String savedPeriod = dataConfig.getString(path + ".period", "");
        if (!currentPeriod.equals(savedPeriod)) {
            dataConfig.set(path + ".period", currentPeriod);
            dataConfig.set(path + ".progress", 0);
            dataConfig.set(path + ".claimed", false);
        }
    }

    public int getProgress(Player p, Quest q) {
        checkReset(p, q);
        return dataConfig.getInt("players." + p.getUniqueId() + "." + q.id() + ".progress", 0);
    }

    public boolean isClaimed(Player p, Quest q) {
        checkReset(p, q);
        return dataConfig.getBoolean("players." + p.getUniqueId() + "." + q.id() + ".claimed", false);
    }

    public String getGlobalWinner(String questId) {
        return dataConfig.getString("global-winners." + questId, null);
    }

    public void addProgress(Player p, String type, String target, int amount) {
        boolean changed = false;
        for (Quest q : quests.values()) {
            if (!q.type().equals(type)) continue;
            if (!q.target().equals("NONE") && !q.target().equals(target)) continue;
            if (q.oneTimeGlobal() && getGlobalWinner(q.id()) != null) continue;

            checkReset(p, q);
            String path = "players." + p.getUniqueId() + "." + q.id();
            if (dataConfig.getBoolean(path + ".claimed", false)) continue;

            int current = dataConfig.getInt(path + ".progress", 0);
            if (current < q.amount()) {
                int next = Math.min(q.amount(), current + amount);
                dataConfig.set(path + ".progress", next);
                changed = true;
                if (next >= q.amount()) {
                    p.sendMessage(plugin.color("&6&l[BLAZESMPQUESTS] &aQuest Completed: " + q.name() + " &7- Type &e/quests &7to claim!"));
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.5f);
                }
            }
        }
        if (changed) saveData();
    }

    public boolean claimQuest(Player p, Quest q) {
        checkReset(p, q);
        if (q.oneTimeGlobal() && getGlobalWinner(q.id()) != null) {
            p.sendMessage(plugin.color("&cThis Challenge was already won by &e" + getGlobalWinner(q.id()) + "&c!"));
            return false;
        }

        String path = "players." + p.getUniqueId() + "." + q.id();
        int progress = dataConfig.getInt(path + ".progress", 0);
        boolean claimed = dataConfig.getBoolean(path + ".claimed", false);

        if (claimed || progress < q.amount()) return false;

        dataConfig.set(path + ".claimed", true);
        if (q.money() > 0) plugin.getEconomy().depositPlayer(p, q.money());
        if (q.xpPoints() > 0) p.giveExp(q.xpPoints());
        if (q.xpLevels() > 0) p.giveExpLevels(q.xpLevels());

        for (String cmd : q.commands()) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd.replace("%player%", p.getName()));
        }

        if (q.oneTimeGlobal()) {
            dataConfig.set("global-winners." + q.id(), p.getName());
            Bukkit.broadcast(plugin.color("&4&l[END WAR WINNER] &e&l" + p.getName() + " &6completed &c" + q.name() + " &6and claimed the grand reward!"));
        }

        saveData();
        p.sendMessage(plugin.color("&6&l[BLAZESMPQUESTS] &aReward Claimed: " + q.name()));
        p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        return true;
    }

    private void generateDefaultQuestsIfMissing() {
        File cfgFile = new File(plugin.getDataFolder(), "config.yml");
        if (cfgFile.exists()) return;
        plugin.getDataFolder().mkdirs();
        FileConfiguration cfg = plugin.getConfig();

        addCfg(cfg, "daily_login", "DAILY", "EASY", "CLOCK", "&aDaily Server Login",
                List.of("&7What to do: Join the server today!"), "LOGIN", "NONE", 1, 200, 50, 0, List.of(), false);

        addCfg(cfg, "extreme_netherite_stack", "PERMANENT", "EXTREME", "NETHERITE_INGOT", "&c&lNetherite Stack Master",
                List.of("&7What to do: Craft a full stack (64)", "&7of Netherite Ingots!"), "CRAFT", "NETHERITE_INGOT", 64, 50000000, 0, 200, List.of(), false);

        addCfg(cfg, "challenge_ender_dragon", "PERMANENT", "CHALLENGE", "DRAGON_HEAD", "&4&l[END WAR] Slay The Ender Dragon",
                List.of("&c&lONLY ONE PLAYER CAN CLAIM THIS!", "&7What to do: Defeat the Ender Dragon after", "&7the End opens to win the End War!"),
                "KILL", "ENDER_DRAGON", 1, 100000000, 0, 1000, List.of("crate key give %player% dragon_key 5"), true);

        addCfg(cfg, "challenge_dragon_egg", "PERMANENT", "CHALLENGE", "DRAGON_EGG", "&4&l[END WAR] Claim The Dragon Egg",
                List.of("&c&lONLY ONE PLAYER CAN CLAIM THIS!", "&7What to do: Be the first player to pick up", "&7the Dragon Egg in your inventory!"),
                "PICKUP", "DRAGON_EGG", 1, 120000000, 0, 1000, List.of("crate key give %player% dragon_key 5"), true);

        String[][] mineList = {
                {"COAL_ORE", "Coal", "EASY", "DAILY", "32", "350", "60", "0"},
                {"COPPER_ORE", "Copper", "EASY", "DAILY", "48", "400", "70", "0"},
                {"IRON_ORE", "Iron", "EASY", "DAILY", "32", "500", "80", "0"},
                {"OAK_LOG", "Oak Wood", "EASY", "DAILY", "64", "300", "50", "0"},
                {"COBBLESTONE", "Cobblestone", "EASY", "DAILY", "128", "250", "40", "0"},
                {"SAND", "Sand", "EASY", "DAILY", "128", "250", "40", "0"},
                {"WHEAT", "Wheat Crops", "EASY", "DAILY", "64", "300", "50", "0"},
                {"GOLD_ORE", "Gold", "NORMAL", "WEEKLY", "128", "2500", "200", "0"},
                {"REDSTONE_ORE", "Redstone", "NORMAL", "WEEKLY", "256", "3000", "250", "0"},
                {"LAPIS_ORE", "Lapis", "NORMAL", "WEEKLY", "128", "2800", "220", "0"},
                {"DEEPSLATE_IRON_ORE", "Deepslate Iron", "NORMAL", "WEEKLY", "256", "4000", "300", "0"},
                {"NETHER_QUARTZ_ORE", "Nether Quartz", "NORMAL", "WEEKLY", "256", "3500", "280", "0"},
                {"STONE", "Stone", "NORMAL", "WEEKLY", "1000", "3200", "250", "0"},
                {"DIAMOND_ORE", "Diamond Ore", "HARD", "MONTHLY", "256", "25000", "0", "15"},
                {"DEEPSLATE_DIAMOND_ORE", "Deepslate Diamond", "HARD", "MONTHLY", "512", "45000", "0", "25"},
                {"EMERALD_ORE", "Emerald Ore", "HARD", "MONTHLY", "64", "30000", "0", "20"},
                {"OBSIDIAN", "Obsidian", "HARD", "MONTHLY", "256", "20000", "0", "15"},
                {"ANCIENT_DEBRIS", "Ancient Debris", "MYTHIC", "PERMANENT", "64", "2500000", "0", "50"},
                {"ANCIENT_DEBRIS", "Ancient Debris Master", "MYTHIC", "PERMANENT", "128", "6000000", "0", "80"},
                {"DEEPSLATE_DIAMOND_ORE", "Diamond Tycoon", "MYTHIC", "PERMANENT", "2000", "4000000", "0", "65"},
                {"EMERALD_ORE", "Emerald Baron", "MYTHIC", "PERMANENT", "500", "5000000", "0", "75"},
                {"OBSIDIAN", "Obsidian Destroyer", "MYTHIC", "PERMANENT", "2500", "3500000", "0", "60"},
                {"SPAWNER", "Spawner Breaker", "MYTHIC", "PERMANENT", "25", "4500000", "0", "70"},
                {"ANCIENT_DEBRIS", "Nether Core Miner", "EXTREME", "PERMANENT", "512", "25000000", "0", "150"},
                {"DEEPSLATE_DIAMOND_ORE", "Ultimate Diamond God", "EXTREME", "PERMANENT", "10000", "30000000", "0", "160"},
                {"STONE", "World Eater", "EXTREME", "PERMANENT", "100000", "20000000", "0", "140"}
        };
        int idx = 1;
        for (String[] m : mineList) {
            addCfg(cfg, "mine_" + idx++, m[3], m[2], m[0], "&bMine " + m[1] + " (" + m[4] + ")",
                    List.of("&7What to do: Break &f" + m[4] + "x " + m[1] + "&7."),
                    "BREAK", m[0], Integer.parseInt(m[4]), Double.parseDouble(m[5]), Integer.parseInt(m[6]), Integer.parseInt(m[7]), List.of(), false);
        }

        String[][] killList = {
                {"ZOMBIE", "Zombies", "EASY", "DAILY", "25", "300", "50", "0"},
                {"SKELETON", "Skeletons", "EASY", "DAILY", "25", "350", "60", "0"},
                {"CREEPER", "Creepers", "EASY", "DAILY", "15", "400", "65", "0"},
                {"SPIDER", "Spiders", "EASY", "DAILY", "25", "300", "50", "0"},
                {"COW", "Cows", "EASY", "DAILY", "20", "250", "40", "0"},
                {"PIG", "Pigs", "EASY", "DAILY", "20", "250", "40", "0"},
                {"ENDERMAN", "Endermen", "NORMAL", "WEEKLY", "100", "3000", "250", "0"},
                {"BLAZE", "Blazes", "NORMAL", "WEEKLY", "80", "3500", "300", "0"},
                {"WITCH", "Witches", "NORMAL", "WEEKLY", "40", "2800", "220", "0"},
                {"PILLAGER", "Pillagers", "NORMAL", "WEEKLY", "100", "3200", "250", "0"},
                {"HOGLIN", "Hoglins", "NORMAL", "WEEKLY", "60", "3000", "240", "0"},
                {"PHANTOM", "Phantoms", "NORMAL", "WEEKLY", "50", "3200", "260", "0"},
                {"WITHER_SKELETON", "Wither Skeletons", "HARD", "MONTHLY", "250", "35000", "0", "20"},
                {"GHAST", "Ghasts", "HARD", "MONTHLY", "100", "25000", "0", "15"},
                {"RAVAGER", "Ravagers", "HARD", "MONTHLY", "30", "30000", "0", "18"},
                {"SHULKER", "Shulkers", "HARD", "MONTHLY", "150", "40000", "0", "22"},
                {"ELDER_GUARDIAN", "Elder Guardians", "MYTHIC", "PERMANENT", "15", "4000000", "0", "60"},
                {"WITHER", "Withers", "MYTHIC", "PERMANENT", "10", "6500000", "0", "85"},
                {"WARDEN", "Wardens", "MYTHIC", "PERMANENT", "5", "8000000", "0", "95"},
                {"BREEZE", "Breezes", "MYTHIC", "PERMANENT", "200", "3500000", "0", "55"},
                {"EVOKER", "Evokers", "MYTHIC", "PERMANENT", "100", "4500000", "0", "65"},
                {"PLAYER", "PvP Kills", "MYTHIC", "PERMANENT", "100", "7000000", "0", "90"},
                {"WARDEN", "Warden Annihilator", "EXTREME", "PERMANENT", "25", "35000000", "0", "175"},
                {"WITHER", "Wither Slayer God", "EXTREME", "PERMANENT", "50", "40000000", "0", "185"},
                {"PLAYER", "Server Warlord (PvP)", "EXTREME", "PERMANENT", "500", "45000000", "0", "190"}
        };
        idx = 1;
        for (String[] k : killList) {
            addCfg(cfg, "kill_" + idx++, k[3], k[2], "DIAMOND_SWORD", "&cSlay " + k[1] + " (" + k[4] + ")",
                    List.of("&7What to do: Defeat &f" + k[4] + "x " + k[1] + "&7."),
                    "KILL", k[0], Integer.parseInt(k[4]), Double.parseDouble(k[5]), Integer.parseInt(k[6]), Integer.parseInt(k[7]), List.of(), false);
        }

        String[][] craftList = {
                {"BREAD", "Bread", "EASY", "DAILY", "32", "250", "45", "0"},
                {"TORCH", "Torches", "EASY", "DAILY", "64", "200", "40", "0"},
                {"GOLDEN_APPLE", "Golden Apples", "NORMAL", "WEEKLY", "16", "4000", "300", "0"},
                {"ENDER_EYE", "Eyes of Ender", "NORMAL", "WEEKLY", "16", "4500", "320", "0"},
                {"BOOKSHELF", "Bookshelves", "NORMAL", "WEEKLY", "30", "3000", "240", "0"},
                {"TNT", "TNT Blocks", "NORMAL", "WEEKLY", "64", "3800", "280", "0"},
                {"END_CRYSTAL", "End Crystals", "HARD", "MONTHLY", "32", "35000", "0", "20"},
                {"RESPAWN_ANCHOR", "Respawn Anchors", "HARD", "MONTHLY", "16", "30000", "0", "18"},
                {"DIAMOND_BLOCK", "Diamond Blocks", "HARD", "MONTHLY", "32", "45000", "0", "25"},
                {"BEACON", "Beacons", "MYTHIC", "PERMANENT", "10", "7500000", "0", "90"},
                {"NETHERITE_BLOCK", "Netherite Blocks", "MYTHIC", "PERMANENT", "8", "9000000", "0", "100"},
                {"END_CRYSTAL", "Crystal PvP Master", "MYTHIC", "PERMANENT", "256", "5000000", "0", "70"},
                {"NETHERITE_BLOCK", "Netherite Empire", "EXTREME", "PERMANENT", "32", "48000000", "0", "195"},
                {"BEACON", "Beacon Architect", "EXTREME", "PERMANENT", "64", "42000000", "0", "180"}
        };
        idx = 1;
        for (String[] c : craftList) {
            addCfg(cfg, "craft_" + idx++, c[3], c[2], c[0], "&6Craft " + c[1] + " (" + c[4] + ")",
                    List.of("&7What to do: Craft &f" + c[4] + "x " + c[1] + "&7."),
                    "CRAFT", c[0], Integer.parseInt(c[4]), Double.parseDouble(c[5]), Integer.parseInt(c[6]), Integer.parseInt(c[7]), List.of(), false);
        }

        String[] smeltMats = {"IRON_INGOT", "GOLD_INGOT", "COPPER_INGOT", "GLASS", "COOKED_BEEF", "BRICK", "TERRACOTTA", "SMOOTH_STONE"};
        for (int i = 0; i < smeltMats.length; i++) {
            String mat = smeltMats[i];
            addCfg(cfg, "smelt_daily_" + (i + 1), "DAILY", "EASY", mat, "&aDaily Smelt: " + mat,
                    List.of("&7What to do: Smelt 32x " + mat + " in a furnace."), "SMELT", mat, 32, 350, 60, 0, List.of(), false);
            addCfg(cfg, "smelt_weekly_" + (i + 1), "WEEKLY", "NORMAL", mat, "&eWeekly Smelt: " + mat,
                    List.of("&7What to do: Smelt 256x " + mat + " in a furnace."), "SMELT", mat, 256, 2800, 220, 0, List.of(), false);
            addCfg(cfg, "smelt_monthly_" + (i + 1), "MONTHLY", "HARD", mat, "&6Monthly Smelt: " + mat,
                    List.of("&7What to do: Smelt 1024x " + mat + " in a furnace."), "SMELT", mat, 1024, 22000, 0, 15, List.of(), false);
            addCfg(cfg, "smelt_mythic_" + (i + 1), "PERMANENT", "MYTHIC", mat, "&dMythic Smelter: " + mat,
                    List.of("&7What to do: Smelt 10,000x " + mat + " total."), "SMELT", mat, 10000, 3000000, 0, 55, List.of(), false);
            addCfg(cfg, "smelt_extreme_" + (i + 1), "PERMANENT", "EXTREME", mat, "&c&lExtreme Smelter: " + mat,
                    List.of("&7What to do: Smelt 50,000x " + mat + " total!"), "SMELT", mat, 50000, 18000000, 0, 130, List.of(), false);
        }

        addCfg(cfg, "fish_daily", "DAILY", "EASY", "FISHING_ROD", "&aDaily Fisherman",
                List.of("&7What to do: Catch 10 items while fishing."), "FISH", "NONE", 10, 300, 55, 0, List.of(), false);
        addCfg(cfg, "fish_weekly", "WEEKLY", "NORMAL", "FISHING_ROD", "&eWeekly Angler",
                List.of("&7What to do: Catch 75 items while fishing."), "FISH", "NONE", 75, 3200, 250, 0, List.of(), false);
        addCfg(cfg, "fish_monthly", "MONTHLY", "HARD", "FISHING_ROD", "&6Monthly Sea Master",
                List.of("&7What to do: Catch 300 items while fishing."), "FISH", "NONE", 300, 25000, 0, 18, List.of(), false);
        addCfg(cfg, "fish_mythic", "PERMANENT", "MYTHIC", "FISHING_ROD", "&dMythic Ocean King",
                List.of("&7What to do: Catch 2,500 items while fishing."), "FISH", "NONE", 2500, 3500000, 0, 60, List.of(), false);

        addCfg(cfg, "enchant_daily", "DAILY", "EASY", "ENCHANTING_TABLE", "&aDaily Enchanter",
                List.of("&7What to do: Enchant 3 items on an Enchanting Table."), "ENCHANT", "NONE", 3, 400, 70, 0, List.of(), false);
        addCfg(cfg, "enchant_weekly", "WEEKLY", "NORMAL", "ENCHANTING_TABLE", "&eWeekly Mage",
                List.of("&7What to do: Enchant 25 items on an Enchanting Table."), "ENCHANT", "NONE", 25, 3500, 280, 0, List.of(), false);
        addCfg(cfg, "enchant_monthly", "MONTHLY", "HARD", "ENCHANTING_TABLE", "&6Monthly Archmage",
                List.of("&7What to do: Enchant 100 items on an Enchanting Table."), "ENCHANT", "NONE", 100, 28000, 0, 20, List.of(), false);
        addCfg(cfg, "enchant_mythic", "PERMANENT", "MYTHIC", "ENCHANTING_TABLE", "&dMythic Grand Wizard",
                List.of("&7What to do: Enchant 1,000 items on an Enchanting Table."), "ENCHANT", "NONE", 1000, 4000000, 0, 65, List.of(), false);

        plugin.saveConfig();
    }

    private void addCfg(FileConfiguration cfg, String id, String cat, String diff, String icon, String name,
                        List<String> desc, String type, String target, int amt, double money,
                        int xpPts, int xpLvls, List<String> cmds, boolean globalOnce) {
        String p = "quests." + id + ".";
        cfg.set(p + "category", cat);
        cfg.set(p + "difficulty", diff);
        cfg.set(p + "icon", icon);
        cfg.set(p + "name", name);
        cfg.set(p + "description", desc);
        cfg.set(p + "type", type);
        cfg.set(p + "target", target);
        cfg.set(p + "amount", amt);
        cfg.set(p + "money", money);
        cfg.set(p + "xp-points", xpPts);
        cfg.set(p + "xp-levels", xpLvls);
        cfg.set(p + "commands", cmds);
        cfg.set(p + "one-time-global", globalOnce);
    }
              }
          
