package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** new List() */
public record NewList(SourcePos pos) implements Expr {
}
