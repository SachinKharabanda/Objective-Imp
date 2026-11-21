package com.sachin_k.interp;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Immutable snapshot of a class instance. Field order follows its declaration. */
public record InstanceObject(String className, Map<String, Value> fields) implements HeapObject {
    public InstanceObject {
        Objects.requireNonNull(className);
        fields = Collections.unmodifiableMap(new LinkedHashMap<>(fields));
    }

    public InstanceObject withField(String name, Value value) {
        if (!fields.containsKey(name)) throw new IllegalArgumentException("Unknown field: " + name);
        Map<String, Value> updated = new LinkedHashMap<>(fields);
        updated.put(name, Objects.requireNonNull(value));
        return new InstanceObject(className, updated);
    }
}
