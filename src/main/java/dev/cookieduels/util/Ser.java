package dev.cookieduels.util;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/** Serialization helpers for items, effects and locations. */
public final class Ser {
    private Ser() {}

    public static boolean empty(ItemStack it) { return it == null || it.getType().isAir() || it.getAmount() <= 0; }

    public static byte[] items(ItemStack[] items) {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream(); DataOutputStream out = new DataOutputStream(bos)) {
            out.writeInt(items.length);
            for (ItemStack it : items) {
                if (empty(it)) { out.writeInt(0); continue; }
                byte[] b = it.serializeAsBytes();
                out.writeInt(b.length);
                out.write(b);
            }
            out.flush();
            return bos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static ItemStack[] items(byte[] data) {
        if (data == null) return new ItemStack[0];
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            int n = in.readInt();
            ItemStack[] out = new ItemStack[n];
            for (int i = 0; i < n; i++) {
                int len = in.readInt();
                if (len == 0) continue;
                byte[] b = in.readNBytes(len);
                out[i] = ItemStack.deserializeBytes(b);
            }
            return out;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static byte[] item(ItemStack it) { return empty(it) ? null : it.serializeAsBytes(); }

    public static ItemStack item(byte[] b) { return b == null || b.length == 0 ? null : ItemStack.deserializeBytes(b); }

    public static ItemStack[] cloneAll(ItemStack[] in) {
        ItemStack[] out = new ItemStack[in.length];
        for (int i = 0; i < in.length; i++) out[i] = empty(in[i]) ? null : in[i].clone();
        return out;
    }

    public static String effects(List<PotionEffect> effects) {
        StringBuilder sb = new StringBuilder();
        for (PotionEffect e : effects) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getType().getKey().asString()).append(',').append(e.getAmplifier()).append(',').append(e.getDuration());
        }
        return sb.toString();
    }

    public static List<PotionEffect> effects(String s) {
        List<PotionEffect> out = new ArrayList<>();
        if (s == null || s.isBlank()) return out;
        var reg = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT);
        for (String part : s.split(";")) {
            String[] f = part.split(",");
            if (f.length < 3) continue;
            NamespacedKey key = NamespacedKey.fromString(f[0]);
            PotionEffectType type = key == null ? null : reg.get(key);
            if (type == null) continue;
            out.add(new PotionEffect(type, Integer.parseInt(f[2]), Integer.parseInt(f[1])));
        }
        return out;
    }

    public static String loc(Location l) {
        if (l == null || l.getWorld() == null) return "";
        return l.getWorld().getName() + ";" + l.getX() + ";" + l.getY() + ";" + l.getZ() + ";" + l.getYaw() + ";" + l.getPitch();
    }

    public static Location loc(String s) {
        if (s == null || s.isBlank()) return null;
        String[] f = s.split(";");
        if (f.length < 6) return null;
        World w = Bukkit.getWorld(f[0]);
        if (w == null) return null;
        return new Location(w, Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3]),
                Float.parseFloat(f[4]), Float.parseFloat(f[5]));
    }
}
