package com.sachin_k.types;

import com.sachin_k.SourcePos;
import com.sachin_k.error.TypeError;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Gamma: maps variables to types, with nested scopes. */
public final class TypeEnv {
    private final Deque<Map<String, Type>> scopes = new ArrayDeque<>();

    public void enterScope() { scopes.push(new HashMap<>()); }

    public void leaveScope() { scopes.pop(); }

    public void declare(String name, Type type, SourcePos pos) {
        Map<String, Type> current = scopes.getFirst();
        if (current.putIfAbsent(name, type) != null) {
            throw new TypeError("Duplicate variable '" + name + "' in this scope", pos);
        }
    }

    public Type lookup(String name, SourcePos pos) {
        for (Map<String, Type> scope : scopes) {
            Type type = scope.get(name);
            if (type != null) return type;
        }
        throw new TypeError("Unknown variable '" + name + "'", pos);
    }
}
