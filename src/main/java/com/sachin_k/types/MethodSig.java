package com.sachin_k.types;

/** Parameter types and return type of a method. */
public record MethodSig(java.util.List<Type> parameters, Type result) {
    public MethodSig { parameters = java.util.List.copyOf(parameters); }
}
