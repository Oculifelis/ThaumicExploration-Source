package com.thaumaturgicexploration.boots;

/** Per-player, unsaved state of the boots: time in the air, the slam in progress, time spent moving. */
public final class BootState {
    int airTicks;
    int smashTicks;
    boolean smashing;
    int runTicks;
    /** Ticks in a row without movement; the server gets no movement on some ticks of a steady run. */
    int stillTicks;
    /** Where the player was last tick, so movement can be measured the same way on both sides. */
    double lastX = Double.NaN;
    double lastY;
    double lastZ;

    void reset() {
        airTicks = 0;
        smashTicks = 0;
        smashing = false;
    }
}
