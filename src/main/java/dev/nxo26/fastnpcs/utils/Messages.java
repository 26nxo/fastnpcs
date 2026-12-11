package dev.nxo26.fastnpcs.utils;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

public final class Messages {

    private final JavaPlugin plugin;
    private FileConfiguration config;
    private String prefix;

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "lang.yml");
        if (!file.exists()) {
            plugin.saveResource("lang.yml", false);
        }
        this.config = YamlConfiguration.loadConfiguration(file);
        this.prefix = color(config.getString("prefix", ""));
    }

    public void reload() {
        load();
    }

    public String message(String key, String... replacements) {
        String raw = config.getString(key);
        if (raw == null) {
            return color("&cmissing lang key: " + key);
        }
        return prefix + apply(color(raw), replacements);
    }

    public String raw(String key, String... replacements) {
        return apply(color(config.getString(key, "")), replacements);
    }

    public void send(CommandSender sender, String key, String... replacements) {
        sender.sendMessage(message(key, replacements));
    }

    public static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    private static String apply(String text, String... replacements) {
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            text = text.replace(replacements[i], replacements[i + 1]);
        }
        return text;
    }
}
