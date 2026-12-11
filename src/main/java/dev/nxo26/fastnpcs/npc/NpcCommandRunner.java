package dev.nxo26.fastnpcs.npc;

import dev.nxo26.fastnpcs.FastNPCS;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;

public final class NpcCommandRunner {

    private NpcCommandRunner() {
    }

    public static void run(FastNPCS plugin, Player player, NpcCommandEntry entry) {
        String command = entry.getCommand();
        switch (entry.getType().toLowerCase()) {
            case "console":
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
                break;
            case "bungee":
                sendBungee(plugin, player, command);
                break;
            default:
                Bukkit.dispatchCommand(player, command);
                break;
        }
    }

    private static void sendBungee(FastNPCS plugin, Player player, String command) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            out.writeUTF("Command");
            out.writeUTF(command);
            player.sendPluginMessage(plugin, "BungeeCord", bytes.toByteArray());
        } catch (Exception ignored) {
        }
    }
}
