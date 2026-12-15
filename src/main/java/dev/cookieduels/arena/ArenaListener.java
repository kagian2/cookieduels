package dev.cookieduels.arena;

import dev.cookieduels.CookieDuelsPlugin;
import dev.cookieduels.kit.Rule;
import dev.cookieduels.match.Match;
import dev.cookieduels.util.Text;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;

/**
 * Enforces kit build rules and records every block change inside in-use arenas so it can be rolled back.
 * Recording runs at MONITOR (only for changes that actually happen), rule checks at HIGH.
 */
public final class ArenaListener implements Listener {
    private final CookieDuelsPlugin pl;

    public ArenaListener(CookieDuelsPlugin pl) { this.pl = pl; }

    private void rec(Block b) {
        Arena a = pl.arenas().activeAt(b);
        if (a != null) a.record(b);
    }

    private void rec(BlockState s) {
        Arena a = pl.arenas().activeAt(s.getBlock());
        if (a != null) a.record(s);
    }

    // ---------- wand ----------

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWand(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || e.getClickedBlock() == null || !pl.arenas().isWand(e.getItem())) return;
        if (!e.getPlayer().hasPermission("duels.admin")) return;
        e.setCancelled(true);
        int which = e.getAction().isLeftClick() ? 1 : 2;
        Block b = e.getClickedBlock();
        pl.arenas().select(e.getPlayer(), which, b.getLocation());
        Text.send(e.getPlayer(), "<yellow>Position " + which + " set to <white>" + b.getX() + ", " + b.getY() + ", " + b.getZ());
    }

    // ---------- rules ----------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlaceRule(BlockPlaceEvent e) {
        Match m = pl.matches().get(e.getPlayer());
        if (m == null) return;
        if (!m.kit().rule(Rule.BUILD) || !m.arena().contains(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakRule(BlockBreakEvent e) {
        Match m = pl.matches().get(e.getPlayer());
        if (m == null) return;
        Block b = e.getBlock();
        if (!m.arena().contains(b)) { e.setCancelled(true); return; }
        boolean placed = m.arena().wasPlaced(b);
        if (placed ? !m.kit().rule(Rule.BUILD) : !m.kit().rule(Rule.BREAK_ARENA)) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketRule(PlayerBucketEmptyEvent e) {
        Match m = pl.matches().get(e.getPlayer());
        if (m != null && (!m.kit().rule(Rule.BUILD) || !m.arena().contains(e.getBlock()))) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFillRule(PlayerBucketFillEvent e) {
        Match m = pl.matches().get(e.getPlayer());
        if (m != null && (!m.kit().rule(Rule.BUILD) || !m.arena().contains(e.getBlock()))) e.setCancelled(true);
    }

    private void filterExplosion(Block origin, List<Block> blocks) {
        Arena a = pl.arenas().activeAt(origin);
        if (a == null) {
            // Explosion outside an active arena must not reach into one.
            blocks.removeIf(b -> pl.arenas().activeAt(b) != null);
            return;
        }
        Match m = a.match();
        if (m != null && !m.kit().rule(Rule.EXPLOSIONS)) { blocks.clear(); return; }
        blocks.removeIf(b -> !a.contains(b));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplodeRule(EntityExplodeEvent e) { filterExplosion(e.getLocation().getBlock(), e.blockList()); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplodeRule(BlockExplodeEvent e) { filterExplosion(e.getBlock(), e.blockList()); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlowRule(BlockFromToEvent e) {
        Arena from = pl.arenas().activeAt(e.getBlock());
        if (from != null && !from.contains(e.getToBlock())) e.setCancelled(true);
    }

    // ---------- recording ----------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) { rec(e.getBlockReplacedState()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMultiPlace(BlockMultiPlaceEvent e) { for (BlockState s : e.getReplacedBlockStates()) rec(s); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        rec(e.getBlock());
        // Blocks that pop off with it (torches, carpets, double plants, beds...)
        for (var face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN,
                org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            rec(e.getBlock().getRelative(face));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) { for (Block b : e.blockList()) rec(b); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        for (Block b : e.blockList()) rec(b);
        rec(e.getExplodedBlockState());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent e) { rec(e.getToBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(BlockGrowEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTntPrime(TNTPrimeEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent e) { rec(e.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        rec(e.getBlock());
        rec(e.getBlock().getRelative(e.getDirection()));
        for (Block b : e.getBlocks()) {
            rec(b);
            rec(b.getRelative(e.getDirection()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        rec(e.getBlock());
        rec(e.getBlock().getRelative(e.getDirection().getOppositeFace()));
        for (Block b : e.getBlocks()) {
            rec(b);
            rec(b.getRelative(e.getDirection()));
        }
    }

    /** Anchors being charged, beds, doors, trapdoors, fire from flint & steel etc. change state via interaction. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null) return;
        rec(b);
        rec(b.getRelative(e.getBlockFace()));
        if (b.getBlockData() instanceof org.bukkit.block.data.type.Bed) {
            for (var face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
                    org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) rec(b.getRelative(face));
        }
    }
}
