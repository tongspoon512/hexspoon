package dev.hexspoon.fabric.cc;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.ladysnake.cca.api.v3.component.Component;

import java.util.UUID;

/**
 * 玩家物流网络绑定（Fabric CCA v8）：保存调频得到的物流网络 UUID 与上次使用的收件地址。
 */
public class CCLogisticsBinding implements Component {
    private String networkId = "";
    private String lastAddress = "";

    public CCLogisticsBinding(Player owner) {
    }

    public UUID getNetworkId() {
        if (networkId == null || networkId.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(networkId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void setNetworkId(UUID id) {
        this.networkId = id == null ? "" : id.toString();
    }

    public String getLastAddress() {
        return lastAddress == null ? "" : lastAddress;
    }

    public void setLastAddress(String address) {
        this.lastAddress = address == null ? "" : address;
    }

    @Override
    public void readData(ValueInput input) {
        this.networkId = input.getStringOr("networkId", "");
        this.lastAddress = input.getStringOr("lastAddress", "");
    }

    @Override
    public void writeData(ValueOutput output) {
        output.putString("networkId", this.networkId == null ? "" : this.networkId);
        output.putString("lastAddress", this.lastAddress == null ? "" : this.lastAddress);
    }
}
