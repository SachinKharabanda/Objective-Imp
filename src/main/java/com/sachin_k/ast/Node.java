package com.sachin_k.ast;

import com.sachin_k.SourcePos;

/** Root of every AST node. */
public interface Node {
    SourcePos pos();
}
