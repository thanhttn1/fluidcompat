package me.thanhtnt2.fluidcompat.compat.flowingfluids;

final class CleanupBudget {

    private int chunksLeft;
    private int blockEntitiesLeft;
    private int chunksTaken;
    private int blockEntitiesVisited;

    CleanupBudget(int maxChunks, int maxBlockEntities, int slowdown) {
        int divisor = Math.max(1, slowdown);
        this.chunksLeft = Math.max(1, maxChunks / divisor);
        this.blockEntitiesLeft = Math.max(1, maxBlockEntities / divisor);
    }

    boolean mayTakeChunk() {
        return chunksTaken == 0 || (chunksLeft > 0 && blockEntitiesLeft > 0);
    }

    void tookChunk(int blockEntities) {
        chunksTaken++;
        chunksLeft--;
        blockEntitiesVisited += blockEntities;
        blockEntitiesLeft -= blockEntities;
    }

    int chunksTaken() {
        return chunksTaken;
    }

    int blockEntitiesVisited() {
        return blockEntitiesVisited;
    }
}
