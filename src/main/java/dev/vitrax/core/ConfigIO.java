package dev.vitrax.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Loads and saves {@link Config}. Booleans survive full round-trip under a
 * {@code b:} prefix, colours as {@code c:} R,G,B,A and numbers as {@code n:}.
 */
public final class ConfigIO {
    private ConfigIO() {}

    public static Config load(Path file) {
        Config config = new Config();
        if (!Files.isRegularFile(file)) return config;

        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            props.load(reader);
        } catch (IOException e) {
            return config;
        }

        for (String key : props.stringPropertyNames()) {
            String raw = props.getProperty(key, "");
            if (key.startsWith("b:")) {
                config.setBool(key.substring(2), Boolean.parseBoolean(raw));
            } else if (key.startsWith("n:")) {
                try {
                    config.setNum(key.substring(2), Double.parseDouble(raw));
                } catch (NumberFormatException ignored) {
                }
            } else if (key.startsWith("s:")) {
                config.setString(key.substring(2), raw);
            } else if (key.startsWith("c:")) {
                String[] parts = raw.split(",");
                if (parts.length == 4) {
                    try {
                        int r = Integer.parseInt(parts[0].trim());
                        int g = Integer.parseInt(parts[1].trim());
                        int b = Integer.parseInt(parts[2].trim());
                        int a = Integer.parseInt(parts[3].trim());
                        config.setColor(key.substring(2), ColorUtil.rgba(r, g, b, a));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return config;
    }

    public static void save(Path file, Config config) {
        Properties props = new Properties();
        for (Map.Entry<String, Boolean> e : config.booleans().entrySet()) {
            props.setProperty("b:" + e.getKey(), Boolean.toString(e.getValue()));
        }
        for (Map.Entry<String, Double> e : config.numbers().entrySet()) {
            props.setProperty("n:" + e.getKey(), Double.toString(e.getValue()));
        }
        for (Map.Entry<String, String> e : config.strings().entrySet()) {
            props.setProperty("s:" + e.getKey(), e.getValue());
        }
        for (Map.Entry<String, List<Integer>> e : config.colors().entrySet()) {
            List<Integer> c = e.getValue();
            props.setProperty("c:" + e.getKey(), c.get(0) + "," + c.get(1) + "," + c.get(2) + "," + c.get(3));
        }

        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                props.store(writer, "Vitrax settings - safe to edit by hand");
            }
        } catch (IOException ignored) {
        }
    }
}
