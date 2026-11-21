package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** new Set() */
public record NewSet(SourcePos pos) implements Expr {
}
