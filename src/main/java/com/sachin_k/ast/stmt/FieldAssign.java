package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** e.f = e; */
public record FieldAssign(Expr receiver, String field, Expr value,
                          SourcePos pos) implements Stmt {
}
