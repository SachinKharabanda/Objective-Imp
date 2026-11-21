package com.sachin_k.types;

/** Field and method signatures of one class. */
public record ClassInfo(java.util.Map<String, Type> fields,
                        java.util.Map<String, MethodSig> methods) {
    public ClassInfo {
        fields = java.util.Map.copyOf(fields);
        methods = java.util.Map.copyOf(methods);
    }
}
