package me.thanhtnt2.fluidcompat.compat.mekanism;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MekanismPlenisherBridgeTest {

    @Test
    void chargesOnlyMissingLevelsWhenReplacingThinLayer() {
        assertEquals(1000, MekanismPlenisherBridge.chargeAmountForPlacement(1000, 0));
        assertEquals(1000, MekanismPlenisherBridge.chargeAmountForPlacement(1000, -1));
        for (int held = 1; held <= 7; held++) {
            assertEquals((8 - held) * 125, MekanismPlenisherBridge.chargeAmountForPlacement(1000, held));
        }
        assertEquals(125, MekanismPlenisherBridge.chargeAmountForPlacement(1000, 99));
        assertEquals(0, MekanismPlenisherBridge.chargeAmountForPlacement(0, 4));
    }
}
