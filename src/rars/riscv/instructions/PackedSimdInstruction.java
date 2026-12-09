package rars.riscv.instructions;

/**
 * Marker interface for RISC-V Packed SIMD (P) extension instructions.
 * Classes implementing this interface are only registered in InstructionSet
 * when {@link rars.riscv.InstructionSet#pExt} is enabled.
 */
public interface PackedSimdInstruction {
}
