package com.agevate.creamcurrency.config;

import com.agevate.creamcurrency.CreamCurrency;
import java.io.File;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public final class CommandConfig {
    private static final List<String> BASE_TAB_COMPLETIONS = List.of("balance", "pay", "top", "toggle");

    public enum SubCommand {
        BALANCE, PAY, TOP, GIVE, SET, REMOVE, TOGGLE
    }

    private final CreamCurrency plugin;
    private final Map<String, SubCommand> aliasToCommand = new HashMap<>();
    private final Map<Integer, String> topColors = new HashMap<>();
    private String topHeader;
    private String topEntry;
    private String topEmpty;
    private String topLoading;
    private String topTotal;
    private String topPage;
    private String topDefaultColor;

    public CommandConfig(CreamCurrency plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File file = new File(this.plugin.getDataFolder(), "commands.yml");
        if (!file.exists()) {
            this.plugin.saveResource("commands.yml", false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        loadAliases(config.getConfigurationSection("subcommands"));
        loadMessages(config.getConfigurationSection("command-messages"));
        this.plugin.getLogger().info("Command configuration loaded.");
    }

    private void loadAliases(ConfigurationSection subcommands) {
        this.aliasToCommand.clear();
        if (subcommands == null) {
            Map<SubCommand, Set<String>> defaults = new EnumMap<>(SubCommand.class);
            defaults.put(SubCommand.BALANCE, Set.of("balance", "bal", "b"));
            defaults.put(SubCommand.PAY, Set.of("pay", "transfer", "ver"));
            defaults.put(SubCommand.TOP, Set.of("top", "baltop", "leaderboard"));
            defaults.put(SubCommand.GIVE, Set.of("give", "add", "ekle"));
            defaults.put(SubCommand.SET, Set.of("set", "ayarla"));
            defaults.put(SubCommand.REMOVE, Set.of("remove", "take", "cikar"));
            defaults.put(SubCommand.TOGGLE, Set.of("toggle", "kapasit", "ac"));
            defaults.forEach((cmd, names) -> names.forEach(n -> this.aliasToCommand.put(n, cmd)));
            return;
        }
        for (SubCommand cmd : SubCommand.values()) {
            String cmdName = cmd.name().toLowerCase(Locale.ROOT);
            Set<String> names = new HashSet<>();
            names.add(cmdName);
            ConfigurationSection section = subcommands.getConfigurationSection(cmdName);
            if (section != null) {
                for (String alias : section.getStringList("aliases")) {
                    names.add(alias.toLowerCase(Locale.ROOT));
                }
            }
            for (String name : names) {
                this.aliasToCommand.put(name, cmd);
            }
        }
    }

    private void loadMessages(ConfigurationSection messages) {
        this.topColors.clear();
        if (messages == null) {
            this.topHeader = "&e&l----- %currency% Top %limit% -----";
            this.topEntry = "%color%#%rank% &f%player% &8- &a%balance%";
            this.topEmpty = "&7No data found.";
            this.topLoading = "&7Loading...";
            this.topTotal = "&7Total Economy: &a%amount%";
            this.topPage = "&7Page: %page%";
            this.topDefaultColor = "&7";
            this.topColors.put(1, "&6&l");
            this.topColors.put(2, "&f&l");
            this.topColors.put(3, "&c&l");
            return;
        }
        this.topHeader = messages.getString("top-header", "&e&l----- %currency% Top %limit% -----");
        this.topEntry = messages.getString("top-entry", "%color%#%rank% &f%player% &8- &a%balance%");
        this.topEmpty = messages.getString("top-empty", "&7No data found.");
        this.topLoading = messages.getString("top-loading", "&7Loading...");
        this.topTotal = messages.getString("top-total", "&7Total Economy: &a%amount%");
        this.topPage = messages.getString("top-page", "&7Page: %page%");
        this.topDefaultColor = "&7";
        ConfigurationSection colors = messages.getConfigurationSection("top-colors");
        if (colors != null) {
            for (String key : colors.getKeys(false)) {
                if (key.equalsIgnoreCase("default")) {
                    this.topDefaultColor = colors.getString(key, "&7");
                } else {
                    try {
                        this.topColors.put(Integer.parseInt(key), colors.getString(key));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
    }

    public SubCommand matchSubCommand(String input) {
        return this.aliasToCommand.get(input.toLowerCase(Locale.ROOT));
    }

    public List<String> getTabCompletions() {
        return BASE_TAB_COMPLETIONS;
    }

    public String getTopHeader() {
        return this.topHeader;
    }

    public String getTopEntry() {
        return this.topEntry;
    }

    public String getTopEmpty() {
        return this.topEmpty;
    }

    public String getTopLoading() {
        return this.topLoading;
    }

    public String getTopTotal() {
        return this.topTotal;
    }

    public String getTopPage() {
        return this.topPage;
    }

    public String getTopColor(int rank) {
        return this.topColors.getOrDefault(rank, this.topDefaultColor);
    }
}
