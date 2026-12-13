package dev.nxo26.fastnpcs.npc;

public final class NpcCommandEntry {

    private final String command;
    private final String type;
    private final String click;
    private final String permission;
    private final double cost;

    public NpcCommandEntry(String command, String type, String click, String permission, double cost) {
        this.command = command;
        this.type = type;
        this.click = click;
        this.permission = permission;
        this.cost = cost;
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

    public boolean matches(String playerClick) {
        return click.equalsIgnoreCase("both") || click.equalsIgnoreCase(playerClick);
    }
}
