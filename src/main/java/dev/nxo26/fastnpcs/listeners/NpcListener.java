package dev.nxo26.fastnpcs.listeners;

import dev.nxo26.fastnpcs.FastNPCS;
import dev.nxo26.fastnpcs.utils.PacketInjector;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcListener implements Listener {

    private static final long JOIN_FALLBACK_DELAY = 40L;
    private static final long JOIN_REMOVE_DELAY = 10L;

    private final FastNPCS plugin;
    private final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    public NpcListener(FastNPCS plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        PacketInjector.inject(player, plugin);
        this.pending.add(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (this.pending.remove(player.getUniqueId()) && player.isOnline()) {
                plugin.npcs().showAll(player, JOIN_REMOVE_DELAY);
            }
        }, JOIN_FALLBACK_DELAY);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (this.pending.remove(player.getUniqueId())) {
            plugin.npcs().showAll(player, JOIN_REMOVE_DELAY);
        }
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        if (this.pending.contains(player.getUniqueId())) {
            return;
        }
        plugin.npcs().handleWorldChange(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.pending.remove(event.getPlayer().getUniqueId());
        PacketInjector.eject(event.getPlayer());
    }
}
