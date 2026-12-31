package pub.pigeon.yggdyy.hexcreating.blocks;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Boss 展示模型方块：用 part 属性在同一个隐藏方块上切换躯干 / 三只眼 / 六条触手的模型，
 * 供 {@code Display.BlockDisplay} 组合出可分件动画的外观。
 */
public class OverThinkingCoreBlock extends Block {
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public enum Part implements StringRepresentable {
        BODY("body"),
        EYE_0("eye_0"),
        EYE_1("eye_1"),
        EYE_2("eye_2"),
        TENTACLE_0("tentacle_0"),
        TENTACLE_1("tentacle_1"),
        TENTACLE_2("tentacle_2"),
        TENTACLE_3("tentacle_3"),
        TENTACLE_4("tentacle_4"),
        TENTACLE_5("tentacle_5");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public OverThinkingCoreBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, Part.BODY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }
}
