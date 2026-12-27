package pi6.f1xal.ru.check;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import pi6.f1xal.ru.PiCheck;
import pi6.f1xal.ru.db.Database;
import pi6.f1xal.ru.util.ColorUtil;
import pi6.f1xal.ru.util.LogUtil;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class CheckManager {

    private final PiCheck plugin;
    private final Database database;
    private final LogUtil log;

    private final Map<UUID, ActiveCheck> active = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Long>> cooldowns = new ConcurrentHashMap<>();

    private final NamespacedKey menuKey;

    public CheckManager(PiCheck plugin, Database database, LogUtil log) {
        this.plugin = plugin;
        this.database = database;
        this.log = log;
        this.menuKey = new NamespacedKey(plugin, "picheck-check");
    }

    public boolean isValidCheck(String type) {
        return resolveCheckKey(type) != null;
    }

    public String resolveCheckKey(String type) {
        if (type == null) {
            return null;
        }

        ConfigurationSection section = plugin.getConfig().getConfigurationSection("checks");
        if (section == null) {
            return null;
        }

        for (String key : section.getKeys(false)) {
            if (key.equalsIgnoreCase(type)) {
                return key;
            }
        }

        return null;
    }

    public List<String> getCheckTypes() {
        List<String> types = new ArrayList<>();

        ConfigurationSection section = plugin.getConfig().getConfigurationSection("checks");
        if (section == null) {
            return types;
        }

        for (String key : section.getKeys(false)) {
            types.add(key.toLowerCase(Locale.ROOT));
        }

        return types;
    }

    public boolean hasCheckPermission(CommandSender sender, String key) {
        if (!sender.hasPermission("picheck.use")) {
            return false;
        }

        if (!plugin.getConfig().getBoolean("options.permission-per-check", true)) {
            return true;
        }

        return sender.hasPermission("picheck.check." + key)
                || sender.hasPermission("picheck.check.*");
    }

    public boolean isActive(UUID uuid) {
        return active.containsKey(uuid);
    }

    public void shutdown() {
        for (ActiveCheck check : active.values()) {
            cancelTask(check);
        }

        active.clear();
    }

    public void startCheck(CommandSender staff, Player target, String rawType) {
        String key = resolveCheckKey(rawType);

        if (key == null) {
            sendMessage(
                    staff,
                    "messages.unknown-check",
                    "&cНеизвестная проверка: &f%check%",
                    Map.of("%check%", rawType == null ? "" : rawType)
            );
            return;
        }

        if (!hasCheckPermission(staff, key)) {
            sendMessage(staff, "messages.no-permission", "&cНедостаточно прав.", null);
            return;
        }

        if (active.containsKey(target.getUniqueId())) {
            sendMessage(
                    staff,
                    "messages.already-active",
                    "&cИгрок &f%player% &cуже находится на проверке.",
                    Map.of("%player%", target.getName())
            );
            return;
        }

        long cooldown = getCooldown(target.getUniqueId(), key);
        String bypass = plugin.getConfig().getString("cooldown.bypass-permission", "picheck.bypass.cooldown");

        if (cooldown > 0 && !staff.hasPermission(bypass)) {
            sendMessage(
                    staff,
                    "messages.cooldown",
                    "&cПодожди ещё &f%time% сек&c перед проверкой &f%check%&c.",
                    Map.of(
                            "%time%", String.valueOf(cooldown),
                            "%check%", key
                    )
            );
            return;
        }

        String brand = target.getClientBrandName() == null ? "unknown" : target.getClientBrandName();
        int ping = target.getPing();
        String ip = target.getAddress() != null && target.getAddress().getAddress() != null
                ? target.getAddress().getAddress().getHostAddress()
                : "unknown";

        String teleportPath = "checks." + key + ".target.teleport";

        World world = Bukkit.getWorld(plugin.getConfig().getString(teleportPath + ".world", target.getWorld().getName()));
        if (world == null) {
            world = target.getWorld();
        }

        Location from = target.getLocation();

        double x = plugin.getConfig().getDouble(teleportPath + ".x", from.getX());
        double y = plugin.getConfig().getDouble(teleportPath + ".y", from.getY());
        double z = plugin.getConfig().getDouble(teleportPath + ".z", from.getZ());
        float yaw = (float) plugin.getConfig().getDouble(teleportPath + ".yaw", from.getYaw());
        float pitch = (float) plugin.getConfig().getDouble(teleportPath + ".pitch", from.getPitch());

        target.teleport(new Location(world, x, y, z, yaw, pitch));

        Map<String, String> placeholders = placeholders(target, staff.getName(), key, brand, ping, ip);

        sendTitle(
                target,
                plugin.getConfig().getString("checks." + key + ".target.title", ""),
                plugin.getConfig().getString("checks." + key + ".target.subtitle", ""),
                plugin.getConfig().getInt("checks." + key + ".target.fade-in", 10),
                plugin.getConfig().getInt("checks." + key + ".target.stay", 70),
                plugin.getConfig().getInt("checks." + key + ".target.fade-out", 20)
        );

        sendChatLines(target, "checks." + key + ".target.chat", placeholders);
        playSound(target, "sounds.check-target");

        if (staff instanceof Player staffPlayer) {
            sendTitle(
                    staffPlayer,
                    plugin.getConfig().getString("checks." + key + ".staff.title", ""),
                    plugin.getConfig().getString("checks." + key + ".staff.subtitle", ""),
                    plugin.getConfig().getInt("checks." + key + ".staff.fade-in", 5),
                    plugin.getConfig().getInt("checks." + key + ".staff.stay", 40),
                    plugin.getConfig().getInt("checks." + key + ".staff.fade-out", 10)
            );

            sendChatLines(staffPlayer, "checks." + key + ".staff.chat", placeholders);
            playSound(staffPlayer, "sounds.check-staff");
        }

        notifyAdmins(
                "messages.broadcast.check",
                "&8[&cPiCheck&8] &f%staff% &7начал проверку &c%check% &7для игрока &f%player%&7.",
                placeholders,
                "sounds.check-staff"
        );

        CompletableFuture<Integer> future = database.insertCheck(
                target.getUniqueId().toString(),
                target.getName(),
                staff instanceof Player ? ((Player) staff).getUniqueId().toString() : "CONSOLE",
                staff.getName(),
                key,
                "STARTED",
                brand,
                ping,
                ip
        );

        ActiveCheck check = new ActiveCheck(
                target.getUniqueId(),
                target.getName(),
                key,
                staff instanceof Player ? ((Player) staff).getUniqueId() : null,
                staff.getName(),
                future,
                brand,
                ping,
                ip
        );

        active.put(target.getUniqueId(), check);
        setCooldown(target.getUniqueId(), key);

        if (plugin.getConfig().getBoolean("timer.enabled", true)) {
            check.secondsLeft = plugin.getConfig().getInt("timer.seconds", 60);
            check.taskId = Bukkit.getScheduler()
                    .runTaskTimer(plugin, () -> tick(check), 20L, 20L)
                    .getTaskId();
        }
    }

    public void passCheck(CommandSender staff, Player target, String rawType) {
        ActiveCheck check = active.get(target.getUniqueId());

        if (check == null) {
            sendMessage(
                    staff,
                    "messages.no-active-check",
                    "&cУ игрока &f%player% &cнет активной проверки.",
                    Map.of("%player%", target.getName())
            );
            return;
        }

        if (rawType != null) {
            String key = resolveCheckKey(rawType);

            if (key == null || !check.checkKey.equalsIgnoreCase(key)) {
                sendMessage(
                        staff,
                        "messages.wrong-check-type",
                        "&cАктивная проверка не совпадает с типом &f%check%&c.",
                        Map.of("%check%", rawType)
                );
                return;
            }
        }

        active.remove(target.getUniqueId());
        cancelTask(check);

        check.dbFuture.thenAccept(id -> {
            if (id != null && id > 0) {
                database.updateCheckStatus(id, "PASSED");
            }
        });

        Map<String, String> placeholders = placeholders(check, target);

        sendTitle(
                target,
                msg("messages.pass-target-title", "&aПРОВЕРКА ПРОЙДЕНА"),
                msg("messages.pass-target-subtitle", "&fСпасибо!"),
                5,
                50,
                10
        );

        sendChatLines(target, "messages.pass-target-chat", placeholders);
        playSound(target, "sounds.pass-target");

        if (staff instanceof Player staffPlayer) {
            sendTitle(
                    staffPlayer,
                    msg("messages.pass-staff-title", "&aПроверка пройдена"),
                    msg("messages.pass-staff-subtitle", "&fИгрок: %player%"),
                    5,
                    50,
                    10
            );

            sendChatLines(staffPlayer, "messages.pass-staff-chat", placeholders);
            playSound(staffPlayer, "sounds.pass-staff");
        }

        notifyAdmins(
                "messages.broadcast.pass",
                "&8[&aPiCheck&8] &f%staff% &7завершил проверку &a%check% &7для игрока &f%player%&7.",
                placeholders,
                "sounds.pass-staff"
        );
    }

    public void cancelTimer(CommandSender staff, Player target) {
        ActiveCheck check = active.get(target.getUniqueId());

        if (check == null) {
            sendMessage(
                    staff,
                    "messages.cancel.no-active",
                    "&cУ игрока &f%player% &cнет активной проверки.",
                    Map.of("%player%", target.getName())
            );
            return;
        }

        if (check.taskId == -1) {
            sendMessage(
                    staff,
                    "messages.cancel.no-timer",
                    "&cУ проверки игрока &f%player% &cнет активного таймера.",
                    Map.of("%player%", target.getName())
            );
            return;
        }

        plugin.getLogger().info("Отмена таймера для " + target.getName() + ", taskId=" + check.taskId);

        Bukkit.getScheduler().cancelTask(check.taskId);
        check.taskId = -1;

        Map<String, String> placeholders = placeholders(check, target);

        sendMessage(
                staff,
                "messages.cancel.success",
                "&aТаймер проверки для игрока &f%player% &aостановлен.",
                Map.of("%player%", target.getName())
        );

        notifyAdmins(
                "messages.cancel.broadcast",
                "&8[&ePiCheck&8] &f%staff% &7остановил таймер проверки &e%check% &7для игрока &f%player%&7.",
                placeholders,
                null
        );
    }

    public void handleQuit(Player player) {
        ActiveCheck check = active.remove(player.getUniqueId());

        if (check == null) {
            return;
        }

        cancelTask(check);

        check.dbFuture.thenAccept(id -> {
            if (id != null && id > 0) {
                database.updateCheckStatus(id, "LEFT");
            }
        });

        Map<String, String> placeholders = placeholders(check, player);

        executeCommands("on-leave.commands", placeholders);

        notifyAdmins(
                "messages.broadcast.left",
                "&8[&cPiCheck&8] &f%player% &7вышел во время проверки &c%check%&7.",
                placeholders,
                "sounds.error"
        );
    }

    public void openMenu(Player viewer, Player target) {
        if (!viewer.hasPermission("picheck.menu")) {
            sendMessage(viewer, "messages.no-permission", "&cНедостаточно прав.", null);
            return;
        }

        String title = replace(
                plugin.getConfig().getString("menu.title", "PiCheck"),
                Map.of("%player%", target.getName())
        );

        int size = plugin.getConfig().getInt("menu.size", 27);

        if (size < 9 || size > 54 || size % 9 != 0) {
            size = 27;
        }

        CheckMenuHolder holder = new CheckMenuHolder(target.getUniqueId());
        Inventory inventory = Bukkit.createInventory(holder, size, ColorUtil.color(title));
        holder.setInventory(inventory);

        if (plugin.getConfig().getBoolean("menu.filler.enabled", true)) {
            Material fillerMaterial = Material.matchMaterial(
                    plugin.getConfig().getString("menu.filler.material", "GRAY_STAINED_GLASS_PANE")
            );

            if (fillerMaterial != null) {
                ItemStack filler = new ItemStack(fillerMaterial);
                ItemMeta fillerMeta = filler.getItemMeta();

                if (fillerMeta != null) {
                    fillerMeta.displayName(ColorUtil.color(plugin.getConfig().getString("menu.filler.name", " ")));
                    filler.setItemMeta(fillerMeta);
                }

                for (int i = 0; i < size; i++) {
                    inventory.setItem(i, filler);
                }
            }
        }

        ConfigurationSection items = plugin.getConfig().getConfigurationSection("menu.items");

        if (items != null) {
            for (String key : items.getKeys(false)) {
                String checkKey = resolveCheckKey(key);

                if (checkKey == null) {
                    continue;
                }

                if (!hasCheckPermission(viewer, checkKey)) {
                    continue;
                }

                Material material = Material.matchMaterial(items.getString(key + ".material", "PAPER"));
                if (material == null) {
                    continue;
                }

                int slot = items.getInt(key + ".slot", -1);
                if (slot < 0 || slot >= size) {
                    continue;
                }

                ItemStack item = new ItemStack(material);
                ItemMeta meta = item.getItemMeta();

                if (meta == null) {
                    continue;
                }

                meta.displayName(ColorUtil.color(items.getString(key + ".name", checkKey)));

                List<Component> lore = new ArrayList<>();
                for (String line : items.getStringList(key + ".lore")) {
                    lore.add(ColorUtil.color(line));
                }

                meta.lore(lore);
                meta.getPersistentDataContainer().set(menuKey, PersistentDataType.STRING, checkKey);

                item.setItemMeta(meta);
                inventory.setItem(slot, item);
            }
        }

        viewer.openInventory(inventory);
        playSound(viewer, "sounds.menu-click");
    }

    public void sendPlayerInfo(CommandSender sender, Player target) {
        String brand = target.getClientBrandName() == null ? "unknown" : target.getClientBrandName();
        int ping = target.getPing();
        String locale = target.locale().toLanguageTag();
        String ip = target.getAddress() != null && target.getAddress().getAddress() != null
                ? target.getAddress().getAddress().getHostAddress()
                : "unknown";

        Location location = target.getLocation();

        sendMessage(sender, "messages.info-header", "&8&m----------&r &cИнформация &8&m----------", null);

        sendInfoLine(sender, "Игрок", target.getName());
        sendInfoLine(sender, "UUID", target.getUniqueId().toString());
        sendInfoLine(sender, "Бренд клиента", brand);
        sendInfoLine(sender, "Пинг", String.valueOf(ping));
        sendInfoLine(sender, "Локаль", locale);
        sendInfoLine(sender, "IP", ip);
        sendInfoLine(sender, "Мир", target.getWorld().getName());
        sendInfoLine(sender, "Координаты",
                location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());

        log.log(sender.getName() + " запросил информацию о " + target.getName()
                + " (brand=" + brand + ", ping=" + ping + ", ip=" + ip + ")");
    }

    public void notifyAdmins(String path, String def, Map<String, String> placeholders, String soundPath) {
        String permission = plugin.getConfig().getString("options.notification-permission", "picheck.notify");
        String raw = replace(msg(path, def), placeholders);

        if (raw.isEmpty()) {
            return;
        }

        Component component = ColorUtil.color(raw);

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission(permission)) {
                player.sendMessage(component);

                if (soundPath != null) {
                    playSound(player, soundPath);
                }
            }
        }

        Bukkit.getConsoleSender().sendMessage(component);
        log.log(raw);
    }

    public String msg(String path, String def) {
        return plugin.getConfig().getString(path, def);
    }

    public void sendMessage(CommandSender sender, String path, String def, Map<String, String> placeholders) {
        String raw = replace(msg(path, def), placeholders);

        if (!raw.isEmpty()) {
            sender.sendMessage(ColorUtil.color(raw));
        }
    }

    private void sendInfoLine(CommandSender sender, String key, String value) {
        String line = msg("messages.info-line", "&7%key%: &f%value%")
                .replace("%key%", key)
                .replace("%value%", value);

        sender.sendMessage(ColorUtil.color(line));
    }

    private void tick(ActiveCheck check) {
        if (check.taskId == -1) {
            return;
        }

        Player target = Bukkit.getPlayer(check.targetUuid);

        if (target == null || !active.containsKey(check.targetUuid)) {
            cancelTask(check);
            return;
        }

        check.secondsLeft--;

        if (check.secondsLeft <= 0) {
            timeout(check);
            return;
        }

        String bar = plugin.getConfig().getString("timer.actionbar", "");

        if (!bar.isEmpty()) {
            Map<String, String> placeholders = placeholders(check, target);
            target.sendActionBar(ColorUtil.color(replace(bar, placeholders)));
        }
    }

    private void timeout(ActiveCheck check) {
        active.remove(check.targetUuid);
        cancelTask(check);

        check.dbFuture.thenAccept(id -> {
            if (id != null && id > 0) {
                database.updateCheckStatus(id, "TIMEOUT");
            }
        });

        Player target = Bukkit.getPlayer(check.targetUuid);
        Map<String, String> placeholders = placeholders(check, target);

        if (target != null) {
            sendChatLines(target, "messages.timeout-target-chat", placeholders);
            playSound(target, "sounds.error");
        }

        executeCommands("timer.on-timeout.commands", placeholders);

        notifyAdmins(
                "messages.broadcast.timeout",
                "&8[&cPiCheck&8] &f%player% &7не прошёл проверку &c%check% &7вовремя.",
                placeholders,
                "sounds.error"
        );
    }

    private Map<String, String> placeholders(
            Player target,
            String staffName,
            String check,
            String brand,
            int ping,
            String ip
    ) {
        Map<String, String> map = new HashMap<>();

        Location location = target.getLocation();

        map.put("%player%", target.getName());
        map.put("%staff%", staffName);
        map.put("%check%", check);
        map.put("%brand%", brand);
        map.put("%ping%", String.valueOf(ping));
        map.put("%ip%", ip);
        map.put("%world%", target.getWorld().getName());
        map.put("%x%", String.valueOf(location.getBlockX()));
        map.put("%y%", String.valueOf(location.getBlockY()));
        map.put("%z%", String.valueOf(location.getBlockZ()));
        map.put("%time%", String.valueOf(plugin.getConfig().getInt("timer.seconds", 60)));

        return map;
    }

    private Map<String, String> placeholders(ActiveCheck check, Player target) {
        Map<String, String> map = new HashMap<>();

        map.put("%player%", check.targetName);
        map.put("%staff%", check.staffName);
        map.put("%check%", check.checkKey);
        map.put("%brand%", check.brand);
        map.put("%ping%", String.valueOf(check.ping));
        map.put("%ip%", check.ip);
        map.put("%time%", String.valueOf(Math.max(0, check.secondsLeft)));

        if (target != null) {
            Location location = target.getLocation();
            map.put("%world%", target.getWorld().getName());
            map.put("%x%", String.valueOf(location.getBlockX()));
            map.put("%y%", String.valueOf(location.getBlockY()));
            map.put("%z%", String.valueOf(location.getBlockZ()));
        } else {
            map.put("%world%", "unknown");
            map.put("%x%", "?");
            map.put("%y%", "?");
            map.put("%z%", "?");
        }

        return map;
    }

    private void sendChatLines(Player player, String path, Map<String, String> placeholders) {
        for (String line : plugin.getConfig().getStringList(path)) {
            String raw = replace(line, placeholders);

            if (!raw.isEmpty()) {
                player.sendMessage(ColorUtil.color(raw));
            }
        }
    }

    private void sendTitle(Player player, String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        if ((title == null || title.isEmpty()) && (subtitle == null || subtitle.isEmpty())) {
            return;
        }

        Title.Times times = Title.Times.times(
                Duration.ofMillis(fadeIn * 50L),
                Duration.ofMillis(stay * 50L),
                Duration.ofMillis(fadeOut * 50L)
        );

        player.showTitle(Title.title(
                ColorUtil.color(title == null ? "" : title),
                ColorUtil.color(subtitle == null ? "" : subtitle),
                times
        ));
    }

    private void playSound(Player player, String path) {
        String name = plugin.getConfig().getString(path, "");

        if (name == null || name.isEmpty()) {
            return;
        }

        try {
            Sound sound = Sound.valueOf(name.toUpperCase(Locale.ROOT));
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void executeCommands(String path, Map<String, String> placeholders) {
        for (String command : plugin.getConfig().getStringList(path)) {
            String finalCommand = replace(command, placeholders);

            if (finalCommand.isEmpty()) {
                continue;
            }

            if (finalCommand.startsWith("/")) {
                finalCommand = finalCommand.substring(1);
            }

            String executable = finalCommand;

            Bukkit.getScheduler().runTask(plugin, () ->
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), executable)
            );
        }
    }

    private long getCooldown(UUID uuid, String check) {
        if (!plugin.getConfig().getBoolean("cooldown.enabled", true)) {
            return 0;
        }

        boolean perCheck = plugin.getConfig().getBoolean("cooldown.per-check", true);
        Map<String, Long> map = cooldowns.get(uuid);

        if (map == null) {
            return 0;
        }

        Long end = perCheck ? map.get(check.toLowerCase(Locale.ROOT)) : map.get("global");

        if (end == null) {
            return 0;
        }

        long now = System.currentTimeMillis();

        if (end <= now) {
            return 0;
        }

        return (end - now) / 1000L;
    }

    private void setCooldown(UUID uuid, String check) {
        if (!plugin.getConfig().getBoolean("cooldown.enabled", true)) {
            return;
        }

        int seconds = plugin.getConfig().getInt("cooldown.seconds", 60);
        long end = System.currentTimeMillis() + seconds * 1000L;

        Map<String, Long> map = cooldowns.computeIfAbsent(uuid, k -> new ConcurrentHashMap<>());

        if (plugin.getConfig().getBoolean("cooldown.per-check", true)) {
            map.put(check.toLowerCase(Locale.ROOT), end);
        } else {
            map.put("global", end);
        }
    }

    private void cancelTask(ActiveCheck check) {
        if (check.taskId != -1) {
            Bukkit.getScheduler().cancelTask(check.taskId);
            plugin.getLogger().info("Задача " + check.taskId + " отменена для " + check.targetName);
            check.taskId = -1;
        }
    }

    private String replace(String input, Map<String, String> placeholders) {
        if (input == null) {
            return "";
        }

        if (placeholders == null) {
            return input;
        }

        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            input = input.replace(entry.getKey(), entry.getValue() == null ? "" : entry.getValue());
        }

        return input;
    }

    public static class CheckMenuHolder implements InventoryHolder {

        private final UUID target;
        private Inventory inventory;

        public CheckMenuHolder(UUID target) {
            this.target = target;
        }

        public UUID getTarget() {
            return target;
        }

        public void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}