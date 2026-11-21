package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** Binary operation (arithmetic, comparison, logical). */
public record Binary(String operator, Expr left, Expr right, SourcePos pos) implements Expr {
}
