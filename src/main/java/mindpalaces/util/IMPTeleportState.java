package mindpalaces.util;

public interface IMPTeleportState {

    enum TPState { IDLE, PREPARE, READY }

    // IDLE -> PREPARE
    void mp$setDimensionToTPTo(int originalDimension);

    // Status
    boolean mp$isPreparing();

    // PREPARE -> READY
    void mp$setReady();

    // Trick the anti cheat
    void mp$setGoodPosition(double posX, double posY, double posZ);
}
