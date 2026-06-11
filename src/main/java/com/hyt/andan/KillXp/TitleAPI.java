package com.hyt.andan.KillXp;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.entity.Player;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * 工具类：向玩家发送 Title / Tab 标题
 * 优化：NMS Class 查找结果缓存，避免每次调用重复执行 Class.forName()
 */
public final class TitleAPI {

    private TitleAPI() {}

    private static final Map<String, Class<?>> NMS_CACHE = new HashMap<>();
    private static String nmsVersion;

    private static String nmsVersion() {
        if (nmsVersion == null) {
            nmsVersion = org.bukkit.Bukkit.getServer().getClass().getPackage().getName().split("\\.")[3];
        }
        return nmsVersion;
    }

    public static Class<?> getNMSClass(String name) {
        String fullName = "net.minecraft.server." + nmsVersion() + "." + name;
        return NMS_CACHE.computeIfAbsent(fullName, key -> {
            try {
                return Class.forName(key);
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
                return null;
            }
        });
    }

    public static void sendPacket(Player player, Object packet) {
        try {
            Object handle = player.getClass().getMethod("getHandle").invoke(player);
            Object connection = handle.getClass().getField("playerConnection").get(handle);
            connection.getClass().getMethod("sendPacket", getNMSClass("Packet")).invoke(connection, packet);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 发送 Title + Subtitle。
     * 顺序：TIMES → TITLE → SUBTITLE，符合 1.8 协议规范。
     */
    public static void sendTitle(Player player, int fadeIn, int stay, int fadeOut,
                                 String title, String subtitle) {
        if (title == null) title = "";
        if (subtitle == null) subtitle = "";
        title    = ChatColor.translateAlternateColorCodes('&', title);
        subtitle = ChatColor.translateAlternateColorCodes('&', subtitle);
        try {
            Class<?> packetClass  = getNMSClass("PacketPlayOutTitle");
            Class<?> enumClass    = packetClass.getDeclaredClasses()[0];
            Class<?> iChatClass   = getNMSClass("IChatBaseComponent").getDeclaredClasses()[0];
            Constructor<?> ctor5  = packetClass.getConstructor(enumClass, getNMSClass("IChatBaseComponent"),
                                                               int.class, int.class, int.class);
            Constructor<?> ctor2  = packetClass.getConstructor(enumClass, getNMSClass("IChatBaseComponent"));

            // 1. 设置淡入/停留/淡出时间
            Object timesEnum = enumClass.getField("TIMES").get(null);
            Object dummy     = iChatClass.getMethod("a", String.class).invoke(null, "{\"text\":\"\"}");
            sendPacket(player, ctor5.newInstance(timesEnum, dummy, fadeIn, stay, fadeOut));

            // 2. 发送主标题
            Object titleEnum = enumClass.getField("TITLE").get(null);
            Object titleChat = iChatClass.getMethod("a", String.class)
                    .invoke(null, "{\"text\":\"" + title + "\"}");
            sendPacket(player, ctor2.newInstance(titleEnum, titleChat));

            // 3. 发送副标题
            Object subEnum  = enumClass.getField("SUBTITLE").get(null);
            Object subChat  = iChatClass.getMethod("a", String.class)
                    .invoke(null, "{\"text\":\"" + subtitle + "\"}");
            sendPacket(player, ctor2.newInstance(subEnum, subChat));

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void sendTabTitle(Player player, String header, String footer) {
        if (header == null) header = "";
        if (footer == null) footer = "";
        header = ChatColor.translateAlternateColorCodes('&', header).replace("%player%", player.getDisplayName());
        footer = ChatColor.translateAlternateColorCodes('&', footer).replace("%player%", player.getDisplayName());
        try {
            Class<?> iChat = getNMSClass("IChatBaseComponent").getDeclaredClasses()[0];
            Object h = iChat.getMethod("a", String.class).invoke(null, "{\"text\":\"" + header + "\"}");
            Object f = iChat.getMethod("a", String.class).invoke(null, "{\"text\":\"" + footer + "\"}");
            Constructor<?> ctor = getNMSClass("PacketPlayOutPlayerListHeaderFooter")
                    .getConstructor(getNMSClass("IChatBaseComponent"));
            Object packet = ctor.newInstance(h);
            Field fieldB = packet.getClass().getDeclaredField("b");
            fieldB.setAccessible(true);
            fieldB.set(packet, f);
            sendPacket(player, packet);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
