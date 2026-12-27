package pi6.f1xal.ru;

import org.bukkit.plugin.java.JavaPlugin;

import pi6.f1xal.ru.check.CheckManager;
import pi6.f1xal.ru.command.PiCheckCommand;
import pi6.f1xal.ru.db.Database;
import pi6.f1xal.ru.listener.MenuListener;
import pi6.f1xal.ru.listener.ProtectionListener;
import pi6.f1xal.ru.util.LogUtil;

public final class PiCheck extends JavaPlugin {

    private LogUtil logUtil;
    private Database database;
    private CheckManager checkManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadConfig();

        this.logUtil = new LogUtil(this);
        this.database = new Database(this);
        this.checkManager = new CheckManager(this, database, logUtil);

        PiCheckCommand command = new PiCheckCommand(this, checkManager, database);

        if (getCommand("picheck") != null) {
            getCommand("picheck").setExecutor(command);
            getCommand("picheck").setTabCompleter(command);
        } else {
            getLogger().severe("Команда picheck не найдена в plugin.yml");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(new MenuListener(this, checkManager), this);
        getServer().getPluginManager().registerEvents(new ProtectionListener(this, checkManager), this);

        pi6.f1xal.lib.Startup.printManaged(this, "PiCheck", new String[]{
                "options.database-file"});
    }

    @Override
    public void onDisable() {
        if (checkManager != null) {
            checkManager.shutdown();
        }

        if (logUtil != null) {
            logUtil.log("PiCheck выключён.");
        }
    }

    public LogUtil getLogUtil() {
        return logUtil;
    }

    public Database getDatabase() {
        return database;
    }

    public CheckManager getCheckManager() {
        return checkManager;
    }
}