package pi6.f1xal.ru.listener;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pi6.f1xal.ru.PiCheck;
import pi6.f1xal.ru.check.CheckManager;

public class ProtectionListener implements Listener {

    private final PiCheck plugin;
    private final CheckManager manager;

    public ProtectionListener(PiCheck plugin, CheckManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-move", true)) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();

        if (to == null) {
            return;
        }

        if (
                from.getX() != to.getX()
                        || from.getY() != to.getY()
                        || from.getZ() != to.getZ()
                        || from.getYaw() != to.getYaw()
                        || from.getPitch() != to.getPitch()
        ) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-commands", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-block-break", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-block-place", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-interact", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (!manager.isActive(event.getPlayer().getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-drop", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        if (!manager.isActive(player.getUniqueId())) {
            return;
        }

        if (!plugin.getConfig().getBoolean("freeze.cancel-damage", true)) {
            return;
        }

        event.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.handleQuit(event.getPlayer());
    }
}