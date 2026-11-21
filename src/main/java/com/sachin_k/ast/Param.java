package com.sachin_k.ast;

import com.sachin_k.SourcePos;

/** Typed method or main parameter. */
public record Param(TypeRef type, String name, SourcePos pos) implements Node {
}
