package dev.nxo26.fastnpcs.commands;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.npc.Npc;
import dev.nxo26.fastnpcs.npc.NpcCommandEntry;
import dev.nxo26.fastnpcs.utils.Messages;
import dev.nxo26.fastnpcs.utils.Skin;
import dev.nxo26.fastnpcs.utils.SkinFetcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class NpcCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList(
            "create", "remove", "list", "info", "set", "command", "equip", "select", "import", "reload");
    private static final List<String> SET_KEYS = Arrays.asList(
            "skin", "nameplate-visible", "click-type", "permission", "cost",
            "look-close", "look-close-range", "realistic-looking",
            "talk-close", "talk-close-range", "random-talker", "random-talk-delay",
            "hologram", "hologram-line-height");
    private static final List<String> BOOLEAN_SET_KEYS = Arrays.asList(
            "nameplate-visible", "look-close", "realistic-looking", "talk-close", "random-talker", "hologram");
    private static final List<String> COMMAND_ACTIONS = Arrays.asList("add", "remove", "list");
    private static final List<String> COMMAND_TYPES = Arrays.asList("player", "console", "bungee");
    private static final List<String> CLICK_TYPES = Arrays.asList("left", "right", "both");
    private static final List<String> BOOLEAN_VALUES = Arrays.asList("true", "false");

    private final FastNPCS plugin;
    private String label = "fastnpcs";

    public NpcCommand(FastNPCS plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Messages messages = plugin.messages();
        this.label = label;
        if (!sender.hasPermission("fastnpcs.admin")) {
            messages.send(sender, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            help(sender);
            return true;
        }
        if (args[0].equalsIgnoreCase("help")) {
            if (args.length >= 2) {
                String sub = args[1].toLowerCase();
                if (!SUBCOMMANDS.contains(sub)) {
                    messages.send(sender, "general.unknown-subcommand", "%sub%", args[1], "%label%", label);
                    return true;
                }
                messages.send(sender, "general.help.header");
                messages.send(sender, "general.help.line",
                        "%usage%", syntax(sub),
                        "%description%", messages.raw("general.description." + sub));
                return true;
            }
            help(sender);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "create":
                return create(sender, args);
            case "remove":
                return remove(sender, args);
            case "list":
                return list(sender);
            case "info":
                return info(sender, args);
            case "set":
                return set(sender, args);
            case "command":
                return command(sender, args);
            case "equip":
                return equip(sender, args);
            case "select":
                return select(sender);
            case "import":
                return importCitizens(sender, args);
            case "reload":
                plugin.reloadConfig();
                messages.reload();
                plugin.npcs().refreshSkins();
                messages.send(sender, "npc.reloaded");
                return true;
            default:
                messages.send(sender, "general.unknown-subcommand",
                        "%sub%", args[0], "%label%", label);
                return true;
        }
    }

    private void help(CommandSender sender) {
        Messages messages = plugin.messages();
        sender.sendMessage(messages.raw("general.help.header"));
        for (String sub : SUBCOMMANDS) {
            sender.sendMessage(messages.raw("general.help.line",
                    "%usage%", syntax(sub),
                    "%description%", messages.raw("general.description." + sub)));
        }
        sender.sendMessage(messages.raw("general.help.footer", "%label%", label));
    }

    private void usage(CommandSender sender, String sub) {
        plugin.messages().send(sender, "general.missing-arguments");
        plugin.messages().send(sender, "general.usage", "%usage%", syntax(sub));
    }

    private String syntax(String sub) {
        return plugin.messages().raw("general.syntax." + sub, "%label%", label);
    }

    private boolean create(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (!(sender instanceof Player)) {
            messages.send(sender, "general.player-only");
            return true;
        }
        if (args.length < 2) {
            usage(sender, "create");
            return true;
        }
        Player player = (Player) sender;
        String name = args[1];
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            messages.send(sender, "npc.invalid-name", "%name%", name);
            return true;
        }
        if (plugin.npcs().get(name) != null) {
            messages.send(sender, "npc.exists", "%name%", name);
            return true;
        }
        String skinName = args.length >= 3 ? args[2] : name;
        Location location = player.getLocation();
        messages.send(sender, "npc.skin-fetching", "%name%", skinName);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Skin skin = SkinFetcher.fetch(skinName);
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (plugin.npcs().get(name) != null) {
                    return;
                }
                plugin.npcs().create(name, location, skin);
                messages.send(sender, "npc.created", "%name%", name);
                if (skin == null) {
                    messages.send(sender, "npc.skin-failed", "%name%", skinName);
                }
            });
        });
        return true;
    }

    private boolean remove(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 2) {
            usage(sender, "remove");
            return true;
        }
        if (!plugin.npcs().remove(args[1])) {
            messages.send(sender, "npc.not-found", "%name%", args[1], "%label%", label);
            return true;
        }
        messages.send(sender, "npc.removed", "%name%", args[1]);
        return true;
    }

    private boolean list(CommandSender sender) {
        Messages messages = plugin.messages();
        sender.sendMessage(messages.raw("npc.list.header"));
        if (plugin.npcs().all().isEmpty()) {
            sender.sendMessage(messages.raw("npc.list.empty", "%label%", label));
        } else {
            for (Npc npc : plugin.npcs().all()) {
                Location location = npc.getLocation();
                sender.sendMessage(messages.raw("npc.list.line",
                        "%name%", npc.getName(),
                        "%world%", location.getWorld().getName(),
                        "%x%", String.valueOf(location.getBlockX()),
                        "%y%", String.valueOf(location.getBlockY()),
                        "%z%", String.valueOf(location.getBlockZ())));
            }
        }
        sender.sendMessage(messages.raw("npc.list.footer", "%total%", String.valueOf(plugin.npcs().all().size())));
        return true;
    }

    private boolean info(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 2) {
            usage(sender, "info");
            return true;
        }
        Npc npc = plugin.npcs().get(args[1]);
        if (npc == null) {
            messages.send(sender, "npc.not-found", "%name%", args[1], "%label%", label);
            return true;
        }
        sender.sendMessage(messages.raw("npc.info.header", "%name%", npc.getName()));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "id", "%value%", String.valueOf(npc.getId())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "world", "%value%", npc.getLocation().getWorld().getName()));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "nameplate-visible", "%value%", String.valueOf(npc.isNameplateVisible())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "click-type", "%value%", npc.getClickType()));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "permission", "%value%", npc.getPermission()));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "cost", "%value%", String.valueOf(npc.getCost())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "look-close", "%value%", String.valueOf(npc.isLookCloseEnabled())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "random-talker", "%value%", String.valueOf(npc.isRandomTalker())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "hologram", "%value%", String.valueOf(npc.isHologramEnabled())));
        sender.sendMessage(messages.raw("npc.info.line", "%key%", "commands", "%value%", String.valueOf(npc.getCommands().size())));
        return true;
    }

    private boolean set(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 4) {
            usage(sender, "set");
            return true;
        }
        Npc npc = plugin.npcs().get(args[1]);
        if (npc == null) {
            messages.send(sender, "npc.not-found", "%name%", args[1], "%label%", label);
            return true;
        }
        String key = args[2].toLowerCase();
        String value = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
        if (key.equals("skin")) {
            messages.send(sender, "npc.skin-fetching", "%name%", value);
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                Skin skin = SkinFetcher.fetch(value);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (skin == null) {
                        messages.send(sender, "npc.skin-failed", "%name%", value);
                        return;
                    }
                    npc.setSkin(skin.value(), skin.signature());
                    npc.setSkinUuidName(value);
                    plugin.npcs().save();
                    plugin.npcs().respawn(npc);
                    messages.send(sender, "npc.set.done", "%key%", "skin", "%value%", value);
                });
            });
            return true;
        }
        switch (key) {
            case "nameplate-visible": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setNameplateVisible(parsed);
                break;
            }
            case "click-type":
                if (!CLICK_TYPES.contains(value.toLowerCase())) {
                    messages.send(sender, "npc.set.invalid-click-type", "%value%", value);
                    return true;
                }
                npc.setClickType(value.toLowerCase());
                break;
            case "permission":
                npc.setPermission(value);
                break;
            case "cost": {
                Double parsed = parseDouble(sender, value);
                if (parsed == null) {
                    return true;
                }
                npc.setCost(parsed);
                break;
            }
            case "look-close": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setLookCloseEnabled(parsed);
                break;
            }
            case "look-close-range": {
                Double parsed = parseDouble(sender, value);
                if (parsed == null) {
                    return true;
                }
                npc.setLookCloseRange(parsed);
                break;
            }
            case "realistic-looking": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setLookCloseRealistic(parsed);
                break;
            }
            case "talk-close": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setTalkCloseEnabled(parsed);
                break;
            }
            case "talk-close-range": {
                Double parsed = parseDouble(sender, value);
                if (parsed == null) {
                    return true;
                }
                npc.setTalkCloseRange(parsed);
                break;
            }
            case "random-talker": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setRandomTalker(parsed);
                break;
            }
            case "random-talk-delay": {
                Integer parsed = parseInt(sender, value);
                if (parsed == null) {
                    return true;
                }
                npc.setRandomTalkDelay(parsed);
                break;
            }
            case "hologram": {
                Boolean parsed = parseBoolean(sender, key, value);
                if (parsed == null) {
                    return true;
                }
                npc.setHologramEnabled(parsed);
                plugin.npcs().applyHologram(npc);
                break;
            }
            case "hologram-line-height": {
                Double parsed = parseDouble(sender, value);
                if (parsed == null) {
                    return true;
                }
                npc.setHologramLineHeight(parsed);
                plugin.npcs().applyHologram(npc);
                break;
            }
            default:
                messages.send(sender, "npc.set.invalid-key",
                        "%key%", key, "%keys%", String.join(", ", SET_KEYS));
                return true;
        }
        plugin.npcs().save();
        messages.send(sender, "npc.set.done", "%key%", key, "%value%", value);
        return true;
    }

    private boolean command(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 3) {
            usage(sender, "command");
            return true;
        }
        String action = args[1].toLowerCase();
        if (!COMMAND_ACTIONS.contains(action)) {
            messages.send(sender, "npc.command.invalid-action", "%action%", action);
            return true;
        }
        Npc npc = plugin.npcs().get(args[2]);
        if (npc == null) {
            messages.send(sender, "npc.not-found", "%name%", args[2], "%label%", label);
            return true;
        }
        switch (action) {
            case "add":
                if (args.length < 5) {
                    usage(sender, "command-add");
                    return true;
                }
                String type = args[3].toLowerCase();
                if (!COMMAND_TYPES.contains(type)) {
                    messages.send(sender, "npc.command.invalid-type", "%value%", type);
                    return true;
                }
                int commandStart = 4;
                String click = "both";
                if (args.length >= 6 && CLICK_TYPES.contains(args[4].toLowerCase())) {
                    click = args[4].toLowerCase();
                    commandStart = 5;
                }
                if (commandStart >= args.length) {
                    usage(sender, "command-add");
                    return true;
                }
                String value = String.join(" ", Arrays.copyOfRange(args, commandStart, args.length));
                npc.getCommands().add(new NpcCommandEntry(value, type, click, "", 0.0));
                plugin.npcs().save();
                messages.send(sender, "npc.command.added",
                        "%index%", String.valueOf(npc.getCommands().size()),
                        "%command%", value);
                return true;
            case "remove":
                if (args.length < 4) {
                    usage(sender, "command-remove");
                    return true;
                }
                Integer parsedIndex = parseInt(sender, args[3]);
                if (parsedIndex == null) {
                    return true;
                }
                int index = parsedIndex - 1;
                if (index < 0 || index >= npc.getCommands().size()) {
                    messages.send(sender, "npc.command.invalid-index",
                            "%index%", String.valueOf(parsedIndex),
                            "%total%", String.valueOf(npc.getCommands().size()));
                    return true;
                }
                npc.getCommands().remove(index);
                plugin.npcs().save();
                messages.send(sender, "npc.command.removed", "%index%", String.valueOf(parsedIndex));
                return true;
            case "list":
                sender.sendMessage(messages.raw("npc.command.list-header", "%name%", npc.getName()));
                if (npc.getCommands().isEmpty()) {
                    sender.sendMessage(messages.raw("npc.command.list-empty", "%label%", label));
                } else {
                    for (int i = 0; i < npc.getCommands().size(); i++) {
                        NpcCommandEntry entry = npc.getCommands().get(i);
                        sender.sendMessage(messages.raw("npc.command.list-line",
                                "%index%", String.valueOf(i + 1),
                                "%type%", entry.getType(),
                                "%click%", entry.getClick(),
                                "%command%", entry.getCommand()));
                    }
                }
                return true;
            default:
                messages.send(sender, "npc.command.invalid-action", "%action%", action);
                return true;
        }
    }

    private boolean equip(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (!(sender instanceof Player)) {
            messages.send(sender, "general.player-only");
            return true;
        }
        if (args.length < 2) {
            usage(sender, "equip");
            return true;
        }
        Npc npc = plugin.npcs().get(args[1]);
        if (npc == null) {
            messages.send(sender, "npc.not-found", "%name%", args[1], "%label%", label);
            return true;
        }
        if (args.length < 3 || !args[2].equalsIgnoreCase("clear")) {
            ItemStack[] armor = ((Player) sender).getInventory().getArmorContents();
            npc.setEquipment(0, ((Player) sender).getItemInHand());
            npc.setEquipment(1, armor[0]);
            npc.setEquipment(2, armor[1]);
            npc.setEquipment(3, armor[2]);
            npc.setEquipment(4, armor[3]);
            plugin.npcs().save();
            plugin.npcs().respawn(npc);
            messages.send(sender, "npc.equipped", "%name%", npc.getName());
            return true;
        }
        npc.clearEquipment();
        plugin.npcs().save();
        plugin.npcs().respawn(npc);
        messages.send(sender, "npc.equipment-cleared", "%name%", npc.getName());
        return true;
    }

    private boolean select(CommandSender sender) {
        Messages messages = plugin.messages();
        if (!(sender instanceof Player)) {
            messages.send(sender, "general.player-only");
            return true;
        }
        Player player = (Player) sender;
        Material material = Material.matchMaterial(plugin.getConfig().getString("npc.selection.item", "stick"));
        if (material == null) {
            material = Material.STICK;
        }
        player.getInventory().addItem(new ItemStack(material));
        messages.send(sender, "npc.selection-given");
        return true;
    }

    private boolean importCitizens(CommandSender sender, String[] args) {
        Messages messages = plugin.messages();
        if (args.length < 2) {
            usage(sender, "import");
            return true;
        }
        String fileName = args[1];
        File source = new File(plugin.getDataFolder(), fileName);
        if (!source.exists()) {
            source = new File(fileName);
        }
        int count = plugin.npcs().importCitizens(source);
        if (count < 0) {
            messages.send(sender, "npc.import.missing", "%file%", fileName);
            return true;
        }
        messages.send(sender, "npc.import.done", "%count%", String.valueOf(count), "%file%", fileName);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (!sender.hasPermission("fastnpcs.admin")) {
            return completions;
        }
        if (args.length == 1) {
            List<String> options = new ArrayList<>(SUBCOMMANDS);
            options.add("help");
            return filter(options, args[0]);
        }
        String sub = args[0].toLowerCase();
        if (args.length == 2) {
            if (sub.equals("help")) {
                return filter(SUBCOMMANDS, args[1]);
            }
            if (sub.equals("command")) {
                return filter(COMMAND_ACTIONS, args[1]);
            }
            if (sub.equals("remove") || sub.equals("info") || sub.equals("set") || sub.equals("equip")) {
                return filter(npcNames(), args[1]);
            }
        }
        if (sub.equals("equip") && args.length == 3) {
            return filter(Arrays.asList("clear"), args[2]);
        }
        if (sub.equals("set")) {
            if (args.length == 3) {
                return filter(SET_KEYS, args[2]);
            }
            if (args.length == 4 && args[2].equalsIgnoreCase("click-type")) {
                return filter(CLICK_TYPES, args[3]);
            }
            if (args.length == 4 && BOOLEAN_SET_KEYS.contains(args[2].toLowerCase())) {
                return filter(BOOLEAN_VALUES, args[3]);
            }
        }
        if (sub.equals("command")) {
            if (args.length == 3) {
                return filter(npcNames(), args[2]);
            }
            if (args.length == 4 && args[1].equalsIgnoreCase("add")) {
                return filter(COMMAND_TYPES, args[3]);
            }
            if (args.length == 5 && args[1].equalsIgnoreCase("add")) {
                return filter(CLICK_TYPES, args[4]);
            }
            if (args.length == 4 && args[1].equalsIgnoreCase("remove")) {
                Npc npc = plugin.npcs().get(args[2]);
                if (npc != null) {
                    List<String> indexes = new ArrayList<>();
                    for (int i = 1; i <= npc.getCommands().size(); i++) {
                        indexes.add(String.valueOf(i));
                    }
                    return filter(indexes, args[3]);
                }
            }
        }
        return completions;
    }

    private List<String> npcNames() {
        List<String> names = new ArrayList<>();
        for (Npc npc : plugin.npcs().all()) {
            names.add(npc.getName());
        }
        return names;
    }

    private Integer parseInt(CommandSender sender, String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            plugin.messages().send(sender, "general.invalid-number", "%value%", value);
            return null;
        }
    }

    private Boolean parseBoolean(CommandSender sender, String key, String value) {
        if (value.equalsIgnoreCase("true")) {
            return true;
        }
        if (value.equalsIgnoreCase("false")) {
            return false;
        }
        plugin.messages().send(sender, "general.invalid-boolean", "%key%", key);
        return null;
    }

    private Double parseDouble(CommandSender sender, String value) {
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException exception) {
            plugin.messages().send(sender, "general.invalid-number", "%value%", value);
            return null;
        }
    }

    private static List<String> filter(List<String> options, String prefix) {
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase().startsWith(prefix.toLowerCase())) {
                result.add(option);
            }
        }
        return result;
    }
}
