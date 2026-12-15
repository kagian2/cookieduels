package dev.cookieduels.storage;

import dev.cookieduels.util.Ser;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.io.*;
import java.util.ArrayList;
import java.util.List;

/** Everything we take away from a player when they enter a match/editor, so it can be given back. */
public record PlayerState(ItemStack[] contents, List<PotionEffect> effects, int level, float exp, double health,
                          int food, float saturation, String location, GameMode gameMode, boolean allowFlight) {

    public static PlayerState capture(Player p) {
        return new PlayerState(Ser.cloneAll(p.getInventory().getContents()), new ArrayList<>(p.getActivePotionEffects()),
                p.getLevel(), p.getExp(), p.getHealth(), p.getFoodLevel(), p.getSaturation(),
                Ser.loc(p.getLocation()), p.getGameMode(), p.getAllowFlight());
    }

    /** Restores the player. When teleporting, {@code teleport} wins over the saved location if non-null. */
    public void apply(Player p, Location teleport, boolean doTeleport) {
        p.closeInventory();
        p.setItemOnCursor(null);
        p.getInventory().setContents(Ser.cloneAll(contents));
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
        p.addPotionEffects(effects);
        p.setLevel(level);
        p.setExp(exp);
        p.setGameMode(gameMode == null ? GameMode.SURVIVAL : gameMode);
        p.setAllowFlight(allowFlight || p.getGameMode() == GameMode.CREATIVE || p.getGameMode() == GameMode.SPECTATOR);
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        double max = attr == null ? 20 : attr.getValue();
        p.setHealth(Math.max(0.5, Math.min(max, health)));
        p.setFoodLevel(food);
        p.setSaturation(saturation);
        p.setFireTicks(0);
        p.setFallDistance(0);
        if (doTeleport) {
            Location to = teleport != null ? teleport : Ser.loc(location);
            if (to != null) p.teleport(to);
        }
        p.updateInventory();
    }

    public byte[] toBytes() {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream(); DataOutputStream out = new DataOutputStream(bos)) {
            byte[] items = Ser.items(contents);
            out.writeInt(items.length);
            out.write(items);
            out.writeUTF(Ser.effects(effects));
            out.writeInt(level);
            out.writeFloat(exp);
            out.writeDouble(health);
            out.writeInt(food);
            out.writeFloat(saturation);
            out.writeUTF(location == null ? "" : location);
            out.writeUTF(gameMode == null ? "SURVIVAL" : gameMode.name());
            out.writeBoolean(allowFlight);
            out.flush();
            return bos.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static PlayerState fromBytes(byte[] data) {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            byte[] items = in.readNBytes(in.readInt());
            return new PlayerState(Ser.items(items), Ser.effects(in.readUTF()), in.readInt(), in.readFloat(),
                    in.readDouble(), in.readInt(), in.readFloat(), in.readUTF(), GameMode.valueOf(in.readUTF()), in.readBoolean());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
