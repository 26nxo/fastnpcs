package dev.nxo26.fastnpcs.npc;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import dev.nxo26.fastnpcs.utils.Messages;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityHeadRotation;
import net.minecraft.server.v1_8_R3.PacketPlayOutNamedEntitySpawn;
import net.minecraft.server.v1_8_R3.PacketPlayOutPlayerInfo;
import net.minecraft.server.v1_8_R3.PlayerConnection;
import net.minecraft.server.v1_8_R3.PlayerInteractManager;
import net.minecraft.server.v1_8_R3.WorldServer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class Npc {

    private final String name;
    private Location location;
    private String action;
    private String skinValue;
    private String skinSignature;

    private EntityPlayer handle;

    public Npc(String name, Location location, String action, String skinValue, String skinSignature) {
        this.name = name;
        this.location = location;
        this.action = action;
        this.skinValue = skinValue;
        this.skinSignature = skinSignature;
    }

    public void create() {
        WorldServer world = ((CraftWorld) location.getWorld()).getHandle();
        GameProfile profile = new GameProfile(offlineId(name), name);
        if (skinValue != null && !skinValue.isEmpty()) {
            profile.getProperties().put("textures", new Property("textures", skinValue, skinSignature));
        }
        this.handle = new EntityPlayer(MinecraftServer.getServer(), world, profile, new PlayerInteractManager(world));
        this.handle.setPositionRotation(location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    public void spawn(Player viewer) {
        if (handle == null) {
            return;
        }
        PlayerConnection connection = connection(viewer);
        connection.sendPacket(new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER, handle));
        connection.sendPacket(new PacketPlayOutNamedEntitySpawn(handle));
        connection.sendPacket(new PacketPlayOutEntityHeadRotation(handle, angle(location.getYaw())));
    }

    public void removeFromTab(Player viewer) {
        if (handle == null) {
            return;
        }
        connection(viewer).sendPacket(new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.REMOVE_PLAYER, handle));
    }

    public void destroy(Player viewer) {
        if (handle == null) {
            return;
        }
        connection(viewer).sendPacket(new PacketPlayOutEntityDestroy(handle.getId()));
    }

    public void execute(Player player) {
        if (action == null || action.isEmpty()) {
            return;
        }
        if (action.startsWith("/")) {
            Bukkit.dispatchCommand(player, action.substring(1));
        } else {
            player.sendMessage(Messages.color(action));
        }
    }

    public int getEntityId() {
        return handle == null ? -1 : handle.getId();
    }

    public String getName() {
        return name;
    }

    public Location getLocation() {
        return location;
    }

    public void setLocation(Location location) {
        this.location = location;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getSkinValue() {
        return skinValue;
    }

    public String getSkinSignature() {
        return skinSignature;
    }

    private static PlayerConnection connection(Player viewer) {
        return ((CraftPlayer) viewer).getHandle().playerConnection;
    }

    private static byte angle(float yaw) {
        return (byte) ((int) (yaw * 256.0F / 360.0F));
    }

    private static UUID offlineId(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }
}
