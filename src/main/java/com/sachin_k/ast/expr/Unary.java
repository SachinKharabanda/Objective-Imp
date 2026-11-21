package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** Unary operation (! and unary minus). */
public record Unary(String operator, Expr operand, SourcePos pos) implements Expr {
}
