package com.sachin_k.types;

/** Static type ClassType. */
public record ClassType(String name) implements Type {
    @Override public String toString() { return name; }
}
