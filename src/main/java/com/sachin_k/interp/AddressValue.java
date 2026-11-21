package com.sachin_k.interp;

/** Runtime value AddressValue. */
public record AddressValue(int address) implements Value {
    public AddressValue {
        if (address <= 0) throw new IllegalArgumentException("Heap addresses must be positive");
    }
}
