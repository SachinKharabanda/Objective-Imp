package com.sachin_k.ast;

import com.sachin_k.SourcePos;

/** Typed instance field. */
public record FieldDecl(TypeRef type, String name, SourcePos pos) implements Node {
}
