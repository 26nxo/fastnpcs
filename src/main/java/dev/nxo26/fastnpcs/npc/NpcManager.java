package dev.nxo26.fastnpcs.npc;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.utils.Skin;
import dev.nxo26.fastnpcs.utils.SkinFetcher;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcManager {

    private static final int TICK_INTERVAL = 5;

    private final FastNPCS plugin;
    private final File file;
    private final Map<String, Npc> npcs = new LinkedHashMap<>();
    private final Map<Integer, Npc> byEntityId = new ConcurrentHashMap<>();
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();
    private int lastCreatedId;
    private int tickCounter;

    public NpcManager(FastNPCS plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), plugin.getConfig().getString("storage.file", "npcs.yml"));
    }

    public void load() {
        npcs.clear();
        byEntityId.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        lastCreatedId = yaml.getInt("last-created-npc-id", 0);
        ConfigurationSection root = yaml.getConfigurationSection("npc");
        if (root == null) {
            return;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            try {
                Npc npc = read(Integer.parseInt(key.trim()), section);
                if (npc != null) {
                    register(npc);
                }
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("skipping invalid npc '" + key + "': " + exception.getMessage());
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("last-created-npc-id", lastCreatedId);
        for (Npc npc : npcs.values()) {
            write(yaml, npc);
        }
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                return;
            }
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("could not save " + file.getName() + ": " + exception.getMessage());
        }
    }

    public Npc get(String name) {
        return npcs.get(name.toLowerCase(Locale.ROOT));
    }

    public Npc getByEntityId(int entityId) {
        return byEntityId.get(entityId);
    }

    public Collection<Npc> all() {
        return npcs.values();
    }

    public boolean isSelectionItem(Player player) {
        Material material = Material.matchMaterial(plugin.getConfig().getString("npc.selection.item", "stick"));
        return material != null && player.getItemInHand() != null && player.getItemInHand().getType() == material;
    }

    public void create(String name, Location location, Skin skin) {
        Npc npc = new Npc(++lastCreatedId, name);
        applyDefaults(npc);
        npc.setLocation(location.clone());
        npc.setBodyYaw(location.getYaw());
        if (skin != null) {
            npc.setSkin(skin.value(), skin.signature());
        }
        npc.create();
        register(npc);
        npc.spawnHologram();
        for (Player player : Bukkit.getOnlinePlayers()) {
            show(player, npc);
        }
        save();
    }

    public int importCitizens(File source) {
        if (!source.exists()) {
            return -1;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(source);
        ConfigurationSection root = yaml.getConfigurationSection("npc");
        if (root == null) {
            return 0;
        }
        boolean debug = plugin.getConfig().getBoolean("general.debug-mode", false);
        int imported = 0;
        int skipped = 0;
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            String name = section.getString("name");
            if (name == null || get(name) != null) {
                skipped++;
                continue;
            }
            String base = section.isConfigurationSection("traits.location") ? "traits.location" : "location";
            String worldName = section.getString(base + ".world");
            World world = worldName == null ? null : Bukkit.getWorld(worldName);
            if (world == null) {
                skipped++;
                if (debug) {
                    plugin.getLogger().warning("import: skipping " + name + " (world '" + worldName + "' is not loaded)");
                }
                continue;
            }
            Location location = new Location(world,
                    number(section, base + ".x", 0),
                    number(section, base + ".y", 0),
                    number(section, base + ".z", 0),
                    (float) number(section, base + ".yaw", 0),
                    (float) number(section, base + ".pitch", 0));
            Npc npc = new Npc(++lastCreatedId, name);
            applyDefaults(npc);
            npc.setLocation(location);
            npc.setBodyYaw((float) number(section, base + ".bodyYaw", location.getYaw()));
            String value = section.getString("metadata.player-skin-textures");
            if (value != null) {
                npc.setSkin(value, section.getString("metadata.player-skin-signature"));
                npc.setSkinUuid(section.getString("metadata.cached-skin-uuid"));
                npc.setSkinUuidName(section.getString("metadata.cached-skin-uuid-name"));
            }
            String nameplate = section.getString("metadata.nameplate-visible");
            if (nameplate != null) {
                npc.setNameplateVisible(Boolean.parseBoolean(nameplate));
            }
            npc.create();
            register(npc);
            npc.spawnHologram();
            imported++;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            showAll(player);
        }
        save();
        plugin.getLogger().info("imported " + imported + " npc(s), skipped " + skipped + " from " + source.getName());
        return imported;
    }

    private static double numberValue(Object value, double def) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble(((String) value).trim());
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }

    private static double number(ConfigurationSection section, String path, double def) {
        Object value = section.get(path);
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        if (value instanceof String) {
            try {
                return Double.parseDouble((String) value);
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }

    public boolean remove(String name) {
        Npc npc = npcs.remove(name.toLowerCase(Locale.ROOT));
        if (npc == null) {
            return false;
        }
        byEntityId.remove(npc.getEntityId());
        npc.removeHologram();
        for (Player player : Bukkit.getOnlinePlayers()) {
            npc.destroy(player);
        }
        save();
        return true;
    }

    public void markPending(Player player) {
        pending.add(player.getUniqueId());
    }

    public boolean isPending(Player player) {
        return pending.contains(player.getUniqueId());
    }

    public boolean completePending(Player player) {
        return pending.remove(player.getUniqueId());
    }

    public void forget(Player player) {
        pending.remove(player.getUniqueId());
        for (Npc npc : npcs.values()) {
            npc.forget(player);
        }
    }

    public void showAll(Player viewer) {
        showAll(viewer, tabRemoveDelay());
    }

    public void showAll(Player viewer, long removeDelay) {
        for (Npc npc : npcs.values()) {
            show(viewer, npc, removeDelay);
        }
    }

    public void show(Player viewer, Npc npc) {
        show(viewer, npc, tabRemoveDelay());
    }

    public void show(Player viewer, Npc npc, long removeDelay) {
        if (!inView(viewer, npc)) {
            return;
        }
        npc.spawn(viewer);
        if (plugin.getConfig().getBoolean("npc.player.remove-from-list", true)) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (viewer.isOnline()) {
                    npc.removeFromTab(viewer);
                }
            }, removeDelay);
        }
    }

    private long tabRemoveDelay() {
        String raw = plugin.getConfig().getString("npc.tablist.remove-packet-delay", "1t");
        if (raw == null || raw.isEmpty()) {
            return 1L;
        }
        raw = raw.trim().toLowerCase(Locale.ROOT);
        try {
            if (raw.endsWith("s")) {
                return Math.max(1L, (long) (Double.parseDouble(raw.substring(0, raw.length() - 1)) * 20));
            }
            if (raw.endsWith("t")) {
                return Math.max(1L, Long.parseLong(raw.substring(0, raw.length() - 1)));
            }
            return Math.max(1L, Long.parseLong(raw));
        } catch (NumberFormatException exception) {
            return 1L;
        }
    }

    public void despawnAll() {
        for (Npc npc : npcs.values()) {
            npc.removeHologram();
            for (Player player : Bukkit.getOnlinePlayers()) {
                npc.destroy(player);
            }
        }
    }

    public void handleInteract(Player player, int entityId, boolean leftClick) {
        Npc npc = byEntityId.get(entityId);
        if (npc == null) {
            return;
        }
        if (isSelectionItem(player) && (!leftClick || plugin.getConfig().getBoolean("npc.selection.quick-select", false))) {
            select(player, npc);
            return;
        }
        handleClick(player, npc, leftClick ? "left" : "right");
    }

    private void select(Player player, Npc npc) {
        String message = plugin.getConfig().getString("npc.selection.message", "");
        message = message.replace("<npc>", npc.getName()).replace("<id>", String.valueOf(npc.getId()));
        player.sendMessage(dev.nxo26.fastnpcs.utils.Messages.color(plugin.messages().raw("prefix") + message));
    }

    private void handleClick(Player player, Npc npc, String click) {
        if (npc.getCommands().isEmpty()) {
            return;
        }
        String type = npc.getClickType();
        if (type != null && !type.equalsIgnoreCase("both") && !type.equalsIgnoreCase(click)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (npc.hasCooldown(uuid)) {
            if (plugin.getConfig().getBoolean("commands.cooldown-message", true)) {
                plugin.messages().send(player, "npc.cooldown",
                        "%seconds%", String.valueOf(npc.getCooldownRemaining(uuid)));
            }
            return;
        }
        if (npc.getPermission() != null && !npc.getPermission().isEmpty() && !player.hasPermission(npc.getPermission())) {
            plugin.messages().send(player, "npc.no-permission");
            return;
        }
        if (npc.getCost() > 0 && !plugin.economy().has(player, npc.getCost())) {
            plugin.messages().send(player, "npc.no-money");
            return;
        }
        boolean executed = false;
        for (NpcCommandEntry entry : npc.getCommands()) {
            if (!entry.matches(click) || entry.hasCooldown(uuid)) {
                continue;
            }
            if (entry.getPermission() != null && !entry.getPermission().isEmpty() && !player.hasPermission(entry.getPermission())) {
                continue;
            }
            if (entry.getCost() > 0) {
                if (!plugin.economy().has(player, entry.getCost())) {
                    plugin.messages().send(player, "npc.no-money");
                    continue;
                }
                plugin.economy().withdraw(player, entry.getCost());
            }
            entry.setCooldown(uuid);
            NpcCommandRunner.run(plugin, player, entry);
            executed = true;
        }
        if (npc.getCost() > 0) {
            plugin.economy().withdraw(player, npc.getCost());
        }
        if (executed) {
            npc.applyCooldown(uuid);
            if (plugin.getConfig().getBoolean("commands.execute-command-message", false)) {
                plugin.messages().send(player, "npc.executed");
            }
        }
    }

    public void refreshSkins() {
        if (!plugin.getConfig().getBoolean("npc.skins.use-latest", true)) {
            return;
        }
        final List<Npc> targets = new ArrayList<>(npcs.values());
        if (targets.isEmpty()) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            Map<Npc, Skin> fetched = new LinkedHashMap<>();
            for (Npc npc : targets) {
                String skinName = npc.getSkinUuidName() != null && !npc.getSkinUuidName().isEmpty()
                        ? npc.getSkinUuidName() : npc.getName();
                Skin skin = SkinFetcher.fetch(skinName);
                if (skin != null) {
                    fetched.put(npc, skin);
                }
                try {
                    Thread.sleep(300L);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (fetched.isEmpty()) {
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                for (Map.Entry<Npc, Skin> entry : fetched.entrySet()) {
                    Npc npc = entry.getKey();
                    npc.setSkin(entry.getValue().value(), entry.getValue().signature());
                    respawn(npc);
                }
                save();
            });
        });
    }

    public void applyHologram(Npc npc) {
        npc.removeHologram();
        if (npc.isHologramEnabled()) {
            npc.spawnHologram();
        }
    }

    public void handleWorldChange(Player player) {
        for (Npc npc : npcs.values()) {
            npc.destroy(player);
            if (npc.getLocation().getWorld() != player.getWorld()) {
                npc.removeFromTab(player);
            }
        }
        showAll(player);
    }

    public void respawn(Npc npc) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            npc.destroy(player);
            show(player, npc);
        }
    }

    public void tick() {
        tickCounter += TICK_INTERVAL;
        for (Npc npc : npcs.values()) {
            tickVisibility(npc);
            tickLook(npc);
            tickTalk(npc);
        }
    }

    private void tickVisibility(Npc npc) {
        World world = npc.getLocation().getWorld();
        if (world == null) {
            return;
        }
        for (Player player : world.getPlayers()) {
            if (pending.contains(player.getUniqueId())) {
                continue;
            }
            if (inView(player, npc)) {
                if (!npc.isViewer(player)) {
                    show(player, npc);
                }
            } else if (npc.isViewer(player)) {
                npc.destroy(player);
            }
        }
    }

    private boolean inView(Player player, Npc npc) {
        Location location = npc.getLocation();
        if (location.getWorld() != player.getWorld()) {
            return false;
        }
        int range = Math.max(2, Bukkit.getViewDistance()) - 1;
        Location playerLocation = player.getLocation();
        int dx = Math.abs((playerLocation.getBlockX() >> 4) - (location.getBlockX() >> 4));
        int dz = Math.abs((playerLocation.getBlockZ() >> 4) - (location.getBlockZ() >> 4));
        return dx <= range && dz <= range;
    }

    private void tickLook(Npc npc) {
        if (!npc.isLookCloseEnabled() || npc.getEntityId() < 0) {
            return;
        }
        Location location = npc.getLocation();
        if (location.getWorld() == null) {
            return;
        }
        Player nearest = null;
        double best = npc.getLookCloseRange() * npc.getLookCloseRange();
        for (Player player : location.getWorld().getPlayers()) {
            double distance = player.getLocation().distanceSquared(location);
            if (distance <= best) {
                best = distance;
                nearest = player;
            }
        }
        if (nearest == null) {
            return;
        }
        Location eye = nearest.getEyeLocation();
        double dx = eye.getX() - location.getX();
        double dy = eye.getY() - (location.getY() + 1.62);
        double dz = eye.getZ() - location.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, flat));
        npc.updateRotation(yaw, pitch);
    }

    private void tickTalk(Npc npc) {
        if ((!npc.isRandomTalker() && !npc.isTalkCloseEnabled()) || npc.getTexts().isEmpty()) {
            return;
        }
        int delay = Math.max(1, npc.getRandomTalkDelay()) * 20;
        if (npc.getTalkTicks() > 0) {
            npc.setTalkTicks(npc.getTalkTicks() - TICK_INTERVAL);
            return;
        }
        npc.setTalkTicks(delay);
        Location location = npc.getLocation();
        if (location.getWorld() == null) {
            return;
        }
        double range = npc.isTalkCloseEnabled() ? npc.getTalkCloseRange()
                : plugin.getConfig().getDouble("npc.chat.range", 5.0);
        List<Player> players = location.getWorld().getPlayers();
        boolean nearby = false;
        for (Player player : players) {
            if (player.getLocation().distanceSquared(location) <= range * range) {
                nearby = true;
                break;
            }
        }
        if (!nearby) {
            return;
        }
        String text = npc.getTexts().get((int) (Math.random() * npc.getTexts().size()));
        String format = plugin.getConfig().getString("npc.chat.format.no-targets", "[<npc>]: <text>")
                .replace("<npc>", npc.getName())
                .replace("<text>", text);
        format = dev.nxo26.fastnpcs.utils.Messages.color(format);
        for (Player player : players) {
            if (player.getLocation().distanceSquared(location) <= range * range) {
                npc.talk(player, format);
            }
        }
    }

    private void register(Npc npc) {
        npcs.put(npc.getName().toLowerCase(Locale.ROOT), npc);
        byEntityId.put(npc.getEntityId(), npc);
    }

    private void applyDefaults(Npc npc) {
        ConfigurationSection defaults = plugin.getConfig().getConfigurationSection("npc.default");
        if (defaults == null) {
            return;
        }
        npc.setNameplateVisible(defaults.getBoolean("nameplate-visible", false));
        npc.setClickType(defaults.getString("click-type", "both"));
        npc.setCooldown(defaults.getInt("cooldown", 20));
        npc.setPermission(defaults.getString("permission", ""));
        npc.setCost(defaults.getDouble("cost", 0.0));
        npc.setLookCloseEnabled(defaults.getBoolean("look-close.enabled", false));
        npc.setLookCloseRange(defaults.getDouble("look-close.range", 5.0));
        npc.setLookCloseRealistic(defaults.getBoolean("look-close.realistic-looking", false));
        npc.setTalkCloseEnabled(defaults.getBoolean("talk-close.enabled", false));
        npc.setTalkCloseRange(defaults.getDouble("talk-close.range", 5.0));
        npc.setRandomTalker(defaults.getBoolean("random-talker", false));
        npc.setRandomTalkDelay(defaults.getInt("random-talk-delay", 30));
        npc.setHologramEnabled(defaults.getBoolean("hologram.enabled", false));
        npc.setHologramLineHeight(defaults.getDouble("hologram.line-height",
                plugin.getConfig().getDouble("npc.hologram.default-line-height", 0.4)));
        npc.getTexts().addAll(defaults.getStringList("text"));
        if (plugin.getConfig().getBoolean("npc.always-use-name-holograms", false)) {
            npc.setNameplateVisible(false);
            npc.setHologramEnabled(true);
        }
    }

    private void write(YamlConfiguration yaml, Npc npc) {
        String path = "npc." + npc.getId();
        yaml.set(path + ".name", npc.getName());
        yaml.set(path + ".uuid", npc.getUuid().toString());
        Location location = npc.getLocation();
        yaml.set(path + ".location.world", location.getWorld() == null ? "" : location.getWorld().getName());
        yaml.set(path + ".location.x", location.getX());
        yaml.set(path + ".location.y", location.getY());
        yaml.set(path + ".location.z", location.getZ());
        yaml.set(path + ".location.yaw", location.getYaw());
        yaml.set(path + ".location.pitch", location.getPitch());
        yaml.set(path + ".location.bodyYaw", npc.getBodyYaw());
        yaml.set(path + ".metadata.nameplate-visible", npc.isNameplateVisible());
        yaml.set(path + ".metadata.cached-skin-uuid", npc.getSkinUuid());
        yaml.set(path + ".metadata.cached-skin-uuid-name", npc.getSkinUuidName());
        yaml.set(path + ".metadata.player-skin-textures", npc.getSkinValue());
        yaml.set(path + ".metadata.player-skin-signature", npc.getSkinSignature());
        yaml.set(path + ".look-close.enabled", npc.isLookCloseEnabled());
        yaml.set(path + ".look-close.range", npc.getLookCloseRange());
        yaml.set(path + ".look-close.realistic-looking", npc.isLookCloseRealistic());
        yaml.set(path + ".talk-close.enabled", npc.isTalkCloseEnabled());
        yaml.set(path + ".talk-close.range", npc.getTalkCloseRange());
        yaml.set(path + ".random-talker", npc.isRandomTalker());
        yaml.set(path + ".random-talk-delay", npc.getRandomTalkDelay());
        yaml.set(path + ".text", npc.getTexts());
        yaml.set(path + ".hologram.enabled", npc.isHologramEnabled());
        yaml.set(path + ".hologram.line-height", npc.getHologramLineHeight());
        yaml.set(path + ".click-type", npc.getClickType());
        yaml.set(path + ".cooldown", npc.getCooldown());
        yaml.set(path + ".permission", npc.getPermission());
        yaml.set(path + ".cost", npc.getCost());
        for (int slot = 0; slot < 5; slot++) {
            ItemStack item = npc.getEquipment(slot);
            if (item != null) {
                yaml.set(path + ".equipment." + slot, item);
            }
        }
        List<Map<String, Object>> commands = new ArrayList<>();
        for (NpcCommandEntry entry : npc.getCommands()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("command", entry.getCommand());
            map.put("type", entry.getType());
            map.put("click", entry.getClick());
            map.put("permission", entry.getPermission());
            map.put("cost", entry.getCost());
            map.put("cooldown", entry.getCooldown());
            commands.add(map);
        }
        yaml.set(path + ".commands", commands);
    }

    private Npc read(int id, ConfigurationSection section) {
        String name = section.getString("name");
        String worldName = section.getString("location.world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (name == null || world == null) {
            return null;
        }
        Location location = new Location(world,
                section.getDouble("location.x"),
                section.getDouble("location.y"),
                section.getDouble("location.z"),
                (float) section.getDouble("location.yaw"),
                (float) section.getDouble("location.pitch"));
        Npc npc = new Npc(id, name);
        applyDefaults(npc);
        npc.setLocation(location);
        npc.setBodyYaw((float) section.getDouble("location.bodyYaw", location.getYaw()));
        npc.setNameplateVisible(section.getBoolean("metadata.nameplate-visible", npc.isNameplateVisible()));
        npc.setSkinUuid(section.getString("metadata.cached-skin-uuid"));
        npc.setSkinUuidName(section.getString("metadata.cached-skin-uuid-name"));
        String value = section.getString("metadata.player-skin-textures");
        if (value != null) {
            npc.setSkin(value, section.getString("metadata.player-skin-signature"));
        }
        npc.setLookCloseEnabled(section.getBoolean("look-close.enabled", npc.isLookCloseEnabled()));
        npc.setLookCloseRange(section.getDouble("look-close.range", npc.getLookCloseRange()));
        npc.setTalkCloseEnabled(section.getBoolean("talk-close.enabled", npc.isTalkCloseEnabled()));
        npc.setTalkCloseRange(section.getDouble("talk-close.range", npc.getTalkCloseRange()));
        npc.setRandomTalker(section.getBoolean("random-talker", npc.isRandomTalker()));
        npc.setRandomTalkDelay(section.getInt("random-talk-delay", npc.getRandomTalkDelay()));
        if (section.isList("text")) {
            npc.getTexts().clear();
            npc.getTexts().addAll(section.getStringList("text"));
        }
        npc.setHologramEnabled(section.getBoolean("hologram.enabled", npc.isHologramEnabled()));
        npc.setHologramLineHeight(section.getDouble("hologram.line-height", npc.getHologramLineHeight()));
        npc.setClickType(section.getString("click-type", npc.getClickType()));
        npc.setCooldown(section.getInt("cooldown", npc.getCooldown()));
        npc.setPermission(section.getString("permission", npc.getPermission()));
        npc.setCost(section.getDouble("cost", npc.getCost()));
        for (int slot = 0; slot < 5; slot++) {
            npc.setEquipment(slot, section.getItemStack("equipment." + slot));
        }
        List<Map<?, ?>> commands = section.getMapList("commands");
        for (Map<?, ?> map : commands) {
            npc.getCommands().add(new NpcCommandEntry(
                    String.valueOf(map.get("command")),
                    String.valueOf(map.get("type")),
                    String.valueOf(map.get("click")),
                    map.get("permission") == null ? "" : String.valueOf(map.get("permission")),
                    numberValue(map.get("cost"), 0.0),
                    (int) numberValue(map.get("cooldown"), 0.0)));
        }
        npc.create();
        return npc;
    }
}
