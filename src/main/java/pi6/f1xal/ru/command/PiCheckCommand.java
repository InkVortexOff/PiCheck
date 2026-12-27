package pi6.f1xal.ru.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import pi6.f1xal.ru.PiCheck;
import pi6.f1xal.ru.check.CheckManager;
import pi6.f1xal.ru.db.Database;
import pi6.f1xal.ru.util.ColorUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class PiCheckCommand implements TabExecutor {

    private final PiCheck plugin;
    private final CheckManager manager;
    private final Database database;

    public PiCheckCommand(PiCheck plugin, CheckManager manager, Database database) {
        this.plugin = plugin;
        this.manager = manager;
        this.database = database;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        switch (sub) {
            case "reload" -> {
                if (!sender.hasPermission("picheck.reload")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                plugin.reloadConfig();
                sendMessage(sender, "messages.reload", "&aКонфигурация перезагружена.", null);

                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%staff%", sender.getName());

                manager.notifyAdmins(
                        "messages.broadcast.reload",
                        "&8[&aPiCheck&8] &f%staff% &7перезагрузил конфигурацию.",
                        placeholders,
                        null
                );

                return true;
            }

            case "help" -> {
                sendHelp(sender);
                return true;
            }

            case "menu" -> {
                if (!(sender instanceof Player player)) {
                    sendMessage(sender, "messages.player-only", "&cКоманда доступна только игроку.", null);
                    return true;
                }

                if (!player.hasPermission("picheck.menu")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sendMessage(sender, "messages.player-not-found", "&cИгрок не найден.", null);
                    return true;
                }

                manager.openMenu(player, target);
                return true;
            }

            case "check" -> {
                handleCheck(sender, Arrays.copyOfRange(args, 1, args.length));
                return true;
            }

            case "pass" -> {
                if (!sender.hasPermission("picheck.pass")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sendMessage(sender, "messages.player-not-found", "&cИгрок не найден.", null);
                    return true;
                }

                String type = args.length >= 3 ? args[2] : null;
                manager.passCheck(sender, target, type);
                return true;
            }

            case "cancel" -> {
                if (!sender.hasPermission("picheck.cancel")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sendMessage(sender, "messages.player-not-found", "&cИгрок не найден.", null);
                    return true;
                }

                manager.cancelTimer(sender, target);
                return true;
            }

            case "history" -> {
                if (!sender.hasPermission("picheck.history")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                CompletableFuture<List<String>> future;

                if (args[1].equalsIgnoreCase("staff") && args.length >= 3) {
                    future = database.getHistoryByStaff(args[2]);
                } else {
                    future = database.getHistoryByPlayer(args[1]);
                }

                future.thenAccept(lines -> {
                    if (!plugin.isEnabled()) {
                        return;
                    }

                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (sender instanceof Player player && !player.isOnline()) {
                            return;
                        }

                        sendMessage(sender, "messages.history-header", "&8&m----------&r &cИстория проверок &8&m----------", null);

                        if (lines.isEmpty()) {
                            sendMessage(sender, "messages.history-empty", "&7История пуста.", null);
                            return;
                        }

                        for (String line : lines) {
                            sender.sendMessage(ColorUtil.color(line));
                        }
                    });
                });

                return true;
            }

            case "note" -> {
                if (!sender.hasPermission("picheck.note")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 3) {
                    sendUsage(sender);
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                String playerName = args[1];
                String uuid = target != null ? target.getUniqueId().toString() : "";
                String text = String.join(" ", Arrays.copyOfRange(args, 2, args.length));

                database.insertNote(uuid, playerName, sender.getName(), text);

                sendMessage(
                        sender,
                        "messages.note-added",
                        "&aЗаметка добавлена для игрока &f%player%&a.",
                        Map.of("%player%", playerName)
                );

                Map<String, String> placeholders = new HashMap<>();
                placeholders.put("%staff%", sender.getName());
                placeholders.put("%player%", playerName);
                placeholders.put("%note%", text);

                manager.notifyAdmins(
                        "messages.broadcast.note",
                        "&8[&ePiCheck&8] &f%staff% &7добавил заметку для &f%player%&7: &f%note%",
                        placeholders,
                        null
                );

                return true;
            }

            case "notes" -> {
                if (!sender.hasPermission("picheck.history")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                database.getNotes(args[1]).thenAccept(lines -> {
                    if (!plugin.isEnabled()) {
                        return;
                    }

                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (sender instanceof Player player && !player.isOnline()) {
                            return;
                        }

                        sendMessage(sender, "messages.notes-header", "&8&m----------&r &cЗаметки &8&m----------", null);

                        if (lines.isEmpty()) {
                            sendMessage(sender, "messages.notes-empty", "&7Заметок нет.", null);
                            return;
                        }

                        for (String line : lines) {
                            sender.sendMessage(ColorUtil.color(line));
                        }
                    });
                });

                return true;
            }

            case "info" -> {
                if (!sender.hasPermission("picheck.info")) {
                    sendMessage(sender, "messages.no-permission", "&cНедостаточно прав.", null);
                    return true;
                }

                if (args.length < 2) {
                    sendUsage(sender);
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sendMessage(sender, "messages.player-not-found", "&cИгрок не найден.", null);
                    return true;
                }

                manager.sendPlayerInfo(sender, target);
                return true;
            }

            default -> {
                if (manager.isValidCheck(sub)) {
                    handleCheck(sender, args);
                } else {
                    sendUsage(sender);
                }

                return true;
            }
        }
    }

    private void handleCheck(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sendUsage(sender);
            return;
        }

        if (args.length == 1) {
            String type = args[0];

            if (!manager.isValidCheck(type)) {
                sendMessage(
                        sender,
                        "messages.unknown-check",
                        "&cНеизвестная проверка: &f%check%",
                        Map.of("%check%", type)
                );
                return;
            }

            if (!(sender instanceof Player player)) {
                sendMessage(sender, "messages.player-only", "&cКоманда доступна только игроку.", null);
                return;
            }

            manager.startCheck(sender, player, type);
            return;
        }

        String first = args[0].toLowerCase(Locale.ROOT);
        String second = args[1].toLowerCase(Locale.ROOT);

        boolean firstIsCheck = manager.isValidCheck(first);
        boolean secondIsCheck = manager.isValidCheck(second);

        String type;
        String targetName;

        if (firstIsCheck && !secondIsCheck) {
            type = first;
            targetName = args[1];
        } else if (!firstIsCheck && secondIsCheck) {
            targetName = args[0];
            type = second;
        } else if (firstIsCheck) {
            type = first;
            targetName = args[1];
        } else {
            sendMessage(
                    sender,
                    "messages.unknown-check",
                    "&cНеизвестная проверка или неверный порядок аргументов.",
                    null
            );
            return;
        }

        Player target = Bukkit.getPlayerExact(targetName);

        if (target == null) {
            sendMessage(
                    sender,
                    "messages.player-not-found",
                    "&cИгрок не найден: &f%player%",
                    Map.of("%player%", targetName)
            );
            return;
        }

        manager.startCheck(sender, target, type);
    }

    private void sendHelp(CommandSender sender) {
        List<String> help = plugin.getConfig().getStringList("messages.help");

        if (help.isEmpty()) {
            sendUsage(sender);
            return;
        }

        for (String line : help) {
            sender.sendMessage(ColorUtil.color(line));
        }
    }

    private void sendUsage(CommandSender sender) {
        sendMessage(
                sender,
                "messages.usage",
                "&cИспользование: &f/picheck check <игрок> <тип>&7, &f/picheck menu <игрок>",
                null
        );
    }

    private void sendMessage(CommandSender sender, String path, String def, Map<String, String> placeholders) {
        String raw = plugin.getConfig().getString(path, def);

        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                raw = raw.replace(entry.getKey(), entry.getValue() == null ? "" : entry.getValue());
            }
        }

        sender.sendMessage(ColorUtil.color(raw));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> list = new ArrayList<>();

            list.add("check");
            list.add("menu");
            list.add("pass");
            list.add("cancel");
            list.add("history");
            list.add("note");
            list.add("notes");
            list.add("info");
            list.add("reload");
            list.add("help");

            list.addAll(manager.getCheckTypes());

            return filter(list, args[0]);
        }

        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);

            if (sub.equals("reload") || sub.equals("help")) {
                return Collections.emptyList();
            }

            if (sub.equals("history")) {
                List<String> list = new ArrayList<>();
                list.add("staff");
                list.addAll(getOnlinePlayerNames());
                return filter(list, args[1]);
            }

            if (
                    sub.equals("check")
                            || sub.equals("menu")
                            || sub.equals("pass")
                            || sub.equals("cancel")
                            || sub.equals("note")
                            || sub.equals("notes")
                            || sub.equals("info")
                            || manager.isValidCheck(sub)
            ) {
                return filter(getOnlinePlayerNames(), args[1]);
            }

            return Collections.emptyList();
        }

        if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);

            if (sub.equals("check") || sub.equals("pass")) {
                return filter(manager.getCheckTypes(), args[2]);
            }

            if (sub.equals("history") && args[1].equalsIgnoreCase("staff")) {
                return filter(getOnlinePlayerNames(), args[2]);
            }

            return Collections.emptyList();
        }

        return Collections.emptyList();
    }

    private List<String> getOnlinePlayerNames() {
        List<String> names = new ArrayList<>();

        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }

        return names;
    }

    private List<String> filter(List<String> input, String current) {
        List<String> result = new ArrayList<>();

        for (String s : input) {
            if (s.toLowerCase(Locale.ROOT).startsWith(current.toLowerCase(Locale.ROOT))) {
                result.add(s);
            }
        }

        return result;
    }
}