package com.sachin_k.interp;

/** Runtime value: int, bool or heap address. */
public sealed interface Value permits IntValue, BoolValue, AddressValue {
}
