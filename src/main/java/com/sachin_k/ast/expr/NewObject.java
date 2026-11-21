package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** new C() */
public record NewObject(String className, SourcePos pos) implements Expr {
}
