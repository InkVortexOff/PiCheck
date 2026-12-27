package pi6.f1xal.ru.listener;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import pi6.f1xal.ru.PiCheck;
import pi6.f1xal.ru.check.CheckManager;

public class MenuListener implements Listener {

    private final PiCheck plugin;
    private final CheckManager manager;
    private final NamespacedKey key;

    public MenuListener(PiCheck plugin, CheckManager manager) {
        this.plugin = plugin;
        this.manager = manager;
        this.key = new NamespacedKey(plugin, "picheck-check");
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();

        if (!(top.getHolder() instanceof CheckManager.CheckMenuHolder holder)) {
            return;
        }

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        if (event.getClickedInventory() == null || !event.getClickedInventory().equals(top)) {
            return;
        }

        ItemStack item = event.getCurrentItem();

        if (item == null || !item.hasItemMeta()) {
            return;
        }

        String check = item.getItemMeta()
                .getPersistentDataContainer()
                .get(key, PersistentDataType.STRING);

        if (check == null) {
            return;
        }

        player.closeInventory();

        Player target = Bukkit.getPlayer(holder.getTarget());

        if (target == null) {
            manager.sendMessage(player, "messages.player-not-found", "&cИгрок не найден.", null);
            return;
        }

        manager.startCheck(player, target, check);
    }
}