package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.TypeRef;
import com.sachin_k.ast.expr.Expr;

/** T x = e; */
public record VarDecl(TypeRef type, String name, Expr initializer,
                      SourcePos pos) implements Stmt {
}
