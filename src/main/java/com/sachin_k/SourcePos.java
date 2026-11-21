package com.sachin_k;

/** A 1-based line and column in an O-IMP source file. */
public record SourcePos(int line, int column) {
    public SourcePos {
        if (line < 1 || column < 1) {
            throw new IllegalArgumentException("Source line and column must be at least 1");
        }
    }
}
