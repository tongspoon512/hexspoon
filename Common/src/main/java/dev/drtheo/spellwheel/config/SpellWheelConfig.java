package dev.drtheo.spellwheel.config;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 法术轮盘配置数据。保持服务端安全：只包含基础类型与字符串映射，不引用任何客户端类。
 * 该对象由平台 AutoConfig 的 client 配置持有，并序列化到 config/hexspoon/client.json 的 spellWheel 节点。
 */
public final class SpellWheelConfig {
    public static final boolean COMPACT_DEFAULT = false;
    public static final boolean OPEN_LAST_DEFAULT = true;
    public static final boolean ITEM_HINTS_DEFAULT = true;
    public static final boolean PREFER_HASH_DEFAULT = true;
    public static final boolean ALLOW_EMPTY_DEFAULT = true;

    public static final DisplayMode DISPLAY_MODE_DEFAULT = DisplayMode.SQUARE;

    public static final float OUTER_RING_SPREAD_DEFAULT = 1.87f;
    public static final int OUTER_RING_SIZE_DEFAULT = 32;
    public static final float OUTER_RING_INNER_RADIUS_DEFAULT = 55f;
    public static final float OUTER_RING_OUTER_RADIUS_DEFAULT = 90f;

    public static final float INNER_RING_SPREAD_DEFAULT = -1.63f;
    public static final int INNER_RING_SIZE_DEFAULT = 24;
    public static final float INNER_RING_INNER_RADIUS_DEFAULT = 15f;
    public static final float INNER_RING_OUTER_RADIUS_DEFAULT = 50f;

    public boolean compact = COMPACT_DEFAULT;
    public boolean openLast = OPEN_LAST_DEFAULT;
    public boolean itemHints = ITEM_HINTS_DEFAULT;
    public boolean preferHash = PREFER_HASH_DEFAULT;
    public boolean allowEmpty = ALLOW_EMPTY_DEFAULT;
    public DisplayMode displayMode = DISPLAY_MODE_DEFAULT;

    public Ring outer = new Ring(
            OUTER_RING_SPREAD_DEFAULT, OUTER_RING_SIZE_DEFAULT,
            OUTER_RING_INNER_RADIUS_DEFAULT, OUTER_RING_OUTER_RADIUS_DEFAULT
    );
    public Ring inner = new Ring(
            INNER_RING_SPREAD_DEFAULT, INNER_RING_SIZE_DEFAULT,
            INNER_RING_INNER_RADIUS_DEFAULT, INNER_RING_OUTER_RADIUS_DEFAULT
    );

    /** 页面名称 -> 图标字符串。 */
    public Map<String, String> icons = new LinkedHashMap<>();
    /** 页面 iota hash（字符串形式的整数） -> 图标字符串。 */
    public Map<String, String> hashIcons = new LinkedHashMap<>();

    /** 旧版独立配置是否已经检查/迁移过。 */
    public boolean legacyMigrated = false;

    public void validate() {
        if (displayMode == null) {
            displayMode = DISPLAY_MODE_DEFAULT;
        }
        if (icons == null) {
            icons = new LinkedHashMap<>();
        }
        if (hashIcons == null) {
            hashIcons = new LinkedHashMap<>();
        }
        if (outer == null) {
            outer = new Ring(
                    OUTER_RING_SPREAD_DEFAULT, OUTER_RING_SIZE_DEFAULT,
                    OUTER_RING_INNER_RADIUS_DEFAULT, OUTER_RING_OUTER_RADIUS_DEFAULT
            );
        }
        if (inner == null) {
            inner = new Ring(
                    INNER_RING_SPREAD_DEFAULT, INNER_RING_SIZE_DEFAULT,
                    INNER_RING_INNER_RADIUS_DEFAULT, INNER_RING_OUTER_RADIUS_DEFAULT
            );
        }
        outer.validate(OUTER_RING_SPREAD_DEFAULT);
        inner.validate(INNER_RING_SPREAD_DEFAULT);
    }

    public boolean isDefault() {
        return compact == COMPACT_DEFAULT
                && openLast == OPEN_LAST_DEFAULT
                && itemHints == ITEM_HINTS_DEFAULT
                && preferHash == PREFER_HASH_DEFAULT
                && allowEmpty == ALLOW_EMPTY_DEFAULT
                && displayMode == DISPLAY_MODE_DEFAULT
                && outer.isDefault(
                        OUTER_RING_SPREAD_DEFAULT, OUTER_RING_SIZE_DEFAULT,
                        OUTER_RING_INNER_RADIUS_DEFAULT, OUTER_RING_OUTER_RADIUS_DEFAULT)
                && inner.isDefault(
                        INNER_RING_SPREAD_DEFAULT, INNER_RING_SIZE_DEFAULT,
                        INNER_RING_INNER_RADIUS_DEFAULT, INNER_RING_OUTER_RADIUS_DEFAULT)
                && icons.isEmpty()
                && hashIcons.isEmpty();
    }

    public enum DisplayMode {
        SQUARE, CIRCLE
    }

    public static final class Ring {
        public float spread;
        public int size;
        public float innerRadius;
        public float outerRadius;

        public Ring() {
        }

        public Ring(float spread, int size, float innerRadius, float outerRadius) {
            this.spread = spread;
            this.size = size;
            this.innerRadius = innerRadius;
            this.outerRadius = outerRadius;
        }

        void validate(float defaultSpread) {
            if (!Float.isFinite(spread)) {
                spread = defaultSpread;
            }
            size = Math.max(0, Math.min(256, size));
            if (!Float.isFinite(innerRadius)) {
                innerRadius = 0f;
            }
            if (!Float.isFinite(outerRadius)) {
                outerRadius = 0f;
            }
            innerRadius = Math.max(0f, Math.min(359f, innerRadius));
            outerRadius = Math.max(0f, Math.min(359f, outerRadius));
        }

        boolean isDefault(float defSpread, int defSize, float defInner, float defOuter) {
            return spread == defSpread
                    && size == defSize
                    && innerRadius == defInner
                    && outerRadius == defOuter;
        }
    }
}
