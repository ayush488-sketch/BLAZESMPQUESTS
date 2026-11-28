package com.ayush.blazesmpquests;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public class BlazeSmpQuests extends JavaPlugin implements CommandExecutor {

    private Economy economy;
    private QuestManager questManager;
    private QuestGUI questGUI;

    @Override
    public void onEnable() {
        if (!setupEconomy()) {
            getLogger().severe("Vault or EssentialsX Economy not found! Disabling BLAZESMPQUESTS.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        this.questManager = new QuestManager(this);
        this.questGUI = new QuestGUI(this, this.questManager);

        if (getCommand("quests") != null) {
            getCommand("quests").setExecutor(this);
        }

        getServer().getPluginManager().registerEvents(this.questGUI, this);
        getServer().getPluginManager().registerEvents(new QuestListeners(this.questManager), this);

        getLogger().info("BLAZESMPQUESTS enabled! Loaded " + questManager.getQuests().size() + " quests.");
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    public Economy getEconomy() {
        return economy;
    }

    public Component color(String text) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("blazesmpquests.admin") && !sender.isOp()) {
                sender.sendMessage(color("&cYou do not have permission to reload BLAZESMPQUESTS!"));
                return true;
            }
            reloadConfig();
            questManager.loadQuests();
            sender.sendMessage(color("&6&l[BLAZESMPQUESTS] &aReloaded " + questManager.getQuests().size() + " quests from config.yml!"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can open the /quests GUI.");
            return true;
        }

        questGUI.openCategoryGUI(player);
        return true;
    }
                                                      }
          
