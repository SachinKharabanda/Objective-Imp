package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** while (e) s */
public record While(Expr condition, Block body, SourcePos pos) implements Stmt {
}
