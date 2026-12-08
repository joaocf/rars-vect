RARS-VECT 1.0 -- RISC-V Assembler and Runtime Simulator (RVV 1.0)
---------------------------------------------------------------

**RARS-VECT 1.0** is a fork of **RARS 1.6** extended with support for the **RISC-V Vector Extension (RVV 1.0, `Zve32x`/`Zve32f`)** on RV32, along with GUI, debugging, and tracing enhancements. Built with Gemini 4.

## Features

  - **RISC-V RV32IMFDN + RVV 1.0 (`Zve32x`/`Zve32f`)**: 32-bit scalar + single-precision/double-precision FP + 32-bit vector (`ELEN = 32`, configurable `VLEN` of `64`, `128`, `256`, or `512` bits).
  - **Vector Register & CSR Views**: Dedicated **Vector** tab (`v0`–`v31`) with selectable element width (`Auto`, `e8`, `e16`, `e32`) and format (`Hex`, `Signed`, `Unsigned`, `Float`), plus vector CSRs (`vl`, `vtype`, `vlenb`, `vstart`, `vxsat`, `vxrm`, `vcsr`).
  - **GUI & Table Enhancements**:
    - Resizable columns across all Execute and Register tables with automatic header-width sizing.
    - Row, cell, and whole-column selection with `Ctrl/Cmd+C` and right-click **Copy Column / Copy Selected / Copy All**.
    - Per-category font family, style, and size configuration under **Settings → Fonts...**.
  - **Execution Trace**: Bounded instruction execution log (**Settings → Instruction Trace...** and **Trace** tab) with configurable max entries and an optional **Log only memory accesses** mode.
  - **Text Memory Protection**: Self-modifying code is disallowed; data reads/writes to `.text` raise a load/store access fault.
  - **Debugging & Assembly**: Breakpoints, `ebreak`, forward/backward stepping (`BackStep`), side-by-side pseudo-instruction expansion, multifile assembly, and MARS/Spike-compatible syscalls.

## Documentation & Examples

  - **User Guide**: [docs/user-guide.md](docs/user-guide.md) | [docs/user-guide.html](docs/user-guide.html) | [docs/user-guide.pdf](docs/user-guide.pdf)
  - **RVV Examples**: [examples/rvv/](examples/rvv/) (`vec_add.s`, `vec_saxpy.s`, `vec_dot_product.s`, `vec_masked_clamp.s`)
  - **In-App Help**: Accessible via **Help → Help...** inside the IDE.

## Download & Build

RARS-VECT 1.0 is distributed as an executable JAR (`rars-vect.jar`) and requires Java 11 or newer.

  - **Releases**: [https://github.com/joaocf/rars-vect/releases](https://github.com/joaocf/rars-vect/releases)
  - **Run GUI**: `java -jar rars-vect.jar`
  - **Run CLI**: `java -jar rars-vect.jar nc examples/rvv/vec_add.s`

To build and test from source:

```bash
git clone https://github.com/joaocf/rars-vect --recursive
cd rars-vect
./build-jar.sh    # builds rars-vect.jar
./test.sh         # runs assembly, binary, pseudo-op, text-access, and trace tests
```

## Copyright & License

RARS-VECT 1.0 is a fork of RARS 1.6, distributed under the MIT License ([License.txt](License.txt)).

  - **RARS-VECT 1.0**: Copyright (c) 2026 joaocf
  - **Original RARS 1.6**: Copyright (c) 2017-2023 Benjamin Landers
  - **Original MARS**: Copyright (c) 2003-2013 Pete Sanderson and Kenneth Vollmar
