package dev.drtheo.spellwheel.client.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.drtheo.spellwheel.SpellWheel;
import dev.drtheo.spellwheel.config.SpellWheelConfig;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * 将上游独立的 hex-spell-wheel 配置一次性迁移到 HexSpoon 的 client.json spellWheel 节点。
 * 旧文件保持原样，不覆盖用户已有的新配置。
 */
public final class SpellWheelConfigMigration {

    private static final String JSON_FILENAME = "hex-spell-wheel.v1.2.json";
    private static final String OLD_PROPERTIES_FILENAME = "hex-spell-wheel.properties";
    private static final String OLD_ICONS_FILENAME = "hex-spell-wheel.txt";

    private SpellWheelConfigMigration() {
    }

    public static boolean migrate(SpellWheelConfig config, Path configDir) {
        if (config == null || configDir == null) return false;
        if (config.legacyMigrated) return false;

        config.validate();

        if (!config.isDefault()) {
            config.legacyMigrated = true;
            return true;
        }

        try {
            Path jsonPath = configDir.resolve(JSON_FILENAME);
            boolean migrated = false;

            if (Files.exists(jsonPath)) {
                migrated = migrateJson(config, jsonPath);
            }

            if (!migrated) {
                Path propertiesPath = configDir.resolve(OLD_PROPERTIES_FILENAME);
                Path iconsPath = configDir.resolve(OLD_ICONS_FILENAME);
                if (Files.exists(propertiesPath) && Files.exists(iconsPath)) {
                    migrated = migrateProperties(config, propertiesPath, iconsPath);
                }
            }
        } catch (Exception e) {
            SpellWheel.LOGGER.warn("Failed to migrate legacy spell wheel config", e);
        }

        config.legacyMigrated = true;
        config.validate();
        return true;
    }

    private static boolean migrateJson(SpellWheelConfig config, Path path) throws Exception {
        JsonElement rootElement = JsonParser.parseString(Files.readString(path));
        if (!rootElement.isJsonObject()) return false;
        JsonObject root = rootElement.getAsJsonObject();

        if (root.has("compact")) config.compact = root.get("compact").getAsBoolean();
        if (root.has("open_last")) config.openLast = root.get("open_last").getAsBoolean();
        if (root.has("item_hints")) config.itemHints = root.get("item_hints").getAsBoolean();
        if (root.has("prefer_hash")) config.preferHash = root.get("prefer_hash").getAsBoolean();
        if (root.has("allow_empty")) config.allowEmpty = root.get("allow_empty").getAsBoolean();
        if (root.has("display_mode")) {
            try {
                config.displayMode = SpellWheelConfig.DisplayMode.valueOf(
                        root.get("display_mode").getAsString().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
            }
        }

        if (root.has("outer") && root.get("outer").isJsonObject()) {
            readRing(root.getAsJsonObject("outer"), config.outer);
        }
        if (root.has("inner") && root.get("inner").isJsonObject()) {
            readRing(root.getAsJsonObject("inner"), config.inner);
        }

        if (root.has("icons") && root.get("icons").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("icons").entrySet()) {
                String icon = readIconValue(entry.getValue());
                if (icon != null) {
                    config.icons.put(entry.getKey(), icon);
                }
            }
        }

        if (root.has("hash_icons")) {
            JsonElement hashElement = root.get("hash_icons");
            if (hashElement.isJsonArray()) {
                JsonArray array = hashElement.getAsJsonArray();
                for (JsonElement entry : array) {
                    if (!entry.isJsonObject()) continue;
                    JsonObject obj = entry.getAsJsonObject();
                    if (!obj.has("key") || !obj.has("value")) continue;
                    String key = obj.get("key").getAsString();
                    String icon = readIconValue(obj.get("value"));
                    if (icon != null) {
                        config.hashIcons.put(key, icon);
                    }
                }
            } else if (hashElement.isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : hashElement.getAsJsonObject().entrySet()) {
                    String icon = readIconValue(entry.getValue());
                    if (icon != null) {
                        config.hashIcons.put(entry.getKey(), icon);
                    }
                }
            }
        }

        return true;
    }

    private static void readRing(JsonObject ringObj, SpellWheelConfig.Ring ring) {
        if (ringObj.has("spread")) ring.spread = ringObj.get("spread").getAsFloat();
        if (ringObj.has("size")) ring.size = ringObj.get("size").getAsInt();
        if (ringObj.has("inner_radius")) ring.innerRadius = ringObj.get("inner_radius").getAsFloat();
        if (ringObj.has("outer_radius")) ring.outerRadius = ringObj.get("outer_radius").getAsFloat();
    }

    private static String readIconValue(JsonElement element) {
        if (element == null || element.isJsonNull()) return null;

        if (element.isJsonPrimitive()) {
            return element.getAsString();
        }

        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            if (!obj.has("type")) return null;

            String type = obj.get("type").getAsString();
            if ("item".equals(type) && obj.has("id")) {
                return "item:" + obj.get("id").getAsString();
            }
            if ("sprite".equals(type) && obj.has("path")) {
                return "sprite:" + obj.get("path").getAsString();
            }
        }

        return null;
    }

    private static boolean migrateProperties(SpellWheelConfig config, Path propertiesPath, Path iconsPath) throws Exception {
        Properties properties = new Properties();
        try (InputStream stream = Files.newInputStream(propertiesPath)) {
            properties.load(stream);
        }

        config.compact = getBool(properties, "compact", SpellWheelConfig.COMPACT_DEFAULT);
        config.openLast = getBool(properties, "open_last", SpellWheelConfig.OPEN_LAST_DEFAULT);

        config.outer.spread = getFloat(properties, "outerRingSpread", SpellWheelConfig.OUTER_RING_SPREAD_DEFAULT);
        config.outer.size = getInt(properties, "outerRingSize", SpellWheelConfig.OUTER_RING_SIZE_DEFAULT);
        config.outer.innerRadius = SpellWheelConfig.OUTER_RING_INNER_RADIUS_DEFAULT;
        config.outer.outerRadius = SpellWheelConfig.OUTER_RING_OUTER_RADIUS_DEFAULT;

        config.inner.spread = getFloat(properties, "innerRingSpread", SpellWheelConfig.INNER_RING_SPREAD_DEFAULT);
        config.inner.size = getInt(properties, "innerRingSize", SpellWheelConfig.INNER_RING_SIZE_DEFAULT);
        config.inner.innerRadius = SpellWheelConfig.INNER_RING_INNER_RADIUS_DEFAULT;
        config.inner.outerRadius = SpellWheelConfig.INNER_RING_OUTER_RADIUS_DEFAULT;

        List<String> lines = Files.readAllLines(iconsPath);
        String previous = null;
        for (String line : lines) {
            if (previous != null) {
                config.icons.put(previous, "item:" + line.trim());
                previous = null;
            } else {
                previous = line.trim();
            }
        }

        return true;
    }

    private static boolean getBool(Properties properties, String key, boolean def) {
        String value = properties.getProperty(key);
        return value == null ? def : Boolean.parseBoolean(value);
    }

    private static int getInt(Properties properties, String key, int def) {
        String value = properties.getProperty(key);
        if (value == null) return def;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static float getFloat(Properties properties, String key, float def) {
        String value = properties.getProperty(key);
        if (value == null) return def;
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
