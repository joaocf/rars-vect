# Combined Instruction + Data (I+D) Trace Format Specification

This document specifies the combined **Instruction + Data (I+D)** execution trace format for **RARS-VECT** (`rars.simulator.InstructionTrace`) to be consumed by `cache-sim` and other downstream tools.

## 1. Overview

Currently, `InstructionTrace` supports two mutually exclusive modes:
1. **Instruction-only** (`TRACE_MEMORY_ONLY = false`):
   ```
   <seq>  <hexPc>  <hexCode>  <asm>
   ```
   Example:
   ```
        1  0x00400000  0x00000513  addi x10,x0,0
   ```
2. **Memory-only** (`TRACE_MEMORY_ONLY = true`):
   ```
   <seq>  <READ |WRITE>  addr=<hexAddr>  len=<1|2|4|8>  val=<hexVal>
   ```
   Example:
   ```
        1  READ   addr=0x10010000  len=4  val=0x0000002a
   ```

The **Combined I+D** mode merges both into a single chronological stream using a uniform `FETCH` / `READ ` / `WRITE` record structure.

---

## 2. Line Format

Each trace entry is a single line formatted as:

```
%6d  %-5s  addr=%s  len=%d  val=%s[  %s]
```

### Fields

| Field | Format | Description |
| :--- | :--- | :--- |
| `seq` | `%6d` | 1-based monotonic sequence number (`totalCount + 1`). |
| `op` | `%-5s` | Operation type: `FETCH`, `READ `, or `WRITE` (5 characters, space-padded). |
| `addr` | `addr=0x%08x` | 32-bit byte address (`Binary.intToHexString(...)`). For `FETCH`, this is the instruction PC. |
| `len` | `len=%d` | Access width in bytes: `4` for `FETCH` (RV32 fixed 32-bit instructions); `1`, `2`, `4`, or `8` for `READ`/`WRITE`. |
| `val` | `val=0x%08x` | 32-bit hex value (`Binary.intToHexString(...)`). For `FETCH`, this is the 32-bit instruction encoding (`statement.getBinaryStatement()`). For `READ`/`WRITE`, this is the value read or written. |
| `asm` | Optional trailing text | Present on `FETCH` lines (two spaces after `val=...`): `statement.getBasicAssemblyStatement()`. Omitted on `READ`/`WRITE` lines. |

### Example Trace

```
     1  FETCH  addr=0x00400000  len=4  val=0x00000513  addi x10,x0,0
     2  FETCH  addr=0x00400004  len=4  val=0x00012503  lw x10,0(x2)
     3  READ   addr=0x7fffeffc  len=4  val=0x0000002a
     4  FETCH  addr=0x00400008  len=4  val=0x02056007  vle32.v v0,(x10)
     5  READ   addr=0x10010000  len=4  val=0x00000001
     6  READ   addr=0x10010004  len=4  val=0x00000002
     7  READ   addr=0x10010008  len=4  val=0x00000003
     8  READ   addr=0x1001000c  len=4  val=0x00000004
     9  FETCH  addr=0x0040000c  len=4  val=0x00a12023  sw x10,0(x2)
    10  WRITE  addr=0x7fffeffc  len=4  val=0x10010000
```

### Truncation Banner & Comments
- If the bounded ring buffer overflows, `InstructionTrace.getTraceText()` prepends:
  ```
  [... <N> earlier trace entries truncated ...]
  ```
  Parsers should ignore this banner (and any blank lines or `#` comment lines, except `# SRC` directives described below).

---

## 2.1 Optional Source Mapping (`# SRC`)

To tie executed instructions and their data accesses back to assembly source lines without repeating source text on every dynamic trace line, `rars-vect` may emit `# SRC` directives (typically once per unique PC at the top of the trace, or before first execution of that PC):

```
# SRC <hexPc> <file>:<line>  <source>
```

| Field | Format | Description |
| :--- | :--- | :--- |
| `hexPc` | `0x%08x` | 32-bit instruction PC (`statement.getAddress()`). |
| `file:line` | `<filename>:<int>` | Source file (`statement.getSourceFile()`) and 1-based line (`statement.getSourceLine()`). |
| `source` | Trailing text | Original source line (`statement.getSource()`, separated by two spaces). |

Example:
```
# SRC 0x00400020 vec_add.s:14  vle32.v v0, (a1)
```

Because every `FETCH` delimits an instruction and all following `READ`/`WRITE` entries before the next `FETCH` belong to that instruction, downstream tools (`cache-sim`) can attribute both the `FETCH` and all its data accesses to `vec_add.s:14` and support **Step by Instruction** alongside **Step by Access**.

---

## 3. Ordering & Execution Semantics in `rars-vect`

1. **Fetch before Data**: For each executed instruction, `FETCH` is recorded immediately *before* `instruction.simulate(statement)` runs.
2. **Data Accesses**: During `instruction.simulate(statement)`, `InstructionTrace.isActive()` is `true`, so `Memory.java` logs every data `READ` and `WRITE` (including each element of RVV unit-stride, strided, indexed, or segment loads/stores, and `P`-extension 64-bit pair loads/stores) in execution order.
3. **Text Segment**: `Memory.inTextSegment(address)` continues to be filtered out in `recordMemoryAccess(...)` because instruction fetches are already logged as `FETCH`.
4. **Faults / Exceptions**: If an instruction raises a trap during `simulate(...)`, `FETCH` has already been logged (matching hardware behavior where the instruction was fetched before faulting), and `InstructionTrace.setActive(false)` is restored in a `finally` block.

---

## 4. Suggested `rars-vect` Implementation Notes

- **`InstructionTrace.java`**:
  Add `recordFetch(int pc, ProgramStatement statement)`:
  ```java
  public synchronized void recordFetch(int pc, ProgramStatement statement) {
      String hexPc = Binary.intToHexString(pc);
      String hexCode = Binary.intToHexString(statement.getBinaryStatement());
      String asm = statement.getBasicAssemblyStatement();
      appendEntry(String.format("%6d  FETCH  addr=%s  len=4  val=%s  %s",
              totalCount + 1, hexPc, hexCode, asm != null ? asm : ""));
  }
  ```
- **`Simulator.java`**:
  When combined I+D trace mode is enabled:
  1. Call `InstructionTrace.getInstance().recordFetch(pc, statement);`
  2. Set `InstructionTrace.getInstance().setActive(true);` around `instruction.simulate(statement);` (with `setActive(false)` in `finally`).
- **Settings / UI**:
  Add a trace mode selector (e.g., **Instructions only**, **Memory accesses only**, **Instructions + Memory (I+D)**) in `Settings` and `SettingsTraceAction`.
