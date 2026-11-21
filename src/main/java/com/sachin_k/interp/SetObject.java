package com.sachin_k.interp;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Immutable snapshot of an int-element set. */
public record SetObject(Set<Long> elements) implements HeapObject {
    public SetObject { elements = Collections.unmodifiableSet(new LinkedHashSet<>(elements)); }

    public SetObject withAdded(long value) {
        Set<Long> updated = new LinkedHashSet<>(elements);
        updated.add(value);
        return new SetObject(updated);
    }
}
