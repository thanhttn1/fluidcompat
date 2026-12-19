package me.thanhtnt2.fluidcompat.compat.flowingfluids.patches;

import net.minecraft.world.level.block.Block;

final class InteractionShortcut {

    private InteractionShortcut() {
    }

    static boolean neighbourOnlyChangedItsLevel(Block thisLiquid, Block neighbourBefore, Block neighbourNow) {
        return thisLiquid == neighbourBefore && thisLiquid == neighbourNow;
    }

    static boolean placementOnlyChangedTheLevel(Block oldBlock, Block newBlock) {
        return oldBlock == newBlock;
    }
}
