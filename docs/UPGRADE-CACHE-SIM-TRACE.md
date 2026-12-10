# Upgrading `rars-vect` for `cache-sim` (Combined I+D + `# SRC` Trace)

This guide explains how to upgrade **RARS-VECT** to emit the **Combined Instruction + Data (I+D)** trace with optional **`# SRC` source-line mapping** specified in [`docs/id-trace-format.md`](id-trace-format.md).

---

## 1. Add Combined I+D Setting (`src/rars/Settings.java`)

Currently `Settings.Bool` defines:
- `TRACE_ENABLED("TraceEnabled", false)`
- `TRACE_MEMORY_ONLY("TraceMemoryOnly", false)`

Add a third boolean (or replace `TRACE_MEMORY_ONLY` with a 3-way trace mode string setting):
```java
/**
 * Flag to log both instruction fetches (FETCH) and data accesses (READ/WRITE) with # SRC mapping.
 */
TRACE_ID_COMBINED("TraceIdCombined", false);
```
(Keeping `TRACE_MEMORY_ONLY` preserves backward compatibility with existing preferences and tests.)

---

## 2. Extend `InstructionTrace` (`src/rars/simulator/InstructionTrace.java`)

1. **Track emitted PCs for `# SRC`**:
   Add a `Set<Integer> emittedSrcPcs = new HashSet<>();` (cleared in `clear()`).
2. **Emit `# SRC` + `FETCH` in `recordFetch(int pc, ProgramStatement statement)`**:
   ```java
   public synchronized void recordFetch(int pc, ProgramStatement statement) {
       if (emittedSrcPcs.add(pc)) {
           String file = statement.getSourceFile() != null ? new java.io.File(statement.getSourceFile()).getName() : "";
           int line = statement.getSourceLine();
           String src = statement.getSource() != null ? statement.getSource().trim() : "";
           // Store in a separate header list or append inline before first FETCH
           srcHeaders.add(String.format("# SRC %s %s:%d  %s",
                   Binary.intToHexString(pc), file, line, src));
       }
       String hexPc = Binary.intToHexString(pc);
       String hexCode = Binary.intToHexString(statement.getBinaryStatement());
       String asm = statement.getBasicAssemblyStatement();
       appendEntry(String.format("%6d  FETCH  addr=%s  len=4  val=%s  %s",
               totalCount + 1, hexPc, hexCode, asm != null ? asm : ""));
   }
   ```
   - In `getTraceText()`, prepend `srcHeaders` at the top of the returned string (before any truncation banner and `entries`) so `cache-sim` always receives the `# SRC` map even if the ring buffer wraps.
   - Clear `srcHeaders` and `emittedSrcPcs` inside `clear()`.
3. **Keep `recordMemoryAccess(...)` unchanged**:
   `Memory.java` (line 1092) already calls `InstructionTrace.getInstance().recordMemoryAccess(type, address, length, value)` when `isActive()` is `true`, and already skips `Memory.inTextSegment(address)`.

---

## 3. Hook into `Simulator.java` (`src/rars/simulator/Simulator.java`)

Around lines 487–497:
```java
boolean traceEnabled = Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_ENABLED);
boolean traceCombined = traceEnabled && Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_ID_COMBINED);
boolean traceMemOnly = traceEnabled && !traceCombined && Globals.getSettings().getBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY);

if (traceCombined) {
    InstructionTrace.getInstance().recordFetch(pc, statement);
}
InstructionTrace.getInstance().setActive(traceMemOnly || traceCombined);
try {
    instruction.simulate(statement);
} finally {
    InstructionTrace.getInstance().setActive(false);
}
if (traceEnabled && !traceMemOnly && !traceCombined) {
    InstructionTrace.getInstance().record(pc, statement);
}
```
This guarantees:
1. `FETCH` is logged *before* `instruction.simulate(statement)`.
2. Every `READ`/`WRITE` performed by the instruction (including multi-element RVV loads/stores and `P`-extension pair accesses) is logged immediately after `FETCH`, in exact execution order.
3. If `instruction.simulate(...)` throws a trap/exception, `setActive(false)` is still restored in `finally`.

---

## 4. Update Trace Settings UI (`src/rars/venus/settings/SettingsTraceAction.java`)

Replace the single `Log only memory accesses` checkbox with a 3-choice radio group (or `JComboBox`) when `TRACE_ENABLED` is checked:
- **Instructions only** (`TRACE_MEMORY_ONLY = false`, `TRACE_ID_COMBINED = false`)
- **Memory accesses only** (`TRACE_MEMORY_ONLY = true`, `TRACE_ID_COMBINED = false`)
- **Instructions + Data (I+D for cache-sim)** (`TRACE_MEMORY_ONLY = false`, `TRACE_ID_COMBINED = true`)

---

## 5. Optional: Save Trace to File & CLI Export

- **GUI (`MessagesPane.java`)**: Add a **Save...** button next to **Clear** and **Copy** in the **Trace** tab to write `InstructionTrace.getInstance().getTraceText()` directly to a `.trace` file.
- **CLI**: Add a CLI option (e.g., `trace <out.trace>`) in `rars.Launch` to enable `TRACE_ENABLED` + `TRACE_ID_COMBINED` headlessly and write the trace to disk.

---

## 6. Verification

1. Run `./build-jar.sh` and `./test.sh` in `rars-vect` to verify existing trace tests (`checkInstructionTrace()`) still pass.
2. Generate a Combined I+D trace (e.g., from `examples/rvv/vec_add.s`) and open it in `cache-sim`:
   ```bash
   java -jar ../cache-sim/cache-sim.jar vec_add.trace
   ```
   Verify that the **Source Code (`# SRC`)** pane highlights each `.s` line and **Step Instr** / **Back Instr** group each `FETCH` with all its vector `READ`/`WRITE`s.
