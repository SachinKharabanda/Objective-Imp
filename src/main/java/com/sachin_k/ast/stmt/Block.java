package com.sachin_k.ast.stmt;

import com.sachin_k.SourcePos;
import java.util.List;

/**
 * A braced list of statements in source order. A nested block introduces a new scope (S-Block);
 * the body block of a method or of main shares its parameter scope instead.
 */
public record Block(List<Stmt> statements, SourcePos pos) implements Stmt {
    public Block {
        statements = List.copyOf(statements);
    }
}
