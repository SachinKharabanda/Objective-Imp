package com.sachin_k.interp;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.Program;
import com.sachin_k.error.RuntimeError;
import com.sachin_k.lexer.Lexer;
import com.sachin_k.parser.Parser;
import com.sachin_k.types.TypeChecker;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuntimeModelTest {
    private static final SourcePos POS = new SourcePos(1, 1);

    private static ClassDecl checkedClass(String fields) {
        Program program = new Parser(new Lexer("class C { " + fields
                + " } main(int x) { return x; }").tokenize()).parseProgram();
        new TypeChecker().check(program);
        return program.classes().getFirst();
    }

    @Test
    void valuesKeepAddressesSeparateFromIntegers() {
        Value number = new IntValue(1);
        Value address = new AddressValue(1);
        assertNotEquals(number, address);
        assertInstanceOf(IntValue.class, number);
        assertInstanceOf(AddressValue.class, address);
        assertThrows(IllegalArgumentException.class, () -> new AddressValue(0));
    }

    @Test
    void nestedScopesShadowAndAssignmentUpdatesNearestBinding() {
        Environment env = new Environment();
        env.enterScope();
        env.declare("x", new IntValue(1), POS);
        env.enterScope();
        env.assign("x", new IntValue(2), POS);
        assertEquals(new IntValue(2), env.lookup("x", POS));
        env.declare("x", new BoolValue(true), POS);
        env.assign("x", new BoolValue(false), POS);
        assertEquals(new BoolValue(false), env.lookup("x", POS));
        env.leaveScope();
        assertEquals(new IntValue(2), env.lookup("x", POS));
        assertThrows(RuntimeError.class, () -> env.assign("missing", new IntValue(0), POS));
        assertThrows(RuntimeError.class, () -> env.declare("x", new IntValue(3), POS));
    }

    @Test
    void collectionAllocationsUseFreshAddressesAndImmutableSnapshots() {
        Heap heap = new Heap();
        AddressValue list = heap.allocateList(POS);
        AddressValue set = heap.allocateSet(POS);
        AddressValue anotherList = heap.allocateList(POS);
        assertEquals(1, list.address());
        assertEquals(2, set.address());
        assertEquals(3, anotherList.address());
        ListObject original = assertInstanceOf(ListObject.class, heap.read(list, POS));
        heap.replace(list, original.withAppended(7), POS);
        assertEquals(List.of(), original.elements());
        assertEquals(List.of(7L), ((ListObject) heap.read(list, POS)).elements());
        assertEquals(List.of(), ((ListObject) heap.read(anotherList, POS)).elements());
        assertThrows(UnsupportedOperationException.class, () -> original.elements().add(8L));

        SetObject empty = assertInstanceOf(SetObject.class, heap.read(set, POS));
        heap.replace(set, empty.withAdded(7).withAdded(7), POS);
        assertEquals(Set.of(7L), ((SetObject) heap.read(set, POS)).elements());
        assertEquals(Set.of(), empty.elements());
    }

    @Test
    void instanceDefaultsAllocateCollectionsInFieldOrderPerObject() {
        ClassDecl declaration = checkedClass("int count; List first; bool active; "
                + "List second; Set seen;");
        Heap heap = new Heap();
        AddressValue firstAddress = heap.allocateInstance(declaration);
        InstanceObject first = assertInstanceOf(InstanceObject.class, heap.read(firstAddress, POS));
        assertEquals(4, firstAddress.address());
        assertEquals("C", first.className());
        assertEquals(new IntValue(0), first.fields().get("count"));
        assertEquals(new BoolValue(false), first.fields().get("active"));
        assertEquals(List.of("count", "first", "active", "second", "seen"),
                List.copyOf(first.fields().keySet()));
        AddressValue firstList = (AddressValue) first.fields().get("first");
        AddressValue secondList = (AddressValue) first.fields().get("second");
        AddressValue firstSet = (AddressValue) first.fields().get("seen");
        assertEquals(List.of(1, 2, 3), List.of(firstList.address(), secondList.address(),
                firstSet.address()));
        assertEquals(List.of(), ((ListObject) heap.read(firstList, POS)).elements());
        assertEquals(Set.of(), ((SetObject) heap.read(firstSet, POS)).elements());

        AddressValue secondAddress = heap.allocateInstance(declaration);
        InstanceObject second = (InstanceObject) heap.read(secondAddress, POS);
        assertEquals(8, secondAddress.address());
        assertNotEquals(first.fields().get("first"), second.fields().get("first"));
        assertNotEquals(first.fields().get("second"), second.fields().get("second"));
        assertNotEquals(first.fields().get("seen"), second.fields().get("seen"));
    }

    @Test
    void aliasesObserveReplacementAtOneAddress() {
        Heap heap = new Heap();
        AddressValue address = heap.allocateInstance(checkedClass("int count;"));
        Environment env = new Environment();
        env.enterScope();
        env.declare("a", address, POS);
        env.declare("b", env.lookup("a", POS), POS);

        InstanceObject before = (InstanceObject) heap.read((AddressValue) env.lookup("a", POS), POS);
        heap.replace(address, before.withField("count", new IntValue(9)), POS);
        InstanceObject viaB = (InstanceObject) heap.read((AddressValue) env.lookup("b", POS), POS);
        assertEquals(new IntValue(9), viaB.fields().get("count"));
        assertEquals(new IntValue(0), before.fields().get("count"));
        assertEquals(address, env.lookup("b", POS));
        assertThrows(UnsupportedOperationException.class,
                () -> viaB.fields().put("count", new IntValue(10)));
    }

    @Test
    void invalidHeapAddressesReportSourcePosition() {
        Heap heap = new Heap();
        AddressValue absent = new AddressValue(12);
        RuntimeError read = assertThrows(RuntimeError.class, () -> heap.read(absent, POS));
        assertEquals(POS, read.pos());
        assertTrue(read.getMessage().contains("Unknown heap address"));
        assertThrows(RuntimeError.class,
                () -> heap.replace(absent, new InstanceObject("C", Map.of()), POS));
    }
}
