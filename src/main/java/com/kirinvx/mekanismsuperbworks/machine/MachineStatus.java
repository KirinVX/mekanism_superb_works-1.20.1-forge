package com.kirinvx.mekanismsuperbworks.machine;

public enum MachineStatus {
    IDLE,
    WORKING,
    NO_RECIPE,
    AMBIGUOUS_RECIPE,
    NOT_ENOUGH_INPUT,
    NOT_ENOUGH_ENERGY,
    NOT_ENOUGH_GAS,
    NOT_ENOUGH_OUTPUT_SPACE,
    INVALID_TOTAL_WEIGHT,
    DISABLED,
    NEED_MARKER
}
