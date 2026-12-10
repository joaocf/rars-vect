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
- **Integer literals**:
  - **Signed decimal**: `-?[0-9]+` (strictly 32-bit signed range `-2147483648` to `2147483647`).
  - **Unsigned decimal**: `[0-9]+[uU]` (32-bit unsigned range `0` to `4294967295`; triggers unsigned comparison in `<`, `<=`, `>`, `>=` and unsigned formatting in `print`).
  - **Hexadecimal**: `0x[0-9a-fA-F]+` / `0X...` (32-bit, or 64-bit IEEE-754 in `setreg`/`setmem64`/`print /f64`/`/fx64`).
  - **Binary**: `0b[01]+` / `0B...`.
- **Floating-point literals (IEEE-754)**:
  - Single-precision (`binary32`): `[0-9]+\.[0-9]+[fF]?` (e.g. `1.5`, `-2.5f`, `1.0e-2`) or `f32bits(<float>)` / `fbits(<float>)`.
  - Double-precision (`binary64`): `[0-9]+\.[0-9]+[dD]` or 9–16 hex digit `0x...` in `setreg`/`setmem64`/`print /f64`/`/fx64`.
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
                | breaks_cmd
                | breakhits_cmd
                | resetbreaks_cmd
                | run_cmd
                | step_cmd
                | reset_cmd
                | reg_cmd
                | mem_cmd
                | stack_cmd
                | bt_cmd
                | frame_cmd
                | print_cmd
                | source_cmd
                | set_cmd
                | unset_cmd
                | setreg_cmd
                | setmem_cmd
                | caps_cmd
                | cap_cmd
                | if_block
                | while_block
                | foreach_block
                | breakloop_cmd
                | continue_cmd
                | ext_cmd ;

help_cmd        = "help" [ WS ident ] ;
load_cmd        = "load" WS file_arg ;
assemble_cmd    = "assemble" ;

break_cmd       = ( "break" | "b" ) WS target
                  [ WS "if" WS bool_expr ]
                  [ WS "count" WS int_lit ] ;
unbreak_cmd     = "unbreak" WS target ;
clearbreaks_cmd = "clearbreaks" ;
breaks_cmd      = ( "breaks" | "listbreaks" ) [ WS target ] ;
breakhits_cmd   = "breakhits" WS target [ WS "reset" ] ;
resetbreaks_cmd = "resetbreaks" ;

run_cmd         = ( "run" | "r" ) [ WS int_lit ] ;
step_cmd        = ( "step" | "s" ) [ WS int_lit ] ;
reset_cmd       = "reset" ;

reg_cmd         = "reg" [ WS ( "all" | reg_name ) ] ;
mem_cmd         = ( "mem" | "mem8" | "mem16" ) WS target [ WS int_lit ] ;
stack_cmd       = "stack" [ WS int_lit ] ;
bt_cmd          = "bt" | "backtrace" ;
frame_cmd       = "frame" [ WS int_lit ] ;

print_cmd       = ( "print" | "p" ) [ "/" fmt_spec ] WS ( string_lit | val_expr ) ;
fmt_spec        = "x" | "d" | "u" | "b" | "f" | "f32" | "fx" | "fx32" | "f64" | "fx64" ;

source_cmd      = "source" WS file_arg ;
set_cmd         = "set" WS var_name ( WS "=" WS | WS ) ( string_lit | val_expr ) ;
unset_cmd       = "unset" WS var_name ;
setreg_cmd      = "setreg" WS reg_name WS ( val_expr | fp_lit ) ;
setmem_cmd      = ( "setmem" | "setmem64" ) WS target WS ( val_expr | fp_lit ) ;
caps_cmd        = "caps" ;
cap_cmd         = "cap" WS ident ;

if_block        = "if" WS bool_expr NEWLINE block_body
                  { "elif" WS bool_expr NEWLINE block_body }
                  [ "else" NEWLINE block_body ]
                  "endif" ;
while_block     = "while" WS bool_expr NEWLINE block_body "endwhile" ;
foreach_block   = "foreach" WS var_name WS "in" WS foreach_spec NEWLINE block_body "endforeach" ;
foreach_spec    = "regs" | "xregs" | "fregs" | "vregs" | "csrs" | "allregs" | "frames"
                | int_lit ".." int_lit
                | item_token { WS item_token } ;
block_body      = { line NEWLINE } ;
breakloop_cmd   = "breakloop" ;
continue_cmd    = "continue" ;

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

### Variables & Interpolation

- `set <var> [=] <expr|"text">` assigns an integer or string variable.
- `$var` and `${var}` are expanded at execution time whenever `var` is a defined script variable. Undefined `$name` tokens (such as `$t0`) are preserved for register resolution.
- `foreach <var> in ...` binds `<var>` for each iteration and restores its previous value (or unsets it) when the loop exits.

---

## 3. Expression Grammar (`bool_expr` & `val_expr`)

Condition and value expressions are parsed by `BreakpointCondition`:

```ebnf
bool_expr       = or_expr ;
or_expr         = and_expr { "||" and_expr } ;
and_expr        = cmp_expr { "&&" cmp_expr } ;
cmp_expr        = "(" cmp_expr ")"
                | "!" cmp_expr
                | val_expr cmp_op val_expr
                | val_expr ;                           (* truthy: val_expr != 0 in if/while *)
cmp_op          = "==" | "!=" | "<" | "<=" | ">" | ">="
                | "<u" | "<=u" | ">u" | ">=u" ;

val_expr        = "(" val_expr ")"
                | cap_expr
                | breakhits_expr
                | "framedepth"
                | frame_expr
                | stack_deref
                | mem_deref
                | reg_name
                | label_ident
                | int_lit ;

cap_expr        = "cap" "(" ident ")" ;
breakhits_expr  = "breakhits" "(" target ")" ;
frame_expr      = "frame" "[" addr_expr "]" ( "." frame_field | "[" addr_expr "]" ) ;
frame_field     = "sp" | "fp" | "pc" | "ra" | "callsite" | "size" ;
stack_deref     = stack_kw "[" addr_expr "]" ;
stack_kw        = "stack" | "stack32" | "stack8" | "stack8u" | "stack16" | "stack16u" ;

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
