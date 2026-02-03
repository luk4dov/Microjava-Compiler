package rs.ac.bg.etf.pp1;

import java_cup.runtime.Symbol;

%%

%{
    private Symbol new_symbol(int type) {
        return new Symbol(type, yyline+1, yycolumn);
    }

    private Symbol new_symbol(int type, Object value) {
        return new Symbol(type, yyline+1, yycolumn, value);
    }
%}

%cup
%line
%column

%xstate COMMENT

DIGIT = [0-9]
LETTER = [a-zA-Z]
IDENT = {LETTER}({LETTER}|{DIGIT}|"_")*
NUMBER = {DIGIT}+
WHITESPACE = [ \b\t\r\n\f]+

%eofval{
    return new_symbol(sym.EOF);
%eofval}

%%


{WHITESPACE} { /* skip whitespace */ }

"program"    { return new_symbol(sym.PROGRAM); }
"read"       { return new_symbol(sym.READ); }
"print"      { return new_symbol(sym.PRINT); }
"new"        { return new_symbol(sym.NEW); }
"void"       { return new_symbol(sym.VOID); }
"true"       { return new_symbol(sym.BOOL_CONST, 1); }
"false"      { return new_symbol(sym.BOOL_CONST, 0); }
"const"      { return new_symbol(sym.CONST); }
"enum"       { return new_symbol(sym.ENUM); }
"length"     { return new_symbol(sym.LENGTH); }


"switch"     { return new_symbol(sym.SWITCH); }
"case"       { return new_symbol(sym.CASE); }
"if"         { return new_symbol(sym.IF); }
"else"       { return new_symbol(sym.ELSE); }
"break"      { return new_symbol(sym.BREAK); }
"continue"   { return new_symbol(sym.CONTINUE); }
"return"     { return new_symbol(sym.RETURN); }
"for"        { return new_symbol(sym.FOR); }


"++"         { return new_symbol(sym.INC);  }
"--"         { return new_symbol(sym.DEC);  }
"="          { return new_symbol(sym.ASSIGN); }
"+"          { return new_symbol(sym.PLUS); }
"-"          { return new_symbol(sym.MINUS); }
"*"          { return new_symbol(sym.MUL); }
"/"          { return new_symbol(sym.DIV); }
"%"          { return new_symbol(sym.MOD); }
"("          { return new_symbol(sym.LPAREN); }
")"          { return new_symbol(sym.RPAREN); }
"["          { return new_symbol(sym.LBRACKET); }
"]"          { return new_symbol(sym.RBRACKET); }
"."          { return new_symbol(sym.DOT); }
","          { return new_symbol(sym.COMMA); }
";"          { return new_symbol(sym.SEMICOLON); }
":"          { return new_symbol(sym.COLON); }


"&&"         { return new_symbol(sym.AND);  }
"||"         { return new_symbol(sym.OR);   }
"{"          { return new_symbol(sym.LBRACE); }
"}"          { return new_symbol(sym.RBRACE); }
"=="         { return new_symbol(sym.EQUAL); }
"!="         { return new_symbol(sym.NOTEQ); }
"<="         { return new_symbol(sym.LE); }
">="         { return new_symbol(sym.GE); }
"<"          { return new_symbol(sym.LT); }
">"          { return new_symbol(sym.GT); }
"?"          { return new_symbol(sym.QUESTION); }



"//"         { yybegin(COMMENT); }
<COMMENT> [^\r\n]*     { /* skip comment content */ }
<COMMENT> "\r\n"       { yybegin(YYINITIAL); }
<COMMENT> "\n"         { yybegin(YYINITIAL); }
<COMMENT> "\r"         { yybegin(YYINITIAL); }


"'"."'"      { return new_symbol(sym.CHAR_CONST, yytext().charAt(1)); }
{NUMBER}     { return new_symbol(sym.NUM_CONST, Integer.parseInt(yytext())); }
{IDENT}      { return new_symbol(sym.IDENT, yytext()); }


.          { System.err.println("Illegal character: " + yytext()); }
