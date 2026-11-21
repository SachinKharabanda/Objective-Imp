package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** The this keyword. */
public record This(SourcePos pos) implements Expr {
}
