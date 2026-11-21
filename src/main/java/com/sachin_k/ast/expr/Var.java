package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** Variable reference. */
public record Var(String name, SourcePos pos) implements Expr {
}
