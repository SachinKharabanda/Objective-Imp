package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** x = e; */
public record Assign(String name, Expr value, SourcePos pos) implements Stmt {
}
