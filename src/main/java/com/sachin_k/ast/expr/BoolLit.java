package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** Boolean literal. */
public record BoolLit(boolean value, SourcePos pos) implements Expr {
}
