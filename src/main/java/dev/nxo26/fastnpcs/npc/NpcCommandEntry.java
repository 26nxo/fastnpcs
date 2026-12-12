package dev.nxo26.fastnpcs.npc;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NpcCommandEntry {

    private final String command;
    private final String type;
    private final String click;
    private final String permission;
    private final double cost;
    private final int cooldown;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public NpcCommandEntry(String command, String type, String click, String permission, double cost, int cooldown) {
        this.command = command;
        this.type = type;
        this.click = click;
        this.permission = permission;
        this.cost = cost;
        this.cooldown = cooldown;
    }

    public String getCommand() {
        return command;
    }

    public String getType() {
        return type;
    }

    public String getClick() {
        return click;
    }

    public String getPermission() {
        return permission;
    }

    public double getCost() {
        return cost;
    }

    public int getCooldown() {
        return cooldown;
    }

    public boolean matches(String playerClick) {
        return click.equalsIgnoreCase("both") || click.equalsIgnoreCase(playerClick);
    }

    public boolean hasCooldown(UUID uuid) {
        if (cooldown <= 0) {
            return false;
        }
        Long last = cooldowns.get(uuid);
        if (last == null) {
            return false;
        }
        if (System.currentTimeMillis() - last >= cooldown * 1000L) {
            cooldowns.remove(uuid);
            return false;
        }
        return true;
    }

    public void setCooldown(UUID uuid) {
        if (cooldown > 0) {
            cooldowns.put(uuid, System.currentTimeMillis());
        }
    }
}
