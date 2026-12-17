package dev.cookieduels.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;

import java.util.Locale;

public final class Text {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static String prefix = "";
    private static String name = "CookieDuels";

    private Text() {}

    public static void setPrefix(String p) { prefix = p == null ? "" : p; }

    public static void setName(String n) { name = (n == null || n.isBlank()) ? "CookieDuels" : n; }

    /** Configurable brand/server name (config: name). */
    public static String name() { return name; }

    public static Component mm(String s) { return MM.deserialize(s); }

    /** For item names/lore: no default italics. */
    public static Component item(String s) {
        return MM.deserialize(s).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static void send(CommandSender to, String msg) { to.sendMessage(MM.deserialize(prefix + msg)); }

    public static void raw(CommandSender to, String msg) { to.sendMessage(MM.deserialize(msg)); }

    public static String esc(String s) { return MM.escapeTags(s); }

    public static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }

    public static String plainMm(String s) { return plain(MM.deserialize(s)); }

    public static String pretty(Material m) {
        String[] parts = m.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }

    public static String time(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
