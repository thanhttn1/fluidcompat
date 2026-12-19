package me.thanhtnt2.fluidcompat.compat.adastra;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AdAstraPumpAccessTest {

    private static final Object BLANK = new Object();

    static final class FakeTank {
        long amount;
        long limit;

        FakeTank(long amount, long limit) {
            this.amount = amount;
            this.limit = limit;
        }

        public long getAmount(int slot) {
            return slot == 0 ? amount : -1L;
        }

        public long getLimit(int slot, Object resource) {
            return slot == 0 && resource == BLANK ? limit : -1L;
        }
    }

    static final class FakePump {
        private final FakeTank fluid;

        FakePump(FakeTank fluid) {
            this.fluid = fluid;
        }
    }

    @Test
    void readsTankRoomViaVarHandleAndExactMethodHandles() throws Exception {
        AdAstraPumpAccess access = new AdAstraPumpAccess(FakePump.class, BLANK);
        FakeTank tank = new FakeTank(250L, 10_000L);
        FakePump pump = new FakePump(tank);

        assertEquals(9_750L, access.roomOf(pump));

        tank.amount = 10_000L;
        assertEquals(0L, access.roomOf(pump));

        tank.amount = 12_000L;
        assertEquals(0L, access.roomOf(pump));

        assertEquals(Long.MAX_VALUE, access.roomOf(new FakePump(null)));
    }
}
