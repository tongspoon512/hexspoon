package dev.hexspoon.fabric.cc;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.ladysnake.cca.api.v3.component.Component;

/**
 * 玩家理智值组件（Fabric CCA v8）：每个玩家单独保存，随玩家数据写入存档。
 */
public class CCSanity implements Component {
    private double sanity = 100.0;
    private boolean initialized = false;
    private boolean migrated = false;
    private long lockEndGameTime = 0L;

    public CCSanity(Player owner) {
    }

    public double getSanity() {
        return sanity;
    }

    public void setSanity(double sanity) {
        this.sanity = sanity;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public void setInitialized(boolean initialized) {
        this.initialized = initialized;
    }

    public boolean isMigrated() {
        return migrated;
    }

    public void setMigrated(boolean migrated) {
        this.migrated = migrated;
    }

    public long getLockEndGameTime() {
        return lockEndGameTime;
    }

    public void setLockEndGameTime(long lockEndGameTime) {
        this.lockEndGameTime = lockEndGameTime;
    }

    @Override
    public void readData(ValueInput input) {
        this.sanity = input.getDoubleOr("sanity", 100.0);
        this.initialized = input.getBooleanOr("initialized", false);
        this.migrated = input.getBooleanOr("migrated", false);
        this.lockEndGameTime = input.getLongOr("lockEndGameTime", 0L);
    }

    @Override
    public void writeData(ValueOutput output) {
        output.putDouble("sanity", this.sanity);
        output.putBoolean("initialized", this.initialized);
        output.putBoolean("migrated", this.migrated);
        output.putLong("lockEndGameTime", this.lockEndGameTime);
    }
}
