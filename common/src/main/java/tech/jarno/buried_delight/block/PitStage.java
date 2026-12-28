package tech.jarno.buried_delight.block;

import net.minecraft.util.StringRepresentable;

public enum PitStage implements StringRepresentable {
    /** Unlit stones. May already hold ingredients if a pit was dug up too early. */
    COLD("cold"),
    /** Lit stones, ready for ingredients. */
    HOT("hot"),
    /** Ingredients under a layer of leaves, waiting for soil. */
    WRAPPED("wrapped"),
    COOKING("cooking"),
    READY("ready"),
    BURNT("burnt"),
    /** Dug up, with servings to take. */
    SERVED("served");

    private final String name;

    PitStage(String name) {
        this.name = name;
    }

    public boolean isBuried() {
        return this == COOKING || this == READY || this == BURNT;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
