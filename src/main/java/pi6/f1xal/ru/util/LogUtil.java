package pi6.f1xal.ru.util;

import org.bukkit.Bukkit;
import pi6.f1xal.ru.PiCheck;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;

public class LogUtil {

    private final PiCheck plugin;
    private final Path folder;

    public LogUtil(PiCheck plugin) {
        this.plugin = plugin;
        this.folder = plugin.getDataFolder().toPath()
                .resolve(plugin.getConfig().getString("options.log-folder", "logs"));

        try {
            Files.createDirectories(folder);
        } catch (IOException exception) {
            plugin.getLogger().warning("Не удалось создать папку логов: " + exception.getMessage());
        }
    }

    public void log(String message) {
        String line = "[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH-mm-ss")) + "] "
                + ColorUtil.strip(message);

        if (plugin.getConfig().getBoolean("options.log-to-console", true)) {
            plugin.getLogger().info(line);
        }

        if (plugin.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> writeLine(line));
        } else {
            writeLine(line);
        }
    }

    private synchronized void writeLine(String line) {
        try {
            String fileName = "log-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yy-MM-dd")) + ".txt";
            Path file = folder.resolve(fileName);

            Files.write(
                    file,
                    Collections.singletonList(line),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            plugin.getLogger().warning("Не удалось записать лог: " + exception.getMessage());
        }
    }
}