package com.kirinvx.mekanismsuperbworks.machine;

/** Underlying operating direction. Precision is an independent flag on dismantling. */
public enum MachineMode {
    DISMANTLE(0),
    ASSEMBLE(1);

    private final int id;

    MachineMode(int id) {
        this.id = id;
    }

    public int id() {
        return id;
    }

    public static MachineMode byId(int id) {
        return id == ASSEMBLE.id ? ASSEMBLE : DISMANTLE;
    }
}
