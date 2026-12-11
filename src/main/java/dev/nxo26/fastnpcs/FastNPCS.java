package dev.nxo26.fastnpcs;

import dev.nxo26.fastnpcs.commands.NpcCommand;
import dev.nxo26.fastnpcs.listeners.NpcListener;
import dev.nxo26.fastnpcs.npc.NpcManager;
import dev.nxo26.fastnpcs.utils.Messages;
import dev.nxo26.fastnpcs.utils.PacketInjector;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class FastNPCS extends JavaPlugin {

    private Messages messages;
    private NpcManager npcManager;

    @Override
    public void onEnable() {
        this.messages = new Messages(this);
        this.npcManager = new NpcManager(this);
        this.npcManager.load();

        getServer().getPluginManager().registerEvents(new NpcListener(this), this);
        getCommand("fastnpcs").setExecutor(new NpcCommand(this));

        for (Player player : Bukkit.getOnlinePlayers()) {
            PacketInjector.inject(player, this);
            npcManager.showAll(player);
        }
    }

    @Override
    public void onDisable() {
        npcManager.save();
        npcManager.despawnAll();
    }

    public Messages messages() {
        return messages;
    }

    public NpcManager npcs() {
        return npcManager;
    }
}
