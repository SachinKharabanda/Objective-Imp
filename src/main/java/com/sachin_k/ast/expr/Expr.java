package com.sachin_k.ast.expr;

import com.sachin_k.ast.Node;

/** Expression node (evaluates to a value, may change the heap). */
public sealed interface Expr extends Node permits IntLit, BoolLit, Var, This,
        Binary, Unary, FieldAccess, MethodCall, NewObject, NewList, NewSet {
}
