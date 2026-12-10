% RARS-VECT User Guide
% RV32IMFN + RISC-V Vector Extension (RVV 1.0, Zve32x/Zve32f)
% Version 1.3

# 1. Introduction

**RARS-VECT** is a fork of the [RARS RISC-V Assembler and Runtime Simulator](https://github.com/TheThirdOne/rars) extended with support for the **RISC-V Vector Extension (RVV 1.0)** targeting 32-bit embedded/DSP cores (`RV32IMFN` + `Zve32x`/`Zve32f`), along with GUI, debugging, and tracing enhancements.

> **Repository & Releases**: [https://github.com/joaocf/rars-vect](https://github.com/joaocf/rars-vect)

## Key Capabilities
- **Scalar & Vector ISA**: `RV32IMFN` plus `RVV 1.0` (`Zve32x` integer/fixed-point and `Zve32f` single-precision floating-point, `ELEN = 32`).
- **Configurable `VLEN`**: Selectable vector register width of `64`, `128` (default), `256`, or `512` bits.
- **Interactive Debugging**: Step forward and backward (`BackStep`), inspect/highlight integer, FP, CSR, and vector registers (`v0`–`v31`), set breakpoints, and inspect memory.
- **Execution Trace**: Bounded instruction or memory-access-only execution log with configurable history size.
- **Text Memory Protection**: Self-modifying code is disallowed; data reads or writes to the `.text` segment raise a load/store access fault.

---

# 2. Getting Started

## Prerequisites
- Java Runtime Environment (JRE) or JDK **11 or newer** (tested with OpenJDK 21).

## Running the Prebuilt JAR
- **GUI mode**:
  ```bash
  java -jar rars-vect.jar
  ```
- **Headless CLI mode**:
  ```bash
  java -jar rars-vect.jar nc examples/rvv/vec_add.s
  ```
- **Assembly listing (code, symbols, data segment)**:
  ```bash
  java -jar rars-vect.jar nc lst examples/rvv/vec_add.s > vec_add.lst
  ```

## Building and Testing from Source
```bash
git clone https://github.com/joaocf/rars-vect --recursive
cd rars-vect
./build-jar.sh    # builds rars-vect.jar
./test.sh         # runs assembly, binary, pseudo-op, text-access, and trace tests
```

---

# 3. Using the IDE

## Editor
- Syntax highlighting covers scalar/vector instructions, directives, `v0`–`v31`, `v0.t` masks, and `vtypei` tokens (`e8`–`e32`, `m1`–`m8`, `mf2`–`mf8`, `ta`/`tu`, `ma`/`mu`).
- Integer literals support decimal, hexadecimal (`0x`/`0X`), binary (`0b`/`0B`), and octal (`0...`).
- Inline popup help shows instruction syntax and descriptions while typing.

## Execute Pane & Register Tabs
The right-hand **Registers** pane contains four tabs:

| Tab | Contents | Notes |
| --- | --- | --- |
| **Registers** | `x0`–`x31` and `pc` | 32-bit integer registers; **Lanes** selector & right-click overrides (`Scalar`, `4 x 8-bit`, `2 x 16-bit`, `Pair 8 x 8-bit`, `Pair 4 x 16-bit`, `Pair 2 x 32-bit`) shown when `P` is active |
| **Floating Point** | `f0`–`f31` | 32-bit/64-bit FP registers |
| **Control and Status** | CSRs including `vl`, `vtype`, `vlenb`, `vstart`, `vxsat`, `vxrm`, `vcsr` | Hover over names for tooltips |
| **Vector** | `v0`–`v31` | Selectable **SEW** (`Auto`, `e8`, `e16`, `e32`) and **Fmt** (`Hexadecimal`, `Signed Decimal`, `Unsigned Decimal`, `Binary`, `ASCII`, `Float`) |

## Value Display Formats & Workspace State
- **Per-Window Formats**: **Data Segment**, **Registers**, **Floating Point**, **Control and Status**, and **Vector** each provide a format selector (`Default (Global)`, `Hexadecimal`, `Signed Decimal`, `Unsigned Decimal`, `Binary`, `ASCII`, plus `Float` for FP/Vector).
- **Per-Value Overrides**: Right-click any data cell or register row and choose **Format Value As** to override that individual value's format (or **Clear All Format Overrides**). Data segment overrides are keyed by word address and persist when scrolling.
- **Workspace State & Recent Files**: Window arrangement, format choices, and open working files are saved automatically on exit and can be managed manually via **File → Save App State**, **File → Restore Saved State**, **File → Reset Window Layout**, and **File → Open Recent**.
- **Assembly Listing**: After assembling, use **File → Save Assembly Listing ...** to export `.text` instructions, global/local symbols, and initialized `.data` words to a `.lst` file.

## Table Navigation, Resizing, and Copying
All tables in the **Execute** and **Registers** panes (**Text Segment**, **Data Segment**, **Labels**, **Registers**, **Floating Point**, **Control and Status**, **Vector**) support:

- **Column Resizing**: Drag any column header divider to resize columns; horizontal scrollbars appear when needed.
- **Row, Cell, and Column Selection**: Click cells/rows, or click a column header (in Vector, Data Segment, and Register tabs) to select the entire column (`Ctrl/Cmd+Click` adds columns).
- **Clipboard Copy**:
  - Press `Ctrl+C` (`Cmd+C` on macOS) to copy the current selection.
  - Right-click any cell or column header for **Copy Column (\<name\>)**, **Copy Selected**, and **Copy All**.

---

# 4. Settings Reference

| Menu Item | Purpose |
| --- | --- |
| **Settings → Enable Packed SIMD (P) Extension** | Enable unratified RV32 Packed SIMD (`P`) instructions on integer GPRs (can also be enabled per-file via `.option arch, +p` or CLI `rvp`). |
| **Settings → Vector VLEN** | Choose vector register length (`64`, `128`, `256`, or `512` bits). Updates `vlenb` (`VLEN/8`) immediately. |
| **Settings → Fonts...** | Configure font family, style, and size independently for Editor, Tables & Registers (Even/Odd rows), Highlighted Code/Data/Register, and Messages & Console. |
| **Settings → Highlighting...** | Customize highlight colors and toggle data/register write highlighting. |
| **Settings → Instruction Trace...** | Enable/disable execution tracing, toggle **Log only memory accesses**, and set **Maximum trace entries** (`1` to `1,000,000`, default `10000`). |

## Assembler Arch Directives
Assembly files can declare or scope ISA extensions directly:
- `.option arch, +p` / `-p`, `+v` / `-v`, `+zve32x` / `+zve32f`, `+m`/`-m`, `+f`/`-f`, `+d`/`-d`, `+zicsr`/`-zicsr`
- `.option push` / `.option pop` to save and restore extension state around routines or `.include`s
- `.option relax`, `norelax`, `pic`, `nopic`, `norvc` (accepted for GCC/LLVM compatibility; `.option rvc` reports an error)
- `.attribute arch, "rv32imfd_zve32f_p"` (also accepts `rv32i*` / `rv64i*` strings and warns on unsupported extensions or RV32/RV64 mismatch)

## Execution Trace Tab
When **Instruction Trace** is enabled, the **Trace** tab at the bottom of the IDE displays:
- **Instruction mode** (default): `step  PC  machine_code  basic_instruction`
- **Memory-access-only mode**: `step  READ/WRITE  addr=...  len=...  val=...` for scalar and vector data memory accesses.

If execution exceeds the configured maximum trace entries, older entries are evicted and a truncation banner is shown at the top of the trace. Use **Clear** or **Copy** on the left of the **Trace** tab as needed.

---

# 5. RISC-V Vector Extension (`Zve32x` / `Zve32f`)

## Architectural Parameters
- **XLEN**: `32` (RV32)
- **ELEN**: `32` (supports `e8`, `e16`, `e32`; `vsetvl*` with `e64` sets `vill = 1` and `vl = 0`)
- **VLEN**: `64`, `128` (default), `256`, or `512` bits (`vlenb = VLEN / 8`)
- **LMUL**: `mf8`, `mf4`, `mf2`, `m1`, `m2`, `m4`, `m8` (subject to `SEW / LMUL <= ELEN`)

## Vector CSRs

| Address | Name | Access | Description |
| --- | --- | --- | --- |
| `0x008` | `vstart` | RW | Vector start element index (cleared after vector instructions) |
| `0x009` | `vxsat` | RW | Fixed-point saturation flag (alias of `vcsr[0]`) |
| `0x00A` | `vxrm` | RW | Fixed-point rounding mode (`0`=rnu, `1`=rne, `2`=rdn, `3`=rod; alias of `vcsr[2:1]`) |
| `0x00F` | `vcsr` | RW | Vector control and status register |
| `0xC20` | `vl` | RO | Current vector length |
| `0xC21` | `vtype` | RO | Current vector data type (`vill`, `vma`, `vta`, `vsew`, `vlmul`) |
| `0xC22` | `vlenb` | RO | Vector register length in bytes (`VLEN / 8`) |

## Supported Instruction Groups
1. **Configuration**: `vsetvli`, `vsetivli`, `vsetvl` (plus short forms omitting `ta`/`ma` and `m1`).
2. **Loads & Stores** (unmasked and `v0.t` masked):
   - Unit-stride: `vle{8,16,32}.v`, `vse{8,16,32}.v`, fault-only-first `vle{8,16,32}ff.v`
   - Mask & whole-register: `vlm.v`, `vsm.v`, `vl{1,2,4,8}re{8,16,32}.v`, `vs{1,2,4,8}r.v`
   - Strided: `vlse{8,16,32}.v`, `vsse{8,16,32}.v`
   - Indexed (unordered & ordered): `vluxei{8,16,32}.v`, `vsuxei{8,16,32}.v`, `vloxei{8,16,32}.v`, `vsoxei{8,16,32}.v`
   - Segment (`nf = 2..8`): `vlseg*`, `vsseg*`, `vlseg*ff.v`, `vlsseg*`, `vssseg*`, `vluxseg*`, `vsuxseg*`, `vloxseg*`, `vsoxseg*`
3. **Integer & Fixed-Point**:
   - Arithmetic, logic, shift, min/max, compare, mul/div/rem, MAC (`vadd`, `vsub`, `vrsub`, `vand`, `vor`, `vxor`, `vsll`, `vsrl`, `vsra`, `vmin*`, `vmax*`, `vms*`, `vmul*`, `vdiv*`, `vrem*`, `vmacc`, `vnmsac`, `vmadd`, `vnmsub`)
   - Carry/borrow (`vadc`, `vmadc`, `vsbc`, `vmsbc`), extensions (`vzext.{vf2,vf4}`, `vsext.{vf2,vf4}`), move/merge (`vmv.*`, `vmerge.*`)
   - Widening/narrowing & fixed-point (`vwadd*`, `vwsub*`, `vwmul*`, `vwmacc*`, `vnsrl`, `vnsra`, `vsadd*`, `vssub*`, `vaadd*`, `vasub*`, `vsmul`, `vssrl`, `vssra`, `vnclip*`)
4. **Floating-Point (`Zve32f`, `SEW = 32`)**:
   - `vfadd`, `vfsub`, `vfrsub`, `vfmul`, `vfdiv`, `vfrdiv`, `vfmin`, `vfmax`, `vfsgnj*`, `vfsqrt.v`, `vfclass.v`, `vfrsqrt7.v`, `vfrec7.v`
   - FMA (`vfmacc`, `vfnmacc`, `vfmsac`, `vfnmsac`, `vfmadd`, `vfnmadd`, `vfmsub`, `vfnmsub`)
   - Comparisons (`vmfeq`, `vmfne`, `vmflt`, `vmfle`, `vmfgt`, `vmfge`), conversions (`vfcvt.*`, `vfcvt.rtz.*`), moves/merge (`vfmv.*`, `vfmerge.vfm`)
5. **Reductions, Mask Ops & Permutations**:
   - Integer & FP reductions: `vred*`, `vwredsum*`, `vfred*`
   - Mask-register ops: `vm{and,nand,andn,xor,or,nor,orn,xnor}.mm`, `vcpop.m`, `vfirst.m`, `vmsbf.m`, `vmsif.m`, `vmsof.m`, `viota.m`, `vid.v`
   - Permutations: `vslideup`, `vslidedown`, `vslide1up`, `vslide1down`, `vfslide1up`, `vfslide1down`, `vrgather`, `vrgatherei16.vv`, `vcompress.vm`, `vmv{1,2,4,8}r.v`
6. **Pseudo-Instructions**: `vneg.v`, `vnot.v`, `vmcpy.m`, `vmclr.m`, `vmset.m`, `vmnot.m`, `vmsgt.vv`, `vmsgtu.vv`, `vmsge.vv`, `vmsgeu.vv`, `vfabs.v`, `vfneg.v`, and short `vsetvli`/`vsetivli` forms.

---

# 6. RVV Examples

Four ready-to-run examples are included in `examples/rvv/`:

- `examples/rvv/vec_add.s` — Vector-length agnostic integer array addition (`vsetvli` strip-mining).
- `examples/rvv/vec_saxpy.s` — Single-precision floating-point SAXPY (`vfmacc.vf`).
- `examples/rvv/vec_dot_product.s` — Integer dot product (`vmul.vv` + `vredsum.vs`).
- `examples/rvv/vec_masked_clamp.s` — Masked vector clamping (`vmslt.vx`, `vmsgt.vx`, `vmerge.*`).

Example (`vec_add.s` strip-mining loop):

```asm
loop:
    vsetvli t4, t0, e32, m1, ta, ma
    vle32.v v1, (t1)
    vle32.v v2, (t2)
    vadd.vv v3, v1, v2
    vse32.v v3, (t3)

    slli t5, t4, 2
    add t1, t1, t5
    add t2, t2, t5
    add t3, t3, t5
    sub t0, t0, t4
    bnez t0, loop
```

---

# 7. Embedded Scripting Language

RARS-VECT includes an embedded scripting language for automating program loading, assembly, breakpoints, execution, and inspection of registers and memory. For the formal EBNF grammar, see [scripting-grammar.md](scripting-grammar.md).

## Enabling and Launching Scripting

The scripting console is **off by default** and can be activated from either the GUI or the CLI:

- **GUI**: Enable **Settings → Enable Scripting Console** to open the **Script** tab in the bottom Messages pane. The tab provides an interactive command prompt (with Up/Down history), **Source...** to run a script file, **Save Log...** to export a replayable session log, and **Clear**.
- **CLI (GUI mode)**: Pass `g script` to open the GUI with the Script tab enabled, or `g script <file>` to run `<file>` automatically before entering GUI mode:
  ```bash
  java -jar rars-vect.jar g script init.rars
  ```
- **CLI (headless mode)**: Run a script file headlessly (or interactively on `stdin` when `<file>` is omitted):
  ```bash
  java -jar rars-vect.jar nc script init.rars
  ```

## Available Commands

| Command | Aliases | Description |
|---|---|---|
| `load <file>` | — | Load an assembly source file (relative paths resolve from the current script or working directory). |
| `assemble` | — | Assemble the currently loaded program. |
| `break <addr\|label> [if <cond>] [count <N>]` | `b` | Set an unconditional or conditional breakpoint on registers/memory; optional `count N` breaks only on every `N`-th matching hit. |
| `unbreak <addr\|label>` | — | Remove the breakpoint at the given address or label. |
| `clearbreaks` | — | Remove all breakpoints. |
| `breaks [addr\|label]` | `listbreaks` | List active breakpoints (or a single breakpoint) with conditions, current hit count (`current/N`), and total hits. |
| `breakhits <addr\|label> [reset]` | — | Display or reset the current hit count of a breakpoint; also usable in expressions as `breakhits(addr\|label)`. |
| `resetbreaks` | — | Reset hit counters on all active breakpoints without removing them. |
| `run [maxSteps]` | `r` | Run the assembled program until exit, breakpoint, or `maxSteps` (`0` = unlimited). |
| `step [N]` | `s` | Execute `N` instructions (default `1`). |
| `reset` | — | Reset registers, memory, and breakpoint hit counters. |
| `reg [name\|all]` | — | Display one register (`t0`, `$t0`, `pc`, `f0`, `v0`, CSR name) or all integer registers (`all` or omitted). |
| `mem <addr\|label> [count]` | — | Display `count` 32-bit words starting at `addr` or `label` (default `1`). |
| `mem8 <addr\|label> [count]` | — | Display `count` bytes starting at `addr` or `label` (default `1`). |
| `mem16 <addr\|label> [count]` | — | Display `count` 16-bit halfwords starting at `addr` or `label` (default `1`). |
| `bt` | `backtrace` | Display the current call stack backtrace (frame `#0` = innermost). |
| `stack [count]` | — | Display call frames and `count` 32-bit stack words from `sp` (default `32`). |
| `frame [k]` | — | Inspect call stack frame `k` (default `0`) and its stack words. |
| `print[/x\|/d\|/u\|/b\|/f\|/fx\|/f64\|/fx64] <expr\|"text">` | `p` | Print a string literal or evaluate an expression in hex (`/x`), signed decimal (`/d`), unsigned decimal (`/u`), binary (`/b`), IEEE-754 float (`/f`, `/f64`), or IEEE-754 hex bits (`/fx`, `/fx64`). |
| `set <var> [=] <expr\|"text">` | — | Assign a script variable (supports hex `0x...`, binary `0b...`, signed decimal, unsigned decimal `...u`, and float literals). |
| `unset <var>` | — | Remove a script variable. |
| `setreg <reg> <val>` | — | Write an integer, CSR, or IEEE-754 floating-point register (accepts `0x...` IEEE-754 hex or float/double literals). |
| `setmem <addr\|label> <val>` | — | Write a 32-bit word (or IEEE-754 binary32 hex/float) to memory. |
| `setmem64 <addr\|label> <val>` | — | Write a 64-bit IEEE-754 doubleword (hex or double literal) to memory. |
| `caps` | — | Display all simulator capabilities (`rv64`, `fp`, `p`, `rvv`, `vlen`, `elen`, `pseudo`, `smc`, `start_at_main`, `gui`, `assembled`). |
| `cap <name>` | — | Query a single capability (`1`/`0`, or integer value for `vlen`/`elen`); also usable in expressions as `cap(name)`. |
| `if <cond> ... [elif <cond> ...] [else ...] endif` | — | Conditional block execution (supports `&&`, `\|\|`, `!`, comparisons, and `cap(name)`). |
| `while <cond> ... endwhile` | — | Loop while `<cond>` evaluates to true (`breakloop` / `continue` supported). |
| `foreach <var> in <items> ... endforeach` | — | Iterate over `regs`, `fregs`, `vregs`, `csrs`, `allregs`, `frames`, a numeric range `start..end`, or an explicit word list. |
| `breakloop` / `continue` | — | Exit or skip to the next iteration of the innermost `while`/`foreach` loop. |
| `source <file>` | — | Load and execute commands from another script file (supports nested sourcing). |
| `help [command]` | — | List all available commands or show usage for a specific command. |

Example (print all non-zero integer registers and check capabilities):

```text
caps
if cap(fp) && !cap(rv64)
    foreach r in regs
        if $r != 0
            reg $r
        endif
    endforeach
endif
```

## Replayable Logs

Every command executed in the Script console is logged verbatim, with its output prefixed by `# `. Saving a session with **Save Log...** produces a valid script file that can be replayed directly with `source <file>` or `java -jar rars-vect.jar nc script <file>`.

---

# 8. Debugging, Stack Inspection & Local Labels

- **Conditional Breakpoints**: Right-click any breakpoint checkbox in the **Text Segment** window (or use `break <addr|label> [if <cond>] [count <N>]` in scripts) to set register/memory conditions and a hit-count threshold `N`.
- **Stack Tab**: The **Stack** tab in the right-hand `RegistersPane` displays active call frames (`#`, `Function`, `Entry PC`, `Return PC`, `Entry SP`, `Size`) alongside stack memory relative to `sp`.
- **Local Labels**:
  - **Numeric local labels** (`1:`, `1b`, `1f`): `1b` branches backward to the nearest preceding `1:`; `1f` branches forward to the nearest following `1:`.
  - **Dot-scoped local labels** (`.name:`): Repeated `.name:` labels in a file are scoped to their enclosing non-dot label, while unique `.name:` labels remain accessible file-wide.

---

# 9. Limitations & Memory Protection

- **No Self-Modifying Code**: Reading or writing `.text` segment addresses from a running program raises a `LOAD_ACCESS_FAULT` or `STORE_ACCESS_FAULT`.
- **RV32 & `ELEN = 32` Only**: 64-bit vector elements (`e64`) and widening FP (`Zve64d`) are not supported.

---

*This documentation was generated by **Gemini 4 Hydrogen** on **2026-12-08**.*
