package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** return e; */
public record Return(Expr value, SourcePos pos) implements Stmt {
}
