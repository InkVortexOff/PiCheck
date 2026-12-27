package pi6.f1xal.ru.db;

import pi6.f1xal.ru.PiCheck;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public class Database {

    private final PiCheck plugin;
    private final String url;
    private final Object lock = new Object();

    public Database(PiCheck plugin) {
        this.plugin = plugin;

        File file = new File(
                plugin.getDataFolder(),
                plugin.getConfig().getString("options.database-file", "data.db")
        );

        this.url = "jdbc:sqlite:" + file.getAbsolutePath();

        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            plugin.getLogger().severe("SQLite JDBC драйвер не найден: " + exception.getMessage());
        }

        createTables();
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    public void createTables() {
        synchronized (lock) {
            try (Connection connection = getConnection(); Statement statement = connection.createStatement()) {

                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS checks (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            player_uuid TEXT,
                            player_name TEXT,
                            staff_uuid TEXT,
                            staff_name TEXT,
                            check_type TEXT,
                            status TEXT,
                            started_at TEXT,
                            ended_at TEXT,
                            client_brand TEXT,
                            ping INTEGER,
                            ip TEXT
                        )
                        """);

                statement.executeUpdate("""
                        CREATE TABLE IF NOT EXISTS notes (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            player_uuid TEXT,
                            player_name TEXT,
                            staff_name TEXT,
                            note TEXT,
                            created_at TEXT
                        )
                        """);

            } catch (SQLException exception) {
                plugin.getLogger().severe("Ошибка создания таблиц SQLite: " + exception.getMessage());
            }
        }
    }

    public CompletableFuture<Integer> insertCheck(
            String playerUuid,
            String playerName,
            String staffUuid,
            String staffName,
            String checkType,
            String status,
            String clientBrand,
            int ping,
            String ip
    ) {
        return CompletableFuture.supplyAsync(() -> {
            synchronized (lock) {
                String sql = """
                        INSERT INTO checks
                        (player_uuid, player_name, staff_uuid, staff_name, check_type, status, started_at, client_brand, ping, ip)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;

                try (
                        Connection connection = getConnection();
                        PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)
                ) {
                    statement.setString(1, playerUuid);
                    statement.setString(2, playerName);
                    statement.setString(3, staffUuid);
                    statement.setString(4, staffName);
                    statement.setString(5, checkType);
                    statement.setString(6, status);
                    statement.setString(7, now());
                    statement.setString(8, clientBrand);
                    statement.setInt(9, ping);
                    statement.setString(10, ip);

                    statement.executeUpdate();

                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (keys.next()) {
                            return keys.getInt(1);
                        }
                    }
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка вставки проверки в SQLite: " + exception.getMessage());
                }

                return -1;
            }
        });
    }

    public CompletableFuture<Void> updateCheckStatus(int id, String status) {
        return CompletableFuture.runAsync(() -> {
            synchronized (lock) {
                String sql = "UPDATE checks SET status = ?, ended_at = ? WHERE id = ?";

                try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, status);
                    statement.setString(2, now());
                    statement.setInt(3, id);
                    statement.executeUpdate();
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка обновления статуса проверки: " + exception.getMessage());
                }
            }
        });
    }

    public CompletableFuture<List<String>> getHistoryByPlayer(String player) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> result = new ArrayList<>();

            synchronized (lock) {
                String sql = """
                        SELECT * FROM checks
                        WHERE lower(player_name) = lower(?) OR player_uuid = ?
                        ORDER BY id DESC
                        LIMIT 10
                        """;

                try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, player);
                    statement.setString(2, player);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            result.add(historyLine(resultSet));
                        }
                    }
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка получения истории игрока: " + exception.getMessage());
                }
            }

            return result;
        });
    }

    public CompletableFuture<List<String>> getHistoryByStaff(String staff) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> result = new ArrayList<>();

            synchronized (lock) {
                String sql = """
                        SELECT * FROM checks
                        WHERE lower(staff_name) = lower(?)
                        ORDER BY id DESC
                        LIMIT 10
                        """;

                try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, staff);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            result.add(historyLine(resultSet));
                        }
                    }
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка получения истории модератора: " + exception.getMessage());
                }
            }

            return result;
        });
    }

    public CompletableFuture<Void> insertNote(String playerUuid, String playerName, String staffName, String note) {
        return CompletableFuture.runAsync(() -> {
            synchronized (lock) {
                String sql = """
                        INSERT INTO notes
                        (player_uuid, player_name, staff_name, note, created_at)
                        VALUES (?, ?, ?, ?, ?)
                        """;

                try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, playerUuid == null ? "" : playerUuid);
                    statement.setString(2, playerName);
                    statement.setString(3, staffName);
                    statement.setString(4, note);
                    statement.setString(5, now());
                    statement.executeUpdate();
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка вставки заметки: " + exception.getMessage());
                }
            }
        });
    }

    public CompletableFuture<List<String>> getNotes(String player) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> result = new ArrayList<>();

            synchronized (lock) {
                String sql = """
                        SELECT * FROM notes
                        WHERE lower(player_name) = lower(?) OR player_uuid = ?
                        ORDER BY id DESC
                        LIMIT 10
                        """;

                try (Connection connection = getConnection(); PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, player);
                    statement.setString(2, player);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        while (resultSet.next()) {
                            result.add(noteLine(resultSet));
                        }
                    }
                } catch (SQLException exception) {
                    plugin.getLogger().severe("Ошибка получения заметок: " + exception.getMessage());
                }
            }

            return result;
        });
    }

    private String historyLine(ResultSet resultSet) throws SQLException {
        String line = plugin.getConfig().getString(
                "messages.history-line",
                "&8- &f%check% &7| &f%status% &7| &f%staff% &7| &f%started%"
        );

        String ended = resultSet.getString("ended_at");

        return line
                .replace("%id%", String.valueOf(resultSet.getInt("id")))
                .replace("%player%", resultSet.getString("player_name"))
                .replace("%staff%", resultSet.getString("staff_name"))
                .replace("%check%", resultSet.getString("check_type"))
                .replace("%status%", resultSet.getString("status"))
                .replace("%started%", resultSet.getString("started_at"))
                .replace("%ended%", ended == null ? "" : ended);
    }

    private String noteLine(ResultSet resultSet) throws SQLException {
        String line = plugin.getConfig().getString(
                "messages.notes-line",
                "&8- &f%staff%&7: &f%note% &8(%time%)"
        );

        return line
                .replace("%staff%", resultSet.getString("staff_name"))
                .replace("%note%", resultSet.getString("note"))
                .replace("%time%", resultSet.getString("created_at"));
    }
}