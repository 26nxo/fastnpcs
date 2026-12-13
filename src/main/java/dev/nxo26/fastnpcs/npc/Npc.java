package dev.nxo26.fastnpcs.npc;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import dev.nxo26.fastnpcs.utils.Messages;
import net.minecraft.server.v1_8_R3.ChatComponentText;
import net.minecraft.server.v1_8_R3.DataWatcher;
import net.minecraft.server.v1_8_R3.EntityPlayer;
import net.minecraft.server.v1_8_R3.MinecraftServer;
import net.minecraft.server.v1_8_R3.PacketPlayOutChat;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntity;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityDestroy;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityEquipment;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityHeadRotation;
import net.minecraft.server.v1_8_R3.PacketPlayOutEntityMetadata;
import net.minecraft.server.v1_8_R3.PacketPlayOutNamedEntitySpawn;
import net.minecraft.server.v1_8_R3.PacketPlayOutPlayerInfo;
import net.minecraft.server.v1_8_R3.PacketPlayOutScoreboardTeam;
import net.minecraft.server.v1_8_R3.PlayerConnection;
import net.minecraft.server.v1_8_R3.PlayerInteractManager;
import net.minecraft.server.v1_8_R3.Scoreboard;
import net.minecraft.server.v1_8_R3.ScoreboardTeam;
import net.minecraft.server.v1_8_R3.ScoreboardTeamBase;
import net.minecraft.server.v1_8_R3.WorldServer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.v1_8_R3.CraftWorld;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.craftbukkit.v1_8_R3.inventory.CraftItemStack;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Npc {

    private final int id;
    private String name;
    private UUID uuid;
    private Location location;
    private float bodyYaw;

    private String skinValue;
    private String skinSignature;
    private String skinUuid;
    private String skinUuidName;

    private boolean nameplateVisible;
    private boolean lookCloseEnabled;
    private double lookCloseRange;
    private boolean lookCloseRealistic;
    private boolean talkCloseEnabled;
    private double talkCloseRange;
    private boolean randomTalker;
    private int randomTalkDelay;
    private final List<String> texts = new ArrayList<>();
    private boolean hologramEnabled;
    private double hologramLineHeight;
    private String clickType;
    private int cooldown;
    private String permission;
    private double cost;
    private final List<NpcCommandEntry> commands = new ArrayList<>();

    private final Map<UUID, Long> clickCooldowns = new HashMap<>();
    private final ItemStack[] equipment = new ItemStack[5];
    private final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    private EntityPlayer handle;
    private ArmorStand hologram;
    private float lastYaw = Float.NaN;
    private float lastPitch = Float.NaN;
    private int talkTicks;

    public Npc(int id, String name) {
        this.id = id;
        this.name = name;
        this.uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public void create() {
        WorldServer world = ((CraftWorld) location.getWorld()).getHandle();
        GameProfile profile = new GameProfile(uuid, name);
        if (skinValue != null && !skinValue.isEmpty()) {
            profile.getProperties().put("textures", new Property("textures", skinValue, skinSignature));
        }
        this.handle = new EntityPlayer(MinecraftServer.getServer(), world, profile, new PlayerInteractManager(world));
        this.handle.setPositionRotation(location.getX(), location.getY(), location.getZ(), bodyYaw, location.getPitch());
    }

    public void spawn(Player viewer) {
        if (handle == null || !viewers.add(viewer.getUniqueId())) {
            return;
        }
        PlayerConnection connection = connection(viewer);
        connection.sendPacket(new PacketPlayOutPlayerInfo(PacketPlayOutPlayerInfo.EnumPlayerInfoAction.ADD_PLAYER, handle));
        connection.sendPacket(new PacketPlayOutNamedEntitySpawn(handle));
        connection.sendPacket(skinLayersPacket());
        sendEquipment(connection);
        connection.sendPacket(new PacketPlayOutEntityHeadRotation(handle, angle(bodyYaw)));
        if (!nameplateVisible) {
            connection.sendPacket(teamPacket(0));
        }
    }

    private PacketPlayOutEntityMetadata skinLayersPacket() {
        DataWatcher watcher = new DataWatcher(null);
        watcher.a(10, (byte) 0x7F);
        return new PacketPlayOutEntityMetadata(handle.getId(), watcher, true);
    }

    private void sendEquipment(PlayerConnection connection) {
        for (int slot = 0; slot < equipment.length; slot++) {
            ItemStack item = equipment[slot];
            if (item != null) {
                connection.sendPacket(new PacketPlayOutEntityEquipment(handle.getId(), slot, CraftItemStack.asNMSCopy(item)));
            }
        }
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
        viewers.remove(viewer.getUniqueId());
        PlayerConnection connection = connection(viewer);
        connection.sendPacket(new PacketPlayOutEntityDestroy(handle.getId()));
        if (!nameplateVisible) {
            connection.sendPacket(teamPacket(1));
        }
    }

    public boolean isViewer(Player viewer) {
        return viewers.contains(viewer.getUniqueId());
    }

    public void forget(Player viewer) {
        viewers.remove(viewer.getUniqueId());
    }

    public void updateRotation(float yaw, float pitch) {
        if (handle == null) {
            return;
        }
        if (!Float.isNaN(lastYaw) && Math.abs(lastYaw - yaw) < 1.0F && Math.abs(lastPitch - pitch) < 1.0F) {
            return;
        }
        this.lastYaw = yaw;
        this.lastPitch = pitch;
        byte yawByte = angle(yaw);
        byte pitchByte = angle(pitch);
        for (Player viewer : location.getWorld().getPlayers()) {
            PlayerConnection connection = connection(viewer);
            connection.sendPacket(new PacketPlayOutEntity.PacketPlayOutEntityLook(handle.getId(), yawByte, pitchByte, true));
            connection.sendPacket(new PacketPlayOutEntityHeadRotation(handle, yawByte));
        }
    }

    public void talk(Player viewer, String text) {
        if (handle == null) {
            return;
        }
        connection(viewer).sendPacket(new PacketPlayOutChat(new ChatComponentText(text), (byte) 0));
    }

    public void spawnHologram() {
        if (!hologramEnabled || hologram != null) {
            return;
        }
        Location base = location.clone().add(0.0, hologramLineHeight, 0.0);
        this.hologram = location.getWorld().spawn(base, ArmorStand.class);
        hologram.setVisible(false);
        hologram.setSmall(true);
        hologram.setMarker(true);
        hologram.setGravity(false);
        hologram.setBasePlate(false);
        hologram.setArms(false);
        hologram.setCustomName(Messages.color(name));
        hologram.setCustomNameVisible(true);
    }

    public void removeHologram() {
        if (hologram != null) {
            hologram.remove();
            this.hologram = null;
        }
    }

    private PacketPlayOutScoreboardTeam teamPacket(int mode) {
        ScoreboardTeam team = new ScoreboardTeam(new Scoreboard(), "fnpc_" + id);
        team.setNameTagVisibility(ScoreboardTeamBase.EnumNameTagVisibility.NEVER);
        team.getPlayerNameSet().add(name);
        return new PacketPlayOutScoreboardTeam(team, mode);
    }

    private static PlayerConnection connection(Player viewer) {
        return ((CraftPlayer) viewer).getHandle().playerConnection;
    }

    private static byte angle(float yaw) {
        return (byte) ((int) (yaw * 256.0F / 360.0F));
    }

    public int getId() {
        return id;
    }

    public int getEntityId() {
        return handle == null ? -1 : handle.getId();
    }

    public String getName() {
        return name;
    }

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public Location getLocation() {
        return location;
    }

    public void setLocation(Location location) {
        this.location = location;
    }

    public float getBodyYaw() {
        return bodyYaw;
    }

    public void setBodyYaw(float bodyYaw) {
        this.bodyYaw = bodyYaw;
    }

    public String getSkinValue() {
        return skinValue;
    }

    public void setSkin(String value, String signature) {
        this.skinValue = value;
        this.skinSignature = signature;
        if (handle != null) {
            handle.getProfile().getProperties().removeAll("textures");
            if (value != null && !value.isEmpty()) {
                handle.getProfile().getProperties().put("textures", new Property("textures", value, signature));
            }
        }
    }

    public String getSkinSignature() {
        return skinSignature;
    }

    public String getSkinUuid() {
        return skinUuid;
    }

    public void setSkinUuid(String skinUuid) {
        this.skinUuid = skinUuid;
    }

    public String getSkinUuidName() {
        return skinUuidName;
    }

    public void setSkinUuidName(String skinUuidName) {
        this.skinUuidName = skinUuidName;
    }

    public boolean isNameplateVisible() {
        return nameplateVisible;
    }

    public void setNameplateVisible(boolean nameplateVisible) {
        this.nameplateVisible = nameplateVisible;
    }

    public boolean isLookCloseEnabled() {
        return lookCloseEnabled;
    }

    public void setLookCloseEnabled(boolean lookCloseEnabled) {
        this.lookCloseEnabled = lookCloseEnabled;
    }

    public double getLookCloseRange() {
        return lookCloseRange;
    }

    public void setLookCloseRange(double lookCloseRange) {
        this.lookCloseRange = lookCloseRange;
    }

    public boolean isLookCloseRealistic() {
        return lookCloseRealistic;
    }

    public void setLookCloseRealistic(boolean lookCloseRealistic) {
        this.lookCloseRealistic = lookCloseRealistic;
    }

    public boolean isTalkCloseEnabled() {
        return talkCloseEnabled;
    }

    public void setTalkCloseEnabled(boolean talkCloseEnabled) {
        this.talkCloseEnabled = talkCloseEnabled;
    }

    public double getTalkCloseRange() {
        return talkCloseRange;
    }

    public void setTalkCloseRange(double talkCloseRange) {
        this.talkCloseRange = talkCloseRange;
    }

    public boolean isRandomTalker() {
        return randomTalker;
    }

    public void setRandomTalker(boolean randomTalker) {
        this.randomTalker = randomTalker;
    }

    public int getRandomTalkDelay() {
        return randomTalkDelay;
    }

    public void setRandomTalkDelay(int randomTalkDelay) {
        this.randomTalkDelay = randomTalkDelay;
    }

    public List<String> getTexts() {
        return texts;
    }

    public boolean isHologramEnabled() {
        return hologramEnabled;
    }

    public void setHologramEnabled(boolean hologramEnabled) {
        this.hologramEnabled = hologramEnabled;
    }

    public double getHologramLineHeight() {
        return hologramLineHeight;
    }

    public void setHologramLineHeight(double hologramLineHeight) {
        this.hologramLineHeight = hologramLineHeight;
    }

    public String getClickType() {
        return clickType;
    }

    public void setClickType(String clickType) {
        this.clickType = clickType;
    }

    public int getCooldown() {
        return cooldown;
    }

    public void setCooldown(int cooldown) {
        this.cooldown = cooldown;
    }

    public String getPermission() {
        return permission;
    }

    public void setPermission(String permission) {
        this.permission = permission;
    }

    public double getCost() {
        return cost;
    }

    public void setCost(double cost) {
        this.cost = cost;
    }

    public List<NpcCommandEntry> getCommands() {
        return commands;
    }

    public void setEquipment(int slot, ItemStack item) {
        if (slot < 0 || slot >= equipment.length) {
            return;
        }
        if (item == null || item.getType() == Material.AIR) {
            this.equipment[slot] = null;
        } else {
            this.equipment[slot] = item.clone();
        }
    }

    public ItemStack getEquipment(int slot) {
        if (slot < 0 || slot >= equipment.length || equipment[slot] == null) {
            return null;
        }
        return equipment[slot].clone();
    }

    public void clearEquipment() {
        Arrays.fill(equipment, null);
    }

    public int getTalkTicks() {
        return talkTicks;
    }

    public void setTalkTicks(int talkTicks) {
        this.talkTicks = talkTicks;
    }

    public boolean hasCooldown(UUID uuid) {
        if (cooldown <= 0) {
            return false;
        }
        Long last = clickCooldowns.get(uuid);
        if (last == null) {
            return false;
        }
        if (System.currentTimeMillis() - last >= cooldown * 1000L) {
            clickCooldowns.remove(uuid);
            return false;
        }
        return true;
    }

    public long getCooldownRemaining(UUID uuid) {
        if (cooldown <= 0) {
            return 0L;
        }
        Long last = clickCooldowns.get(uuid);
        if (last == null) {
            return 0L;
        }
        long remaining = cooldown * 1000L - (System.currentTimeMillis() - last);
        return remaining > 0L ? (remaining + 999L) / 1000L : 0L;
    }

    public void applyCooldown(UUID uuid) {
        if (cooldown > 0) {
            clickCooldowns.put(uuid, System.currentTimeMillis());
        }
    }
}
