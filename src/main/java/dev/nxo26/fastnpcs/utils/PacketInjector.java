package dev.nxo26.fastnpcs.utils;

import dev.nxo26.fastnpcs.FastNPCS;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import net.minecraft.server.v1_8_R3.PacketPlayInUseEntity;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.v1_8_R3.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.lang.reflect.Field;

public final class PacketInjector {

    private static final String HANDLER = "fastnpcs_interact";
    private static final Field ENTITY_ID_FIELD = resolveEntityIdField();

    private PacketInjector() {
    }

    public static void inject(Player player, FastNPCS plugin) {
        Channel channel = channel(player);
        if (channel == null || channel.pipeline().get(HANDLER) != null) {
            return;
        }
        try {
            InteractHandler handler = new InteractHandler(plugin, player);
            if (channel.pipeline().get("decoder") != null) {
                channel.pipeline().addAfter("decoder", HANDLER, handler);
            } else {
                channel.pipeline().addBefore("packet_handler", HANDLER, handler);
            }
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("could not inject the interact handler for " + player.getName()
                    + ": " + exception.getMessage());
        }
    }

    public static void eject(Player player) {
        Channel channel = channel(player);
        if (channel != null && channel.pipeline().get(HANDLER) != null) {
            channel.pipeline().remove(HANDLER);
        }
    }

    private static Channel channel(Player player) {
        return ((CraftPlayer) player).getHandle().playerConnection.networkManager.channel;
    }

    private static Field resolveEntityIdField() {
        try {
            Field field = PacketPlayInUseEntity.class.getDeclaredField("a");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException exception) {
            Bukkit.getLogger().warning("[FastNPCS] could not hook the use-entity packet");
            return null;
        }
    }

    private static final class InteractHandler extends ChannelInboundHandlerAdapter {

        private final FastNPCS plugin;
        private final Player player;

        InteractHandler(FastNPCS plugin, Player player) {
            this.plugin = plugin;
            this.player = player;
        }

        @Override
        public void channelRead(ChannelHandlerContext context, Object message) throws Exception {
            if (message instanceof PacketPlayInUseEntity && ENTITY_ID_FIELD != null) {
                PacketPlayInUseEntity packet = (PacketPlayInUseEntity) message;
                int entityId = ENTITY_ID_FIELD.getInt(packet);
                if (plugin.npcs().getByEntityId(entityId) != null) {
                    if (packet.a() == PacketPlayInUseEntity.EnumEntityUseAction.INTERACT_AT) {
                        return;
                    }
                    boolean left = packet.a() == PacketPlayInUseEntity.EnumEntityUseAction.ATTACK;
                    Bukkit.getScheduler().runTask(plugin, () -> plugin.npcs().handleInteract(player, entityId, left));
                    return;
                }
            }
            super.channelRead(context, message);
        }
    }
}
