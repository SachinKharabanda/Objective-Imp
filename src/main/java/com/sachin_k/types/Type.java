package com.sachin_k.types;

/** Static type: int, bool, List, Set or a class type. */
public sealed interface Type permits IntType, BoolType, ListType, SetType, ClassType {
}
