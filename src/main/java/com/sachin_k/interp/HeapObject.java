package com.sachin_k.interp;

/** Object stored on the heap. */
public sealed interface HeapObject permits InstanceObject, ListObject, SetObject {
}
