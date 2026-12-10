# RARS-VECT Scripting Language Grammar

This document specifies the lexical rules, EBNF grammar, expression syntax, and replay log format of the embedded scripting language implemented in `rars.simulator.ScriptEngine` and `rars.simulator.BreakpointCondition`.

---

## 1. Lexical Structure

- **Line-oriented**: Each non-empty line is a single statement. Leading and trailing whitespace is ignored.
- **Comments**: Lines whose first non-whitespace character is `#` are ignored. (Note: saved replay logs record command output as `# <text>` comment lines so that any saved log is directly replayable via `source`.)
- **Case sensitivity**:
  - Command names, aliases, `print` format specifiers, and `break` keywords (`if`, `count`) are **case-insensitive**.
  - Register names (`t0`, `$t0`, `pc`, `f0`, `vlenb`, etc.) are **case-insensitive**.
  - File paths, string literals, and assembly symbol labels are **case-sensitive**.
- **Integer literals**: Parsed via `rars.util.Binary.stringToInt` — supports signed decimal (`42`, `-1`), hexadecimal (`0x...`, `0X...`), and binary (`0b...`, `0B...`).
- **String literals**: `"..."` (used in `print` and optionally to quote file paths in `load` and `source`).

---

## 2. EBNF Grammar

```ebnf
script          = { line NEWLINE } [ line ] ;
line            = [ WS ] [ comment | command ] [ WS ] ;
comment         = "#" { ANY_CHAR } ;

command         = help_cmd
                | load_cmd
                | assemble_cmd
                | break_cmd
                | unbreak_cmd
                | clearbreaks_cmd
                | run_cmd
                | step_cmd
                | reset_cmd
                | reg_cmd
                | mem_cmd
                | print_cmd
                | source_cmd
                | ext_cmd ;

help_cmd        = "help" [ WS ident ] ;
load_cmd        = "load" WS file_arg ;
assemble_cmd    = "assemble" ;

break_cmd       = ( "break" | "b" ) WS target
                  [ WS "if" WS bool_expr ]
                  [ WS "count" WS int_lit ] ;
unbreak_cmd     = "unbreak" WS target ;
clearbreaks_cmd = "clearbreaks" ;

run_cmd         = ( "run" | "r" ) [ WS int_lit ] ;
step_cmd        = ( "step" | "s" ) [ WS int_lit ] ;
reset_cmd       = "reset" ;

reg_cmd         = "reg" [ WS ( "all" | reg_name ) ] ;
mem_cmd         = ( "mem" | "mem8" | "mem16" ) WS target [ WS int_lit ] ;

print_cmd       = ( "print" | "p" ) [ "/" fmt_spec ] WS ( string_lit | val_expr ) ;
fmt_spec        = "x" | "d" | "u" | "b" ;

source_cmd      = "source" WS file_arg ;
ext_cmd         = ident { WS arg_token } ;   (* custom commands via ScriptEngine.registerCommand *)
```

### Targets and File Arguments

```ebnf
target          = int_lit | label_ident | val_expr ;
file_arg        = string_lit | path_chars ;
reg_name        = [ "$" ] ident ;
```

Address resolution for `target` proceeds in order:
1. Integer literal (`0x...`, `0b...`, or decimal).
2. Global or local assembler symbol table lookup (`Globals.symbolTable`, `Globals.program`, or headless `Program`).
3. Value expression evaluation (`val_expr`).

---

## 3. Expression Grammar (`bool_expr` & `val_expr`)

Condition and value expressions are parsed by `BreakpointCondition`:

```ebnf
bool_expr       = or_expr ;
or_expr         = and_expr { "||" and_expr } ;
and_expr        = cmp_expr { "&&" cmp_expr } ;
cmp_expr        = "(" cmp_expr ")"
                | val_expr cmp_op val_expr ;
cmp_op          = "==" | "!=" | "<" | "<=" | ">" | ">="
                | "<u" | "<=u" | ">u" | ">=u" ;

val_expr        = "(" val_expr ")"
                | mem_deref
                | reg_name
                | label_ident
                | int_lit ;

mem_deref       = mem_kw "[" addr_expr "]"
                | "*(" addr_expr ")" ;
mem_kw          = "mem" | "mem32" | "mem8" | "mem8u" | "mem16" | "mem16u" ;

addr_expr       = val_atom { ( "+" | "-" ) val_atom } ;
val_atom        = "(" addr_expr ")"
                | reg_name
                | label_ident
                | int_lit ;
```

### Semantics Notes

- Signed comparisons (`<`, `<=`, `>`, `>=`) treat 32-bit values as signed two's-complement integers; unsigned comparisons (`<u`, `<=u`, `>u`, `>=u`) use unsigned 32-bit ordering.
- `mem[...]` and `mem32[...]` read a 32-bit word; `mem8[...]` / `mem16[...]` sign-extend 8-bit/16-bit loads; `mem8u[...]` / `mem16u[...]` zero-extend 8-bit/16-bit loads; `*(...)` is shorthand for 32-bit word read.
- `count N` in `break` requires `N >= 1` and breaks on every `N`-th matching hit.
- `step [N]` requires `N >= 1` (default `1`).
- `source` supports nested script files up to depth `16` and resolves relative paths against the directory of the enclosing script file.

---

## 4. Replay Log Format

Every executed command is appended verbatim to the replay log, and every line of its output is appended prefixed with `# `:

```text
load examples/rvv/vec_add.s
# Loaded /path/to/examples/rvv/vec_add.s
assemble
# Assembled /path/to/examples/rvv/vec_add.s (entry 0x00400000).
break loop count 1
# Breakpoint set at 0x00400020
run
# Stopped: BREAKPOINT at PC=0x00400020
print/d t0
# 6
```

Because `#` starts a comment line, any file saved with **Save Log...** (or `ScriptEngine.saveLog(File)`) can be re-executed directly with `source <file>` or from the CLI (`rars-vect script <file>`).

---

## 5. Extending the Language

Additional commands can be registered programmatically at startup or from plugins via:

```java
ScriptEngine.getInstance().registerCommand("mycmd", new ScriptEngine.ScriptCommand() {
    @Override public String getUsage() { return "mycmd <args>"; }
    @Override public String getDescription() { return "Short help text."; }
    @Override public void execute(String args, ScriptEngine.ScriptContext ctx) throws Exception {
        ...
    }
});
```
