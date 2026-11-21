package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** Expression used as a statement. */
public record ExprStmt(Expr expression, SourcePos pos) implements Stmt {
}
