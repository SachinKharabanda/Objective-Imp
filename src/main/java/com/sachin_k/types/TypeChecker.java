package com.sachin_k.types;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.MethodDecl;
import com.sachin_k.ast.Param;
import com.sachin_k.ast.Program;
import com.sachin_k.ast.expr.*;
import com.sachin_k.ast.stmt.*;
import com.sachin_k.error.TypeError;
import java.util.List;

/** Checks CT; Gamma |- e : T and CT; Gamma |- s ok before execution. */
public final class TypeChecker {
    private static final Type INT = new IntType();
    private static final Type BOOL = new BoolType();
    private static final Type LIST = new ListType();
    private static final Type SET = new SetType();

    private ClassTable classes;
    private TypeEnv env;
    private String currentClass;
    private Type returnType;

    public void check(Program program) {
        // T-Program: build CT, check every method body, then check main.
        classes = new ClassTable(program.classes());
        for (ClassDecl declaration : program.classes()) {
            currentClass = declaration.name();
            for (MethodDecl method : declaration.methods()) {
                checkBody(method.params(), method.body(), classes.resolve(method.returnType()),
                        "Method '" + method.name() + "'");
            }
        }
        currentClass = null;
        for (Param parameter : program.mainParams()) {
            require(INT, classes.resolve(parameter.type()), parameter.pos(), "main parameter");
        }
        if (program.mainParams().isEmpty()) {
            throw new TypeError("main needs at least one int parameter", program.pos());
        }
        checkBody(program.mainParams(), program.mainBody(), INT, "main");
    }

    private void checkBody(List<Param> parameters, Block body, Type result, String name) {
        env = new TypeEnv();
        env.enterScope();
        returnType = result;
        for (Param parameter : parameters) {
            env.declare(parameter.name(), classes.resolve(parameter.type()), parameter.pos());
        }
        // T-Body: method and main statements use the parameter scope directly.
        checkStatements(body.statements());
        if (!returns(body.statements())) {
            throw new TypeError(name + " must return on every terminating path", body.pos());
        }
        env.leaveScope();
    }

    private void checkStatements(List<Stmt> statements) {
        // T-Seq-Empty, T-Seq-Cons: check each statement in order; declarations extend the context.
        for (Stmt statement : statements) checkStatement(statement);
    }

    private void checkBlock(Block block) {
        // T-Block: only a nested block introduces a new scope.
        env.enterScope();
        try { checkStatements(block.statements()); }
        finally { env.leaveScope(); }
    }

    private void checkStatement(Stmt statement) {
        switch (statement) {
            // T-Skip
            case Skip ignored -> { }
            // T-Decl
            case VarDecl declaration -> {
                Type declared = classes.resolve(declaration.type());
                require(declared, typeOf(declaration.initializer()), declaration.pos(),
                        "Initializer for '" + declaration.name() + "'");
                env.declare(declaration.name(), declared, declaration.pos());
            }
            // T-Assign
            case Assign assignment -> require(env.lookup(assignment.name(), assignment.pos()),
                    typeOf(assignment.value()), assignment.pos(),
                    "Assignment to '" + assignment.name() + "'");
            // T-Field-Assign
            case FieldAssign assignment -> require(fieldType(assignment.receiver(), assignment.field(),
                    assignment.pos()), typeOf(assignment.value()), assignment.pos(),
                    "Assignment to field '" + assignment.field() + "'");
            // T-Block
            case Block block -> checkBlock(block);
            // T-If
            case If conditional -> {
                require(BOOL, typeOf(conditional.condition()), conditional.condition().pos(), "if condition");
                checkBlock(conditional.thenBranch());
                checkBlock(conditional.elseBranch());
            }
            // T-While
            case While loop -> {
                require(BOOL, typeOf(loop.condition()), loop.condition().pos(), "while condition");
                checkBlock(loop.body());
            }
            // T-Return
            case Return returned -> require(returnType, typeOf(returned.value()), returned.pos(),
                    "return value");
            // T-Expr-Stmt
            case ExprStmt expression -> typeOf(expression.expression());
        }
    }

    private Type typeOf(Expr expression) {
        return switch (expression) {
            // T-Int
            case IntLit ignored -> INT;
            // T-Bool
            case BoolLit ignored -> BOOL;
            // T-Var
            case Var variable -> env.lookup(variable.name(), variable.pos());
            // T-This
            case This self -> {
                if (currentClass == null) throw new TypeError("this is only valid in a method", self.pos());
                yield new ClassType(currentClass);
            }
            // T-New-List
            case NewList ignored -> LIST;
            // T-New-Set
            case NewSet ignored -> SET;
            // T-New-Object
            case NewObject object -> {
                classes.get(object.className(), object.pos());
                yield new ClassType(object.className());
            }
            // T-Neg, T-Not
            case Unary unary -> switch (unary.operator()) {
                // T-Neg
                case "-" -> { require(INT, typeOf(unary.operand()), unary.pos(), "Unary - operand"); yield INT; }
                // T-Not
                case "!" -> { require(BOOL, typeOf(unary.operand()), unary.pos(), "Unary ! operand"); yield BOOL; }
                default -> throw new TypeError("Unknown unary operator '" + unary.operator() + "'", unary.pos());
            };
            // T-Add and the other binary operator rules (see binaryType)
            case Binary binary -> binaryType(binary);
            // T-Field
            case FieldAccess field -> fieldType(field.receiver(), field.field(), field.pos());
            // T-Call, T-List-Append, T-Set-Add and other built-in calls
            case MethodCall call -> callType(call);
        };
    }

    private Type binaryType(Binary binary) {
        Type left = typeOf(binary.left());
        Type right = typeOf(binary.right());
        return switch (binary.operator()) {
            // T-Add (and the other arithmetic operators)
            case "+", "-", "*", "/", "%" -> {
                require(INT, left, binary.left().pos(), "Left arithmetic operand");
                require(INT, right, binary.right().pos(), "Right arithmetic operand");
                yield INT;
            }
            // T-Compare
            case "<", ">", "<=", ">=" -> {
                require(INT, left, binary.left().pos(), "Left comparison operand");
                require(INT, right, binary.right().pos(), "Right comparison operand");
                yield BOOL;
            }
            // T-Logic
            case "&&", "||" -> {
                require(BOOL, left, binary.left().pos(), "Left logical operand");
                require(BOOL, right, binary.right().pos(), "Right logical operand");
                yield BOOL;
            }
            // T-Equality
            case "==", "!=" -> {
                if ((!left.equals(INT) && !left.equals(BOOL)) || !left.equals(right)) {
                    throw new TypeError("Equality requires two int values or two bool values", binary.pos());
                }
                yield BOOL;
            }
            default -> throw new TypeError("Unknown binary operator '" + binary.operator() + "'", binary.pos());
        };
    }

    private Type fieldType(Expr receiver, String field, SourcePos pos) {
        Type type = typeOf(receiver);
        if (!(type instanceof ClassType classType)) {
            throw new TypeError("Field access requires a class object, found " + type, pos);
        }
        Type fieldType = classes.get(classType.name(), pos).fields().get(field);
        if (fieldType == null) throw new TypeError("Unknown field '" + field + "'", pos);
        return fieldType;
    }

    private Type callType(MethodCall call) {
        Type receiver = typeOf(call.receiver());
        MethodSig signature;
        // T-Call
        if (receiver instanceof ClassType classType) {
            signature = classes.get(classType.name(), call.pos()).methods().get(call.name());
        // T-List-Append, T-List-Get, T-List-Size
        } else if (receiver.equals(LIST)) {
            signature = switch (call.name()) {
                case "append" -> new MethodSig(List.of(INT), LIST);
                case "get" -> new MethodSig(List.of(INT), INT);
                case "size" -> new MethodSig(List.of(), INT);
                default -> null;
            };
        // T-Set-Add, T-Set-Contains, T-Set-Size
        } else if (receiver.equals(SET)) {
            signature = switch (call.name()) {
                case "add" -> new MethodSig(List.of(INT), SET);
                case "contains" -> new MethodSig(List.of(INT), BOOL);
                case "size" -> new MethodSig(List.of(), INT);
                default -> null;
            };
        } else {
            throw new TypeError("Method call requires a class, List, or Set receiver, found "
                    + receiver, call.pos());
        }
        if (signature == null) throw new TypeError("Unknown method '" + call.name() + "' on "
                + receiver, call.pos());
        if (call.arguments().size() != signature.parameters().size()) {
            throw new TypeError("Method '" + call.name() + "' expects " + signature.parameters().size()
                    + " argument(s), found " + call.arguments().size(), call.pos());
        }
        for (int i = 0; i < call.arguments().size(); i++) {
            Expr argument = call.arguments().get(i);
            require(signature.parameters().get(i), typeOf(argument), argument.pos(),
                    "Argument " + (i + 1) + " of '" + call.name() + "'");
        }
        return signature.result();
    }

    private static void require(Type expected, Type actual, SourcePos pos, String context) {
        if (!expected.equals(actual)) {
            throw new TypeError(context + " requires " + expected + ", found " + actual, pos);
        }
    }

    private static boolean returns(List<Stmt> statements) {
        // T-Return-Path: a later guaranteed return makes the sequence return.
        for (Stmt statement : statements) {
            if (returns(statement)) return true;
        }
        return false;
    }

    private static boolean returns(Stmt statement) {
        return switch (statement) {
            case Return ignored -> true;
            case Block block -> returns(block.statements());
            case If conditional -> returns(conditional.thenBranch().statements())
                    && returns(conditional.elseBranch().statements());
            case Skip ignored -> false;
            case VarDecl ignored -> false;
            case Assign ignored -> false;
            case FieldAssign ignored -> false;
            case While ignored -> false;
            case ExprStmt ignored -> false;
        };
    }
}
