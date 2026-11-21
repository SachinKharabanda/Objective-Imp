package com.sachin_k.ast;

import com.sachin_k.SourcePos;
import java.util.List;

/** class C { fields; methods } */
public record ClassDecl(String name, List<FieldDecl> fields,
                        List<MethodDecl> methods, SourcePos pos) implements Node {
    public ClassDecl {
        fields = List.copyOf(fields);
        methods = List.copyOf(methods);
    }
}
