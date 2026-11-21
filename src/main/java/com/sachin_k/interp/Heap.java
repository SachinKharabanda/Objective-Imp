package com.sachin_k.interp;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.FieldDecl;
import com.sachin_k.error.RuntimeError;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** h: address to heap object, with a fresh-address counter. */
public final class Heap {
    private final Map<Integer, HeapObject> objects = new HashMap<>();
    private long nextAddress = 1;

    /** fresh(h): an address is never reused during this execution. */
    public AddressValue allocate(HeapObject object, SourcePos pos) {
        if (nextAddress > Integer.MAX_VALUE) {
            throw new RuntimeError("Heap address space exhausted", pos);
        }
        AddressValue address = new AddressValue((int) nextAddress++);
        objects.put(address.address(), Objects.requireNonNull(object));
        return address;
    }

    public AddressValue allocateList(SourcePos pos) {
        return allocate(new ListObject(List.of()), pos);
    }

    public AddressValue allocateSet(SourcePos pos) {
        return allocate(new SetObject(Set.of()), pos);
    }

    /** E-New-Object: allocate each field default in declaration order, then the instance. */
    public AddressValue allocateInstance(ClassDecl declaration) {
        Map<String, Value> fields = new LinkedHashMap<>();
        for (FieldDecl field : declaration.fields()) {
            Value defaultValue = switch (field.type().name()) {
                case "int" -> new IntValue(0);
                case "bool" -> new BoolValue(false);
                case "List" -> allocateList(field.pos());
                case "Set" -> allocateSet(field.pos());
                default -> throw new RuntimeError("No default for class-typed field '"
                        + field.name() + "'", field.pos());
            };
            fields.put(field.name(), defaultValue);
        }
        return allocate(new InstanceObject(declaration.name(), fields), declaration.pos());
    }

    public HeapObject read(AddressValue address, SourcePos pos) {
        HeapObject object = objects.get(address.address());
        if (object == null) throw new RuntimeError("Unknown heap address " + address.address(), pos);
        return object;
    }

    /** h[a <- o]: replace the object at a without changing the address. */
    public void replace(AddressValue address, HeapObject object, SourcePos pos) {
        if (!objects.containsKey(address.address())) {
            throw new RuntimeError("Unknown heap address " + address.address(), pos);
        }
        objects.put(address.address(), Objects.requireNonNull(object));
    }
}
