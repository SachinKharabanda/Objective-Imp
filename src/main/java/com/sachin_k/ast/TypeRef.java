package com.sachin_k.ast;

import com.sachin_k.SourcePos;

/** Syntactic type annotation: int, bool, List, Set or a class name. */
public record TypeRef(String name, SourcePos pos) implements Node {
}
