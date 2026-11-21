package com.sachin_k.types;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.FieldDecl;
import com.sachin_k.ast.MethodDecl;
import com.sachin_k.ast.Param;
import com.sachin_k.ast.TypeRef;
import com.sachin_k.error.TypeError;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** CT: class names, fields(C), and type(m,C). */
public final class ClassTable {
    private final Map<String, ClassInfo> classes = new HashMap<>();

    public ClassTable(List<ClassDecl> declarations) {
        // Collect names first so signatures can mention classes declared later.
        for (ClassDecl declaration : declarations) {
            if (classes.putIfAbsent(declaration.name(), new ClassInfo(Map.of(), Map.of())) != null) {
                throw new TypeError("Duplicate class '" + declaration.name() + "'", declaration.pos());
            }
        }
        for (ClassDecl declaration : declarations) {
            Map<String, Type> fields = new HashMap<>();
            Map<String, MethodSig> methods = new HashMap<>();
            for (FieldDecl field : declaration.fields()) {
                Type type = resolve(field.type());
                if (type instanceof ClassType) {
                    throw new TypeError("Class-typed field '" + field.name() + "' is not allowed", field.pos());
                }
                if (fields.putIfAbsent(field.name(), type) != null) {
                    throw new TypeError("Duplicate field '" + field.name() + "'", field.pos());
                }
            }
            for (MethodDecl method : declaration.methods()) {
                Type result = resolve(method.returnType());
                List<Type> parameters = new ArrayList<>();
                for (Param parameter : method.params()) {
                    parameters.add(resolve(parameter.type()));
                }
                if (methods.putIfAbsent(method.name(), new MethodSig(parameters, result)) != null) {
                    throw new TypeError("Duplicate method '" + method.name() + "'", method.pos());
                }
            }
            classes.put(declaration.name(), new ClassInfo(fields, methods));
        }
    }

    public boolean contains(String name) { return classes.containsKey(name); }

    public ClassInfo get(String name, SourcePos pos) {
        ClassInfo info = classes.get(name);
        if (info == null) throw new TypeError("Unknown class '" + name + "'", pos);
        return info;
    }

    public Type resolve(TypeRef ref) {
        return switch (ref.name()) {
            case "int" -> new IntType();
            case "bool" -> new BoolType();
            case "List" -> new ListType();
            case "Set" -> new SetType();
            default -> {
                get(ref.name(), ref.pos());
                yield new ClassType(ref.name());
            }
        };
    }
}
