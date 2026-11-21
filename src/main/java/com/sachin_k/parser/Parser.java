package com.sachin_k.parser;

import com.sachin_k.SourcePos;
import com.sachin_k.ast.ClassDecl;
import com.sachin_k.ast.FieldDecl;
import com.sachin_k.ast.MethodDecl;
import com.sachin_k.ast.Param;
import com.sachin_k.ast.Program;
import com.sachin_k.ast.TypeRef;
import com.sachin_k.ast.expr.Binary;
import com.sachin_k.ast.expr.BoolLit;
import com.sachin_k.ast.expr.Expr;
import com.sachin_k.ast.expr.FieldAccess;
import com.sachin_k.ast.expr.IntLit;
import com.sachin_k.ast.expr.MethodCall;
import com.sachin_k.ast.expr.NewList;
import com.sachin_k.ast.expr.NewObject;
import com.sachin_k.ast.expr.NewSet;
import com.sachin_k.ast.expr.This;
import com.sachin_k.ast.expr.Unary;
import com.sachin_k.ast.expr.Var;
import com.sachin_k.ast.stmt.Assign;
import com.sachin_k.ast.stmt.Block;
import com.sachin_k.ast.stmt.ExprStmt;
import com.sachin_k.ast.stmt.FieldAssign;
import com.sachin_k.ast.stmt.If;
import com.sachin_k.ast.stmt.Return;
import com.sachin_k.ast.stmt.Skip;
import com.sachin_k.ast.stmt.Stmt;
import com.sachin_k.ast.stmt.VarDecl;
import com.sachin_k.ast.stmt.While;
import com.sachin_k.error.ParseError;
import com.sachin_k.lexer.Token;
import com.sachin_k.lexer.TokenType;
import java.util.ArrayList;
import java.util.List;

/** Recursive-descent parser with precedence climbing; produces the AST. */
public class Parser {
    private final List<Token> tokens;
    private int index;

    public Parser(List<Token> tokens) {
        this.tokens = List.copyOf(tokens);
        if (this.tokens.isEmpty() || this.tokens.getLast().type() != TokenType.EOF) {
            throw new IllegalArgumentException("Token list must end with EOF");
        }
    }

    public Program parseProgram() {
        SourcePos start = peek().pos();
        List<ClassDecl> classes = new ArrayList<>();
        while (check(TokenType.CLASS)) {
            classes.add(parseClass());
        }
        consume(TokenType.MAIN, "Expected main after class declarations");
        consume(TokenType.LEFT_PAREN, "Expected '(' after main");
        if (check(TokenType.RIGHT_PAREN)) {
            throw error("main needs at least one int parameter");
        }
        List<Param> mainParams = new ArrayList<>();
        do {
            Token type = consume(TokenType.INT, "main parameters must have type int");
            Token name = consume(TokenType.IDENTIFIER, "Expected parameter name");
            mainParams.add(new Param(new TypeRef(type.text(), type.pos()), name.text(), type.pos()));
        } while (match(TokenType.COMMA));
        consume(TokenType.RIGHT_PAREN, "Expected ')' after main parameters");
        Block mainBody = parseBlock();
        consume(TokenType.EOF, "Expected end of file after main");
        return new Program(classes, mainParams, mainBody, start);
    }

    private ClassDecl parseClass() {
        Token start = consume(TokenType.CLASS, "Expected class");
        Token name = consume(TokenType.IDENTIFIER, "Expected class name");
        consume(TokenType.LEFT_BRACE, "Expected '{' after class name");
        List<FieldDecl> fields = new ArrayList<>();
        List<MethodDecl> methods = new ArrayList<>();
        boolean seenMethod = false;
        while (!check(TokenType.RIGHT_BRACE) && !atEnd()) {
            TypeRef type = parseType();
            Token member = consume(TokenType.IDENTIFIER, "Expected field or method name");
            if (match(TokenType.SEMICOLON)) {
                if (seenMethod) {
                    throw new ParseError("Fields must appear before methods", type.pos());
                }
                fields.add(new FieldDecl(type, member.text(), type.pos()));
            } else if (match(TokenType.LEFT_PAREN)) {
                seenMethod = true;
                List<Param> params = parseParams();
                consume(TokenType.RIGHT_PAREN, "Expected ')' after parameters");
                methods.add(new MethodDecl(type, member.text(), params, parseBlock(), type.pos()));
            } else {
                throw error("Expected ';' for a field or '(' for a method");
            }
        }
        consume(TokenType.RIGHT_BRACE, "Expected '}' after class members");
        return new ClassDecl(name.text(), fields, methods, start.pos());
    }

    private List<Param> parseParams() {
        List<Param> params = new ArrayList<>();
        if (!check(TokenType.RIGHT_PAREN)) {
            do {
                TypeRef type = parseType();
                Token name = consume(TokenType.IDENTIFIER, "Expected parameter name");
                params.add(new Param(type, name.text(), type.pos()));
            } while (match(TokenType.COMMA));
        }
        return params;
    }

    private TypeRef parseType() {
        if (isType(peek().type())) {
            Token token = advance();
            return new TypeRef(token.text(), token.pos());
        }
        throw error("Expected type name");
    }

    private static boolean isType(TokenType type) {
        return type == TokenType.INT || type == TokenType.BOOL
                || type == TokenType.LIST || type == TokenType.SET
                || type == TokenType.IDENTIFIER;
    }

    private Block parseBlock() {
        Token start = consume(TokenType.LEFT_BRACE, "Expected '{' to start block");
        List<Stmt> statements = new ArrayList<>();
        while (!check(TokenType.RIGHT_BRACE) && !atEnd()) {
            statements.add(parseStatement());
        }
        consume(TokenType.RIGHT_BRACE, "Expected '}' to close block");
        return new Block(statements, start.pos());
    }

    private Stmt parseStatement() {
        if (check(TokenType.LEFT_BRACE)) {
            return parseBlock();
        }
        if (match(TokenType.SKIP)) {
            Token start = previous();
            consume(TokenType.SEMICOLON, "Expected ';' after skip");
            return new Skip(start.pos());
        }
        if (match(TokenType.IF)) {
            Token start = previous();
            consume(TokenType.LEFT_PAREN, "Expected '(' after if");
            Expr condition = parseExpression();
            consume(TokenType.RIGHT_PAREN, "Expected ')' after if condition");
            Block thenBranch = parseBlock();
            consume(TokenType.ELSE, "Expected else after if block");
            return new If(condition, thenBranch, parseBlock(), start.pos());
        }
        if (match(TokenType.WHILE)) {
            Token start = previous();
            consume(TokenType.LEFT_PAREN, "Expected '(' after while");
            Expr condition = parseExpression();
            consume(TokenType.RIGHT_PAREN, "Expected ')' after while condition");
            return new While(condition, parseBlock(), start.pos());
        }
        if (match(TokenType.RETURN)) {
            Token start = previous();
            Expr value = parseExpression();
            consume(TokenType.SEMICOLON, "Expected ';' after return value");
            return new Return(value, start.pos());
        }
        if (startsDeclaration()) {
            TypeRef type = parseType();
            Token name = consume(TokenType.IDENTIFIER, "Expected variable name");
            consume(TokenType.ASSIGN, "Expected '=' and an initializer");
            Expr initializer = parseExpression();
            consume(TokenType.SEMICOLON, "Expected ';' after declaration");
            return new VarDecl(type, name.text(), initializer, type.pos());
        }

        SourcePos start = peek().pos();
        Expr expression = parseExpression();
        if (match(TokenType.ASSIGN)) {
            if (!(expression instanceof Var) && !(expression instanceof FieldAccess)) {
                throw new ParseError("Assignment target must be a variable or field", previous().pos());
            }
            Expr value = parseExpression();
            consume(TokenType.SEMICOLON, "Expected ';' after assignment");
            if (expression instanceof Var variable) {
                return new Assign(variable.name(), value, start);
            }
            FieldAccess field = (FieldAccess) expression;
            return new FieldAssign(field.receiver(), field.field(), value, start);
        }
        consume(TokenType.SEMICOLON, "Expected ';' after expression");
        return new ExprStmt(expression, start);
    }

    private boolean startsDeclaration() {
        TokenType first = peek().type();
        return first == TokenType.INT || first == TokenType.BOOL
                || first == TokenType.LIST || first == TokenType.SET
                || first == TokenType.IDENTIFIER && peekNext().type() == TokenType.IDENTIFIER;
    }

    private Expr parseExpression() {
        return parseBinary(1);
    }

    private Expr parseBinary(int minPrecedence) {
        Expr left = parseUnary();
        boolean sawRelational = false;
        while (precedence(peek().type()) >= minPrecedence) {
            Token operator = peek();
            int level = precedence(operator.type());
            if (level == 4 && sawRelational) {
                throw new ParseError("Relational operators cannot be chained without parentheses",
                        operator.pos());
            }
            advance();
            Expr right = parseBinary(level + 1);
            left = new Binary(operator.text(), left, right, operator.pos());
            if (level == 4) {
                sawRelational = true;
            }
        }
        return left;
    }

    private static int precedence(TokenType type) {
        return switch (type) {
            case OR_OR -> 1;
            case AND_AND -> 2;
            case EQUAL_EQUAL, BANG_EQUAL -> 3;
            case LESS, LESS_EQUAL, GREATER, GREATER_EQUAL -> 4;
            case PLUS, MINUS -> 5;
            case STAR, SLASH, PERCENT -> 6;
            default -> 0;
        };
    }

    private Expr parseUnary() {
        if (match(TokenType.BANG, TokenType.MINUS)) {
            Token operator = previous();
            return new Unary(operator.text(), parseUnary(), operator.pos());
        }
        return parsePostfix();
    }

    private Expr parsePostfix() {
        Expr receiver = parsePrimary();
        while (match(TokenType.DOT)) {
            Token name = consume(TokenType.IDENTIFIER, "Expected field or method name after '.'");
            if (match(TokenType.LEFT_PAREN)) {
                List<Expr> arguments = new ArrayList<>();
                if (!check(TokenType.RIGHT_PAREN)) {
                    do {
                        arguments.add(parseExpression());
                    } while (match(TokenType.COMMA));
                }
                consume(TokenType.RIGHT_PAREN, "Expected ')' after arguments");
                receiver = new MethodCall(receiver, name.text(), arguments, name.pos());
            } else {
                receiver = new FieldAccess(receiver, name.text(), name.pos());
            }
        }
        return receiver;
    }

    private Expr parsePrimary() {
        if (match(TokenType.INTEGER)) {
            Token token = previous();
            return new IntLit(Long.parseLong(token.text()), token.pos());
        }
        if (match(TokenType.TRUE, TokenType.FALSE)) {
            Token token = previous();
            return new BoolLit(token.type() == TokenType.TRUE, token.pos());
        }
        if (match(TokenType.IDENTIFIER)) {
            Token token = previous();
            return new Var(token.text(), token.pos());
        }
        if (match(TokenType.THIS)) {
            return new This(previous().pos());
        }
        if (match(TokenType.NEW)) {
            Token start = previous();
            Token type = peek();
            if (!match(TokenType.IDENTIFIER, TokenType.LIST, TokenType.SET)) {
                throw error("Expected class, List, or Set after new");
            }
            consume(TokenType.LEFT_PAREN, "Expected '(' after new type");
            consume(TokenType.RIGHT_PAREN, "Expected ')' after new type");
            return switch (type.type()) {
                case LIST -> new NewList(start.pos());
                case SET -> new NewSet(start.pos());
                default -> new NewObject(type.text(), start.pos());
            };
        }
        if (match(TokenType.LEFT_PAREN)) {
            Expr inner = parseExpression();
            consume(TokenType.RIGHT_PAREN, "Expected ')' after expression");
            return inner;
        }
        throw error("Expected expression");
    }

    private Token peek() {
        return tokens.get(index);
    }

    private Token peekNext() {
        return tokens.get(Math.min(index + 1, tokens.size() - 1));
    }

    private Token previous() {
        return tokens.get(index - 1);
    }

    private boolean check(TokenType type) {
        return peek().type() == type;
    }

    private boolean atEnd() {
        return check(TokenType.EOF);
    }

    private Token advance() {
        Token token = peek();
        if (!atEnd()) {
            index++;
        }
        return token;
    }

    private boolean match(TokenType... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }
        return false;
    }

    private Token consume(TokenType type, String message) {
        if (check(type)) {
            return advance();
        }
        throw error(message);
    }

    private ParseError error(String message) {
        return new ParseError(message, peek().pos());
    }
}
