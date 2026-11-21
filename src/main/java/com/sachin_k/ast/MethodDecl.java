package com.sachin_k.ast;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.stmt.Block;
import java.util.List;

/** Method with parameters, return type and body. */
public record MethodDecl(TypeRef returnType, String name, List<Param> params,
                         Block body, SourcePos pos) implements Node {
    public MethodDecl {
        params = List.copyOf(params);
    }
}
