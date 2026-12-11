package dev.nxo26.fastnpcs;

import dev.nxo26.fastnpcs.commands.NpcCommand;
import dev.nxo26.fastnpcs.listeners.NpcListener;
import dev.nxo26.fastnpcs.npc.NpcManager;
import dev.nxo26.fastnpcs.utils.EconomyHook;
import dev.nxo26.fastnpcs.utils.Messages;
import dev.nxo26.fastnpcs.utils.PacketInjector;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class FastNPCS extends JavaPlugin {

    private Messages messages;
    private NpcManager npcManager;
    private EconomyHook economy;
    private BukkitTask updateTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.messages = new Messages(this);
        this.economy = new EconomyHook();
        this.npcManager = new NpcManager(this);
        this.npcManager.load();

        getServer().getPluginManager().registerEvents(new NpcListener(this), this);
        NpcCommand command = new NpcCommand(this);
        getCommand("fastnpcs").setExecutor(command);
        getCommand("fastnpcs").setTabCompleter(command);

        for (Player player : Bukkit.getOnlinePlayers()) {
            PacketInjector.inject(player, this);
            npcManager.showAll(player);
        }
        this.updateTask = Bukkit.getScheduler().runTaskTimer(this, () -> npcManager.tick(), 20L, 5L);
        npcManager.refreshSkins();
    }

    @Override
    public void onDisable() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        npcManager.save();
        npcManager.despawnAll();
    }

    public Messages messages() {
        return messages;
    }

    public NpcManager npcs() {
        return npcManager;
    }

    public EconomyHook economy() {
        return economy;
    }
}
