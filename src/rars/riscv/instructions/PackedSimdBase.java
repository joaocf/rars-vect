package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.RegisterFile;

/**
 * Shared helpers and base instruction classes for the RISC-V Packed SIMD (P) extension.
 */
public final class PackedSimdBase {
    private PackedSimdBase() {
    }

    public static long getPair(int reg) throws SimulationException {
        if ((reg & 1) != 0) {
            throw new SimulationException("Packed SIMD register pair must use an even register (got x" + reg + ")");
        }
        if (reg == 0) {
            return 0L;
        }
        long lo = RegisterFile.getValue(reg) & 0xFFFFFFFFL;
        long hi = RegisterFile.getValue(reg + 1) & 0xFFFFFFFFL;
        return (hi << 32) | lo;
    }

    public static void setPair(int reg, long value) throws SimulationException {
        if ((reg & 1) != 0) {
            throw new SimulationException("Packed SIMD register pair must use an even register (got x" + reg + ")");
        }
        if (reg == 0) {
            return;
        }
        RegisterFile.updateRegister(reg, (int) value);
        RegisterFile.updateRegister(reg + 1, (int) (value >>> 32));
    }

    public static long signExtend(long val, int width) {
        int shift = 64 - width;
        return (val << shift) >> shift;
    }

    public static long zeroExtend(long val, int width) {
        if (width >= 64) {
            return val;
        }
        return val & ((1L << width) - 1L);
    }

    public static long satSigned(long val, int width) {
        long max = (1L << (width - 1)) - 1L;
        long min = -(1L << (width - 1));
        if (val > max) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return max;
        }
        if (val < min) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return min;
        }
        return val;
    }

    public static long satUnsigned(long val, int width) {
        long max = (width >= 64) ? -1L : ((1L << width) - 1L);
        if (val < 0) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return 0L;
        }
        if (width < 64 && val > max) {
            ControlAndStatusRegisterFile.orRegister("vxsat", 1);
            return max;
        }
        return val;
    }

    public static long roundShiftRightSigned(long val, int shamt) {
        if (shamt <= 0) {
            return val;
        }
        long round = 1L << (shamt - 1);
        return (val + round) >> shamt;
    }

    public static long roundShiftRightUnsigned(long val, int shamt) {
        if (shamt <= 0) {
            return val;
        }
        long round = 1L << (shamt - 1);
        return (val + round) >>> shamt;
    }

    /**
     * Base class for 3-operand packed SIMD ALU instructions (single 32-bit or RV32 64-bit register pair).
     */
    public static abstract class PackedAlu3 extends BasicInstruction implements PackedSimdInstruction {
        protected final int elemWidth;
        protected final boolean rdPair;
        protected final boolean rs1Pair;
        protected final boolean rs2Pair;
        protected final boolean scalarRs2;

        protected PackedAlu3(String example, String description, String mask,
                             int elemWidth, boolean rdPair, boolean rs1Pair, boolean rs2Pair, boolean scalarRs2) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.elemWidth = elemWidth;
            this.rdPair = rdPair;
            this.rs1Pair = rs1Pair;
            this.rs2Pair = rs2Pair;
            this.scalarRs2 = scalarRs2;
        }

        protected abstract long computeLane(long a, long b);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int rd = ops[0];
            int rs1 = ops[1];
            int rs2 = ops[2];

            long v1 = rs1Pair ? getPair(rs1) : (RegisterFile.getValue(rs1) & 0xFFFFFFFFL);
            long v2 = rs2Pair ? getPair(rs2) : (RegisterFile.getValue(rs2) & 0xFFFFFFFFL);
            int lanes = (rdPair ? 64 : 32) / elemWidth;
            long laneMask = (elemWidth >= 64) ? -1L : ((1L << elemWidth) - 1L);

            long result = 0L;
            for (int i = 0; i < lanes; i++) {
                long a = (v1 >>> (i * elemWidth)) & laneMask;
                long b = scalarRs2 ? (v2 & laneMask) : ((v2 >>> (i * elemWidth)) & laneMask);
                long r = computeLane(a, b) & laneMask;
                result |= (r << (i * elemWidth));
            }

            if (rdPair) {
                setPair(rd, result);
            } else {
                RegisterFile.updateRegister(rd, (int) result);
            }
        }
    }

    /**
     * Base class for 2-operand packed SIMD instructions (rd, rs1).
     */
    public static abstract class PackedUnary2 extends BasicInstruction implements PackedSimdInstruction {
        protected final boolean rdPair;
        protected final boolean rs1Pair;

        protected PackedUnary2(String example, String description, String mask,
                               boolean rdPair, boolean rs1Pair) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.rdPair = rdPair;
            this.rs1Pair = rs1Pair;
        }

        protected abstract long compute(long v1);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int rd = ops[0];
            int rs1 = ops[1];
            long v1 = rs1Pair ? getPair(rs1) : (RegisterFile.getValue(rs1) & 0xFFFFFFFFL);
            long res = compute(v1);
            if (rdPair) {
                setPair(rd, res);
            } else {
                RegisterFile.updateRegister(rd, (int) res);
            }
        }
    }

    /**
     * Base class for packed SIMD shift/clip immediate instructions (rd, rs1, imm).
     */
    public static abstract class PackedShiftImm extends BasicInstruction implements PackedSimdInstruction {
        protected final int elemWidth;
        protected final boolean rdPair;
        protected final boolean rs1Pair;
        protected final int immMask;

        protected PackedShiftImm(String example, String description, String mask,
                                 int elemWidth, boolean rdPair, boolean rs1Pair, int immMask) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.elemWidth = elemWidth;
            this.rdPair = rdPair;
            this.rs1Pair = rs1Pair;
            this.immMask = immMask;
        }

        protected abstract long computeLane(long a, int imm);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int rd = ops[0];
            int rs1 = ops[1];
            int imm = ops[2] & immMask;
            long v1 = rs1Pair ? getPair(rs1) : (RegisterFile.getValue(rs1) & 0xFFFFFFFFL);
            int lanes = (rdPair ? 64 : 32) / elemWidth;
            long laneMask = (elemWidth >= 64) ? -1L : ((1L << elemWidth) - 1L);

            long result = 0L;
            for (int i = 0; i < lanes; i++) {
                long a = (v1 >>> (i * elemWidth)) & laneMask;
                long r = computeLane(a, imm) & laneMask;
                result |= (r << (i * elemWidth));
            }
            if (rdPair) {
                setPair(rd, result);
            } else {
                RegisterFile.updateRegister(rd, (int) result);
            }
        }
    }

    /**
     * Base class for packed load immediate instructions (rd, imm).
     */
    public static abstract class PackedLoadImm extends BasicInstruction implements PackedSimdInstruction {
        protected final boolean rdPair;

        protected PackedLoadImm(String example, String description, String mask, boolean rdPair) {
            super(example, description, BasicInstructionFormat.I_FORMAT, mask);
            this.rdPair = rdPair;
        }

        protected abstract long computeValue(int rawImm);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            int[] ops = statement.getOperands();
            int rd = ops[0];
            int imm = ops[1];
            long res = computeValue(imm);
            if (rdPair) {
                setPair(rd, res);
            } else {
                RegisterFile.updateRegister(rd, (int) res);
            }
        }
    }
}
