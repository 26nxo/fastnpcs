package dev.nxo26.fastnpcs.npc;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.utils.Skin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcManager {

    private final FastNPCS plugin;
    private final File file;
    private final Map<String, Npc> npcs = new LinkedHashMap<>();
    private final Map<Integer, Npc> byEntityId = new ConcurrentHashMap<>();

    public NpcManager(FastNPCS plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "npcs.yml");
    }

    public void load() {
        npcs.clear();
        byEntityId.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (String name : yaml.getKeys(false)) {
            String worldName = yaml.getString(name + ".world");
            World world = worldName == null ? null : Bukkit.getWorld(worldName);
            if (world == null) {
                continue;
            }
            Location location = new Location(world,
                    yaml.getDouble(name + ".x"),
                    yaml.getDouble(name + ".y"),
                    yaml.getDouble(name + ".z"),
                    (float) yaml.getDouble(name + ".yaw"),
                    (float) yaml.getDouble(name + ".pitch"));
            String value = yaml.getString(name + ".skin.value");
            String signature = yaml.getString(name + ".skin.signature");
            Npc npc = new Npc(name, location, yaml.getString(name + ".action", ""), value, signature);
            npc.create();
            npcs.put(name.toLowerCase(Locale.ROOT), npc);
            byEntityId.put(npc.getEntityId(), npc);
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Npc npc : npcs.values()) {
            Location location = npc.getLocation();
            String path = npc.getName();
            yaml.set(path + ".world", location.getWorld().getName());
            yaml.set(path + ".x", location.getX());
            yaml.set(path + ".y", location.getY());
            yaml.set(path + ".z", location.getZ());
            yaml.set(path + ".yaw", location.getYaw());
            yaml.set(path + ".pitch", location.getPitch());
            yaml.set(path + ".action", npc.getAction());
            if (npc.getSkinValue() != null) {
                yaml.set(path + ".skin.value", npc.getSkinValue());
                yaml.set(path + ".skin.signature", npc.getSkinSignature());
            }
        }
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                return;
            }
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("could not save npcs.yml: " + exception.getMessage());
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

    public Npc create(String name, Location location, String action, Skin skin) {
        Npc npc = new Npc(name, location, action, skin == null ? null : skin.value(), skin == null ? null : skin.signature());
        npc.create();
        npcs.put(name.toLowerCase(Locale.ROOT), npc);
        byEntityId.put(npc.getEntityId(), npc);
        for (Player player : Bukkit.getOnlinePlayers()) {
            show(player, npc);
        }
        save();
        return npc;
    }

    public boolean remove(String name) {
        Npc npc = npcs.remove(name.toLowerCase(Locale.ROOT));
        if (npc == null) {
            return false;
        }
        byEntityId.remove(npc.getEntityId());
        for (Player player : Bukkit.getOnlinePlayers()) {
            npc.destroy(player);
        }
        save();
        return true;
    }

    public void showAll(Player viewer) {
        for (Npc npc : npcs.values()) {
            show(viewer, npc);
        }
    }

    public void show(Player viewer, Npc npc) {
        npc.spawn(viewer);
        Bukkit.getScheduler().runTask(plugin, () -> npc.removeFromTab(viewer));
    }

    public void despawnAll() {
        for (Npc npc : npcs.values()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                npc.destroy(player);
            }
        }
    }

    public void handleInteract(Player player, int entityId) {
        Npc npc = byEntityId.get(entityId);
        if (npc != null) {
            npc.execute(player);
        }
    }
}
