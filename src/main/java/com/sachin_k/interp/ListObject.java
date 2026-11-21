package com.sachin_k.interp;

import java.util.ArrayList;
import java.util.List;

/** Immutable snapshot of an ordered int-element list. */
public record ListObject(List<Long> elements) implements HeapObject {
    public ListObject { elements = List.copyOf(elements); }

    public ListObject withAppended(long value) {
        List<Long> updated = new ArrayList<>(elements);
        updated.add(value);
        return new ListObject(updated);
    }
}
