package dev.nxo26.fastnpcs.commands;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.npc.Npc;
import dev.nxo26.fastnpcs.utils.Messages;
import dev.nxo26.fastnpcs.utils.Skin;
import dev.nxo26.fastnpcs.utils.SkinFetcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class NpcCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList("create", "remove", "action", "list", "reload");

    private final FastNPCS plugin;

    public NpcCommand(FastNPCS plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages messages = plugin.messages();
        if (!sender.hasPermission("fastnpcs.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            messages.send(sender, "usage");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "create":
                return create(sender, args);
            case "remove":
                return remove(sender, args);
            case "action":
                return action(sender, args);
            case "list":
                return list(sender);
            case "reload":
                messages.reload();
                messages.send(sender, "reloaded");
                return true;
            default:
                messages.send(sender, "unknown-subcommand");
                return true;
        }
    }

    private boolean create(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (!(sender instanceof Player)) {
            messages.send(sender, "player-only");
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "usage");
            return true;
        }
        Player player = (Player) sender;
        String name = args[1];
        if (plugin.npcs().get(name) != null) {
            messages.send(sender, "npc-exists", "%name%", name);
            return true;
        }
        String skinName = args.length >= 3 ? args[2] : name;
        Location location = player.getLocation();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Skin skin = SkinFetcher.fetch(skinName);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (plugin.npcs().get(name) != null) {
                    return;
                }
                plugin.npcs().create(name, location, "", skin);
                messages.send(sender, "npc-created", "%name%", name);
                if (skin == null) {
                    messages.send(sender, "skin-fetch-failed", "%name%", skinName);
                }
            });
        });
        return true;
    }

    private boolean remove(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 2) {
            messages.send(sender, "usage");
            return true;
        }
        if (!plugin.npcs().remove(args[1])) {
            messages.send(sender, "npc-not-found", "%name%", args[1]);
            return true;
        }
        messages.send(sender, "npc-removed", "%name%", args[1]);
        return true;
    }

    private boolean action(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 3) {
            messages.send(sender, "usage");
            return true;
        }
        Npc npc = plugin.npcs().get(args[1]);
        if (npc == null) {
            messages.send(sender, "npc-not-found", "%name%", args[1]);
            return true;
        }
        String action = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        npc.setAction(action);
        plugin.npcs().save();
        messages.send(sender, "action-set", "%name%", npc.getName(), "%action%", action);
        return true;
    }

    private boolean list(CommandSender sender) {
        Messages messages = plugin.messages();
        sender.sendMessage(messages.raw("npc-list-header"));
        if (plugin.npcs().all().isEmpty()) {
            sender.sendMessage(messages.raw("npc-list-empty"));
        } else {
            for (Npc npc : plugin.npcs().all()) {
                Location location = npc.getLocation();
                sender.sendMessage(messages.raw("npc-list-entry",
                        "%name%", npc.getName(),
                        "%world%", location.getWorld().getName(),
                        "%x%", String.valueOf(location.getBlockX()),
                        "%y%", String.valueOf(location.getBlockY()),
                        "%z%", String.valueOf(location.getBlockZ())));
            }
        }
        sender.sendMessage(messages.raw("npc-list-footer", "%total%", String.valueOf(plugin.npcs().all().size())));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (!sender.hasPermission("fastnpcs.admin")) {
            return completions;
        }
        if (args.length == 1) {
            for (String subcommand : SUBCOMMANDS) {
                if (subcommand.startsWith(args[0].toLowerCase())) {
                    completions.add(subcommand);
                }
            }
        } else if (args.length == 2 && !args[0].equalsIgnoreCase("create") && !args[0].equalsIgnoreCase("list")) {
            for (Npc npc : plugin.npcs().all()) {
                if (npc.getName().toLowerCase().startsWith(args[1].toLowerCase())) {
                    completions.add(npc.getName());
                }
            }
        }
        return completions;
    }
}
