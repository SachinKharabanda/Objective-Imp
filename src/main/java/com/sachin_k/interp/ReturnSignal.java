package com.sachin_k.interp;

import java.util.Objects;

/** q = normal | ret(v) in the statement big-step judgment. */
public sealed interface ReturnSignal permits ReturnSignal.Normal, ReturnSignal.Returned {
    record Normal() implements ReturnSignal { }

    record Returned(Value value) implements ReturnSignal {
        public Returned { Objects.requireNonNull(value); }
    }
}
