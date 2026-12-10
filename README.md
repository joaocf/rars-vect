RARS-VECT 1.3 -- RISC-V Assembler and Runtime Simulator (RVV 1.0)
---------------------------------------------------------------

**RARS-VECT 1.3** is a fork of **RARS 1.6** extended with support for the **RISC-V Vector Extension (RVV 1.0, `Zve32x`/`Zve32f`)** on RV32, along with GUI, debugging, and tracing enhancements. Built with Gemini 4.

## Features

  - **RISC-V RV32IMFDN + RVV 1.0 (`Zve32x`/`Zve32f`)**: 32-bit scalar + single-precision/double-precision FP + 32-bit vector (`ELEN = 32`, configurable `VLEN` of `64`, `128`, `256`, or `512` bits).
  - **Optional Packed SIMD (`P`) Extension (Draft)**: Experimental RV32 packed 8-bit/16-bit/32-bit and even-register-pair 64-bit SIMD instructions (`pli.*`, `padd.*`, `psadd.*`, `paadd.*`, `pmulq.*`, `pm2add.*`, `pm4add.*`, `psati.*`, etc.) enabled via **Settings → Enable Packed SIMD (P) Extension**, CLI `rvp`, or `.option arch, +p` / `.attribute arch, "rv32imfdp"`.
  - **Assembler Arch Directives**: `.option arch` (`+p`/`-p`, `+v`/`-v`, `+zve32x`/`+zve32f`, `+m`/`-m`, `+f`/`-f`, `+d`/`-d`, `+zicsr`/`-zicsr`), `.option push`/`.option pop`, `.option relax`/`pic`/`norvc`, and `.attribute arch, "..."`.
  - **Vector & Packed SIMD Register Views**: Dedicated **Vector** tab (`v0`–`v31`) with selectable element width (`Auto`, `e8`, `e16`, `e32`) and format (`Hexadecimal`, `Signed Decimal`, `Unsigned Decimal`, `Binary`, `ASCII`, `Float`), vector CSRs (`vl`, `vtype`, `vlenb`, `vstart`, `vxsat`, `vxrm`, `vcsr`), plus a **Lanes** selector (`Scalar`, `4 x 8-bit`, `2 x 16-bit`, and register-pair `8 x 8-bit`, `4 x 16-bit`, `2 x 32-bit`) and per-row overrides in **Registers** (shown when `P` is active).
  - **GUI & Table Enhancements**:
    - Per-window value format selectors (**Hexadecimal**, **Signed Decimal**, **Unsigned Decimal**, **Binary**, **ASCII**, plus **Float** where applicable) and per-value right-click format overrides across **Data Segment** and all register tabs.
    - Persistent app state (window arrangement, format choices, and open working files) with **File → Save App State / Restore Saved State / Reset Window Layout** and **File → Open Recent**.
    - Resizable columns across all Execute and Register tables with automatic header-width sizing.
    - Row, cell, and whole-column selection with `Ctrl/Cmd+C` and right-click **Copy Column / Copy Selected / Copy All**.
    - Per-category font family, style, and size configuration under **Settings → Fonts...**.
  - **Assembly Listing**: Generate a formatted listing of assembled code, global/local symbols, and initialized data via **File → Save Assembly Listing ...** or CLI `lst` (`java -jar rars-vect.jar nc lst <file>`).
  - **Execution Trace**: Bounded instruction execution log (**Settings → Instruction Trace...** and **Trace** tab) with configurable max entries and an optional **Log only memory accesses** mode.
  - **Text Memory Protection**: Self-modifying code is disallowed; data reads/writes to `.text` raise a load/store access fault.
  - **Debugging, Stack & Assembly**: Unconditional and conditional breakpoints (with register/memory expressions and hit counts `N`), **Stack** tab showing live call frames and stack memory, `ebreak`, forward/backward stepping (`BackStep`), side-by-side pseudo-instruction expansion, multifile assembly, numeric (`1:`, `1f`, `1b`) and dot-scoped (`.name:`) local labels, `0b`/`0B` binary integer literals, and MARS/Spike-compatible syscalls.
  - **Embedded Scripting Language**: Extensible scripting engine for automating program loading, assembly, breakpoints, stepping/running, stack-frame inspection, simulator capability queries, and register/memory read/write (including IEEE-754 floating-point hex). Disabled by default; enable via **Settings → Enable Scripting Console** or CLI `script` / `g script [file]`. Supports replayable session logs, conditionals (`if`/`elif`/`else`), and loops (`while`, `foreach ... in regs|fregs|vregs|csrs|frames`). See [docs/scripting-grammar.md](docs/scripting-grammar.md).

## Documentation & Examples

  - **User Guide**: [docs/user-guide.md](docs/user-guide.md) | [docs/user-guide.html](docs/user-guide.html) | [docs/user-guide.pdf](docs/user-guide.pdf)
  - **Scripting Grammar**: [docs/scripting-grammar.md](docs/scripting-grammar.md)
  - **RVV Examples**: [examples/rvv/](examples/rvv/) (`vec_add.s`, `vec_saxpy.s`, `vec_dot_product.s`, `vec_masked_clamp.s`)
  - **Packed SIMD (`P`) Examples**: [examples/p/](examples/p/) (`p_byte_add_sat.s`, `p_dot_product.s`, `p_q15_filter.s`, `p_pair_simd.s`)
  - **In-App Help**: Accessible via **Help → Help...** inside the IDE.

## Download & Build

RARS-VECT 1.3 is distributed as an executable JAR (`rars-vect.jar`) and requires Java 11 or newer.

  - **Releases**: [https://github.com/joaocf/rars-vect/releases](https://github.com/joaocf/rars-vect/releases)
  - **Run GUI**: `java -jar rars-vect.jar`
  - **Run CLI**: `java -jar rars-vect.jar nc examples/rvv/vec_add.s`

To build and test from source:

```bash
git clone https://github.com/joaocf/rars-vect --recursive
cd rars-vect
./build-jar.sh                 # builds rars-vect.jar
./test.sh                      # runs assembly, binary, pseudo-op, text-access, and trace tests
./test/run-scripting-tests.sh  # runs the dedicated scripting language test suite
```

## Copyright & License

RARS-VECT 1.3 is a fork of RARS 1.6, distributed under the MIT License ([License.txt](License.txt)).

  - **RARS-VECT 1.3**: Copyright (c) 2026 joaocf
  - **Original RARS 1.6**: Copyright (c) 2017-2023 Benjamin Landers
  - **Original MARS**: Copyright (c) 2003-2013 Pete Sanderson and Kenneth Vollmar
