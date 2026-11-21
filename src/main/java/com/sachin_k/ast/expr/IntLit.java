package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** Integer literal. */
public record IntLit(long value, SourcePos pos) implements Expr {
}
