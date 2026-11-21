package com.sachin_k.error;

import com.sachin_k.SourcePos;
import java.util.Objects;

/** Base class for all O-IMP errors (carries source position). */
public class OimpException extends RuntimeException {
    private final SourcePos pos;

    public OimpException(String message, SourcePos pos) {
        super(message + " at line " + Objects.requireNonNull(pos).line()
                + ", column " + pos.column());
        this.pos = pos;
    }

    public SourcePos pos() {
        return pos;
    }
}
