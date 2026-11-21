package com.sachin_k.types;

/** Static type BoolType. */
public record BoolType() implements Type {
    @Override public String toString() { return "bool"; }
}
