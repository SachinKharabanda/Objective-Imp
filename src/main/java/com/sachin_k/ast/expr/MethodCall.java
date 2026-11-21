package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;
import java.util.List;

/** e.m(e1,...,ek) */
public record MethodCall(Expr receiver, String name, List<Expr> arguments,
                         SourcePos pos) implements Expr {
    public MethodCall {
        arguments = List.copyOf(arguments);
    }
}
