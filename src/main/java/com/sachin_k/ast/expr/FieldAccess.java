package com.sachin_k.ast.expr;

import com.sachin_k.SourcePos;

/** e.f */
public record FieldAccess(Expr receiver, String field, SourcePos pos) implements Expr {
}
