# Development & Restart Notes (`rars-vect`)

## 1. Setup on a New Machine
1. Clone the repository with its submodule (`src/jsoftfloat`):
   ```bash
   git clone --recursive <repo-url>
   # or, if already cloned:
   git submodule update --init
   ```
2. **Prerequisites**: JDK (tested on OpenJDK 21).
3. **Build**:
   ```bash
   ./build-jar.sh
   ```
   Produces `rars-vect.jar` (gitignored). Compiles with zero `-Xlint:deprecation` warnings.
4. **Run Tests**:
   ```bash
   ./test.sh
   ```
   Runs 102 `.s` assembly tests (including `test/rvv_phase1.s`, `test/rvv_phase2.s`, `test/rvv_item2.s`) plus `checkBinary()`, `checkPseudo()`, `checkTextAccessError()`, and `checkInstructionTrace()`.
5. **Run Simulator**:
   - GUI: `java -jar rars-vect.jar`
   - Headless CLI: `java -jar rars-vect.jar nc examples/rvv/vec_add.s`

## 2. Implemented Features
- **RV32 + RVV 1.0 (`Zve32x` / `Zve32f`)**:
  - `ELEN = 32` (`e8`, `e16`, `e32`; `e64` sets `vill = 1`), configurable `VLEN` (`64`, `128`, `256`, `512` bits; default `128`).
  - Vector register file (`v0`–`v31`) in `src/rars/riscv/hardware/VectorRegisterFile.java` with `BackStepper` undo support.
  - Vector CSRs (`vstart`, `vxsat`, `vxrm`, `vcsr`, `vl`, `vtype`, `vlenb`) in `ControlAndStatusRegisterFile.java`.
  - Instructions: `vsetvli`/`vsetivli`/`vsetvl`, unit-stride/strided/indexed/fault-only-first/mask/whole-register/segment (`nf=2..8`) loads & stores, integer & fixed-point (`vsmul`, `vssrl`, `vssra`, `vnclip*`, `vsadd*`, `vssub*`, `vaadd*`, `vasub*`), carry/borrow (`vadc`, `vmadc`, `vsbc`, `vmsbc`), `vzext`/`vsext`, widening/narrowing, reductions (`vred*`, `vwredsum*`, `vfred*`), mask-register ops, permutations/slides/gathers/compress, `Zve32f` FP (`vf*`, `vfrsqrt7.v`, `vfrec7.v`, `vfcvt.rtz.*`), and RVV pseudo-ops in `src/PseudoOps.txt`.
  - Examples in `examples/rvv/` (`vec_add.s`, `vec_saxpy.s`, `vec_dot_product.s`, `vec_masked_clamp.s`).
- **Text Memory Protection**:
  - Self-modifying code is disabled; data reads/writes to text segment raise `LOAD_ACCESS_FAULT` / `STORE_ACCESS_FAULT` in `Memory.java`.
- **GUI Improvements**:
  - **Vector** register tab (`VectorWindow.java`) with `Auto`/`e8`/`e16`/`e32` and `Hex`/`Signed`/`Unsigned`/`Float` views, plus **Settings → Vector VLEN**.
  - **Text Segment** (`TextSegmentWindow.java`): row selection + `Ctrl/Cmd+C` and right-click **Copy Selected** / **Copy All**.
  - **Settings → Fonts...** (`SettingsFontsAction.java`): per-category font family, style, and size (Editor, Even/Odd table rows, Highlighted Code/Data/Register, Messages & Console).
  - **Execution Trace** (`InstructionTrace.java`, `SettingsTraceAction.java`, **Trace** tab in `MessagesPane.java`): bounded ring buffer with configurable max entries and an optional **Log only memory accesses** mode.
  - Replaced deprecated `java.util.Observable`/`Observer` with `rars.util.Observable`/`Observer` and cleaned up Swing/reflection deprecations.

## 3. Pending / Next Steps
- **Visual GUI Check**: All verification on this machine was headless (`./test.sh` and CLI runs). Launch `java -jar rars-vect.jar` in a desktop session to visually inspect `VectorWindow`, `Settings → Fonts...`, `Settings → Instruction Trace...`, and `TextSegmentWindow` copy behavior.
- **Git**: Commit and push any local changes before switching machines (`git status -sb`).
