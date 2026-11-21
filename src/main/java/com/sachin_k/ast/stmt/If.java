package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.expr.Expr;

/** if (e) s else s */
public record If(Expr condition, Block thenBranch, Block elseBranch,
                 SourcePos pos) implements Stmt {
}
