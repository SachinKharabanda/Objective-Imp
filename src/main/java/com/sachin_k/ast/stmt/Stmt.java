package com.sachin_k.ast.stmt;

import com.sachin_k.ast.Node;

/** Statement node (executes, producing a new environment and heap). */
public sealed interface Stmt extends Node permits Skip, VarDecl, Assign,
        FieldAssign, Block, If, While, Return, ExprStmt {
}
