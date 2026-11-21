package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import java.util.List;

/** { s } introduces a new scope */
public record Block(List<Stmt> statements, SourcePos pos) implements Stmt {
    public Block {
        statements = List.copyOf(statements);
    }
}
