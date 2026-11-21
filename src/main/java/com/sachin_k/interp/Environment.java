package com.sachin_k.interp;

import com.sachin_k.SourcePos;
import com.sachin_k.error.RuntimeError;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** rho: stack of scopes mapping variables to values. */
public final class Environment {
    private final Deque<Map<String, Value>> scopes = new ArrayDeque<>();

    /** S-Block: nested blocks push a fresh scope, then pop it on exit. */
    public void enterScope() { scopes.push(new HashMap<>()); }

    public void leaveScope() { scopes.pop(); }

    public void declare(String name, Value value, SourcePos pos) {
        Map<String, Value> current = scopes.getFirst();
        if (current.putIfAbsent(name, Objects.requireNonNull(value)) != null) {
            throw new RuntimeError("Duplicate variable '" + name + "' in this scope", pos);
        }
    }

    /** rho(x): search from the innermost scope outwards. */
    public Value lookup(String name, SourcePos pos) {
        for (Map<String, Value> scope : scopes) {
            Value value = scope.get(name);
            if (value != null) return value;
        }
        throw new RuntimeError("Unknown variable '" + name + "'", pos);
    }

    /** rho[x <- v]: update the nearest existing binding. */
    public void assign(String name, Value value, SourcePos pos) {
        for (Map<String, Value> scope : scopes) {
            if (scope.containsKey(name)) {
                scope.put(name, Objects.requireNonNull(value));
                return;
            }
        }
        throw new RuntimeError("Unknown variable '" + name + "'", pos);
    }
}
