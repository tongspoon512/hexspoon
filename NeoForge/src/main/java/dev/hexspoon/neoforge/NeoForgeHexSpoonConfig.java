package dev.hexspoon.neoforge;

import com.google.gson.GsonBuilder;
import dev.drtheo.spellwheel.config.SpellWheelConfig;
import dev.hexspoon.HexSpoon;
import dev.hexspoon.api.HexSpoonConfig;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import me.shedaniel.autoconfig.serializer.PartitioningSerializer;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

@Config(name = HexSpoon.MOD_ID)
@Config.Gui.Background("minecraft:textures/block/calcite.png")
@SuppressWarnings({"FieldMayBeFinal", "FieldCanBeLocal"})
public class NeoForgeHexSpoonConfig extends PartitioningSerializer.GlobalData {
    @ConfigEntry.Category("client")
    @ConfigEntry.Gui.TransitiveObject
    public final Client client = new Client();

    @ConfigEntry.Category("server")
    @ConfigEntry.Gui.TransitiveObject
    public final Server server = new Server();

    public static NeoForgeHexSpoonConfig setup() {
        var gson = new GsonBuilder().setPrettyPrinting().create();
        AutoConfig.register(NeoForgeHexSpoonConfig.class, PartitioningSerializer.wrap((cfg, clazz) ->
            new GsonConfigSerializer<>(cfg, clazz, gson)));
        var instance = AutoConfig.getConfigHolder(NeoForgeHexSpoonConfig.class).getConfig();

        HexSpoonConfig.INSTANCE.setClient(instance.client);
        HexSpoonConfig.INSTANCE.setServer(instance.server);
        HexSpoonConfig.maxEntityQueryRadius = instance.server.maxEntityQueryRadius;
        return instance;
    }

    @Config(name = "client")
    public static final class Client implements HexSpoonConfig.ClientAccess, ConfigData {
        @ConfigEntry.Gui.Tooltip
        private double gridSpacing = HexSpoonConfig.DEFAULT_GRID_SPACING;
        @ConfigEntry.Gui.Tooltip
        @ConfigEntry.BoundedDiscrete(min = 3, max = 20)
        private int patternAutocompleteCount = HexSpoonConfig.DEFAULT_PATTERN_AUTOCOMPLETE_COUNT;
        @ConfigEntry.Gui.Tooltip
        private boolean showPatternDocsInAutocomplete = HexSpoonConfig.DEFAULT_SHOW_PATTERN_DOCS_IN_AUTOCOMPLETE;

        @ConfigEntry.Gui.Excluded
        private SpellWheelConfig spellWheel = new SpellWheelConfig();

        @Override
        public void validatePostLoad() throws ValidationException {
            this.gridSpacing = Mth.clamp(this.gridSpacing, 0.5, 2.0);
            this.patternAutocompleteCount = Mth.clamp(this.patternAutocompleteCount, 3, 20);
            if (this.spellWheel == null) {
                this.spellWheel = new SpellWheelConfig();
            }
            this.spellWheel.validate();
        }

        @Override
        public SpellWheelConfig spellWheel() {
            return spellWheel;
        }

        @Override
        public void save() {
            AutoConfig.getConfigHolder(NeoForgeHexSpoonConfig.class).save();
        }

        @Override
        public double gridSpacing() {
            return gridSpacing;
        }

        @Override
        public void setGridSpacing(double spacing) {
            this.gridSpacing = Mth.clamp(spacing, 0.5, 2.0);
            AutoConfig.getConfigHolder(NeoForgeHexSpoonConfig.class).save();
        }

        @Override
        public int patternAutocompleteCount() {
            return patternAutocompleteCount;
        }

        @Override
        public boolean showPatternDocsInAutocomplete() {
            return showPatternDocsInAutocomplete;
        }
    }

    @Config(name = "server")
    public static final class Server implements HexSpoonConfig.ServerAccess, ConfigData {
        @ConfigEntry.Gui.Tooltip
        private int maxCassettes = HexSpoonConfig.DEFAULT_MAX_CASSETTES;

        @ConfigEntry.Gui.Tooltip
        private boolean personalMediaPool = HexSpoonConfig.DEFAULT_PERSONAL_MEDIA_POOL;
        @ConfigEntry.Gui.Tooltip
        private int personalMediaMax = HexSpoonConfig.DEFAULT_PERSONAL_MEDIA_MAX;
        @ConfigEntry.Gui.Tooltip
        private int personalMediaRegenStep = HexSpoonConfig.DEFAULT_PERSONAL_MEDIA_REGEN_STEP;
        @ConfigEntry.Gui.Tooltip
        private int personalMediaRegenInterval = HexSpoonConfig.DEFAULT_PERSONAL_MEDIA_REGEN_INTERVAL;
        @ConfigEntry.Gui.Tooltip
        private boolean personalMediaAfterEnlightened = HexSpoonConfig.DEFAULT_PERSONAL_MEDIA_AFTER_ENLIGHTENED;
        @ConfigEntry.Gui.Tooltip
        private boolean enablesMindEnvActions = HexSpoonConfig.DEFAULT_ENABLES_MIND_ENV_ACTIONS;
        @ConfigEntry.Gui.Tooltip
        private boolean bypassesSilencedEnvRestrictions = HexSpoonConfig.DEFAULT_BYPASSES_SILENCED_ENV_RESTRICTIONS;
        @ConfigEntry.Gui.Tooltip
        private boolean showDelayedSpellErrors = HexSpoonConfig.DEFAULT_SHOW_DELAYED_SPELL_ERRORS;

        @ConfigEntry.BoundedDiscrete(min = HexSpoonConfig.MIN_MAX_MATRIX_SIZE, max = HexSpoonConfig.MAX_MAX_MATRIX_SIZE)
        @ConfigEntry.Gui.Tooltip
        private int maxMatrixSize = HexSpoonConfig.DEFAULT_MAX_MATRIX_SIZE;
        @ConfigEntry.BoundedDiscrete(min = HexSpoonConfig.MIN_MAX_STRING_LENGTH, max = HexSpoonConfig.MAX_MAX_STRING_LENGTH)
        @ConfigEntry.Gui.Tooltip
        private int maxStringLength = HexSpoonConfig.DEFAULT_MAX_STRING_LENGTH;
        @ConfigEntry.Gui.Tooltip
        private double setBlockStringCost = HexSpoonConfig.DEFAULT_SET_BLOCK_STRING_COST;
        @ConfigEntry.Gui.Tooltip
        private double nameCost = HexSpoonConfig.DEFAULT_NAME_COST;

        @ConfigEntry.BoundedDiscrete(min = 0, max = 4)
        @ConfigEntry.Gui.Tooltip
        private int hexParsePermissionLevel = HexSpoonConfig.DEFAULT_HEX_PARSE_PERMISSION_LEVEL;
        @ConfigEntry.BoundedDiscrete(min = 0, max = 4)
        @ConfigEntry.Gui.Tooltip
        private int hexParseSharePermissionLevel = HexSpoonConfig.DEFAULT_HEX_PARSE_SHARE_PERMISSION_LEVEL;

        @ConfigEntry.Gui.Tooltip
        private double maxEntityQueryRadius = HexSpoonConfig.DEFAULT_MAX_ENTITY_QUERY_RADIUS;

        @ConfigEntry.Gui.Tooltip
        private List<String> idleTransfigurationWhitelist = List.of();
        @ConfigEntry.Gui.Tooltip
        private List<String> idleTransfigurationBlacklist =
            new ArrayList<>(HexSpoonConfig.DEFAULT_IDLE_TRANSFIGURATION_BLACKLIST);

        @Override
        public void validatePostLoad() throws ValidationException {
            this.maxCassettes = Math.max(0, maxCassettes);
            this.personalMediaMax = Math.max(0, personalMediaMax);
            this.personalMediaRegenStep = Math.max(0, personalMediaRegenStep);
            this.personalMediaRegenInterval = Math.max(1, personalMediaRegenInterval);
            this.maxMatrixSize = Mth.clamp(this.maxMatrixSize,
                HexSpoonConfig.MIN_MAX_MATRIX_SIZE, HexSpoonConfig.MAX_MAX_MATRIX_SIZE);
            this.maxStringLength = Mth.clamp(this.maxStringLength,
                HexSpoonConfig.MIN_MAX_STRING_LENGTH, HexSpoonConfig.MAX_MAX_STRING_LENGTH);
            this.setBlockStringCost = Math.max(0, setBlockStringCost);
            this.nameCost = Math.max(0, nameCost);
            this.hexParsePermissionLevel = Mth.clamp(this.hexParsePermissionLevel, 0, 4);
            this.hexParseSharePermissionLevel = Mth.clamp(this.hexParseSharePermissionLevel, 0, 4);
            if (!Double.isFinite(this.maxEntityQueryRadius)) {
                this.maxEntityQueryRadius = HexSpoonConfig.DEFAULT_MAX_ENTITY_QUERY_RADIUS;
            }
            this.maxEntityQueryRadius = Math.max(1.0, this.maxEntityQueryRadius);
            // 同步到 Common 侧供法术读取
            HexSpoonConfig.maxEntityQueryRadius = this.maxEntityQueryRadius;
        }

        @Override
        public int maxCassettes() {
            return maxCassettes;
        }

        @Override
        public boolean personalMediaPool() {
            return personalMediaPool;
        }

        @Override
        public int personalMediaMax() {
            return personalMediaMax;
        }

        @Override
        public int personalMediaRegenStep() {
            return personalMediaRegenStep;
        }

        @Override
        public int personalMediaRegenInterval() {
            return personalMediaRegenInterval;
        }

        @Override
        public boolean personalMediaAfterEnlightened() {
            return personalMediaAfterEnlightened;
        }

        @Override
        public boolean enablesMindEnvActions() {
            return enablesMindEnvActions;
        }

        @Override
        public boolean bypassesSilencedEnvRestrictions() {
            return bypassesSilencedEnvRestrictions;
        }

        @Override
        public boolean showDelayedSpellErrors() {
            return showDelayedSpellErrors;
        }

        @Override
        public int maxMatrixSize() {
            return maxMatrixSize;
        }

        @Override
        public int maxStringLength() {
            return maxStringLength;
        }

        @Override
        public double setBlockStringCost() {
            return setBlockStringCost;
        }

        @Override
        public double nameCost() {
            return nameCost;
        }

        @Override
        public int hexParsePermissionLevel() {
            return hexParsePermissionLevel;
        }

        @Override
        public int hexParseSharePermissionLevel() {
            return hexParseSharePermissionLevel;
        }

        @Override
        public List<String> idleTransfigurationWhitelist() {
            return idleTransfigurationWhitelist;
        }

        @Override
        public List<String> idleTransfigurationBlacklist() {
            return idleTransfigurationBlacklist;
        }
    }
}
