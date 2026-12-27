package pi6.f1xal.ru.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.ChatColor;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ColorUtil {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");

    private ColorUtil() {
    }

    public static String legacy(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        Matcher matcher = HEX_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder();

        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder legacy = new StringBuilder("§x");

            for (char c : hex.toCharArray()) {
                legacy.append('§').append(c);
            }

            matcher.appendReplacement(sb, Matcher.quoteReplacement(legacy.toString()));
        }

        matcher.appendTail(sb);

        return ChatColor.translateAlternateColorCodes('&', sb.toString());
    }

    public static Component color(String input) {
        return LegacyComponentSerializer.legacySection().deserialize(legacy(input));
    }

    public static List<Component> color(List<String> input) {
        List<Component> list = new ArrayList<>();

        for (String line : input) {
            list.add(color(line));
        }

        return list;
    }

    public static String strip(String input) {
        return ChatColor.stripColor(legacy(input));
    }
}