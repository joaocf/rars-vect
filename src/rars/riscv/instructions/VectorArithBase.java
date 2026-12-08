package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * Abstract base classes for RVV integer arithmetic, comparison, and MAC instructions.
 */
public final class VectorArithBase {
    private VectorArithBase() {
    }

    public enum SrcType { VV, VX, VI }

    public abstract static class IntArith extends BasicInstruction {
        protected final SrcType srcType;
        protected final boolean isCompare;
        protected final boolean isSigned;

        protected IntArith(String example, String description, String mask,
                           SrcType srcType, boolean isCompare, boolean isSigned) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.srcType = srcType;
            this.isCompare = isCompare;
            this.isSigned = isSigned;
        }

        protected abstract long compute(long vs2Val, long src1Val, int sew);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int vs2 = ops[1];
            int src1Op = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) {
                VectorRegisterFile.clearVstart();
                return;
            }

            int sew = VectorRegisterFile.getSew();
            int numRegs = isCompare ? 1 : VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            long scalarVal = 0;
            if (srcType == SrcType.VX) {
                long raw = RegisterFile.getValue(src1Op);
                scalarVal = isSigned ? signExtend(raw, sew) : maskSew(raw, sew);
            } else if (srcType == SrcType.VI) {
                long simm5 = (src1Op << 27) >> 27;
                scalarVal = isSigned ? simm5 : maskSew(simm5, sew);
            }

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                long a = isSigned
                        ? VectorRegisterFile.getElementSigned(vs2, i, sew)
                        : VectorRegisterFile.getElementUnsigned(vs2, i, sew);
                long b;
                if (srcType == SrcType.VV) {
                    b = isSigned
                            ? VectorRegisterFile.getElementSigned(src1Op, i, sew)
                            : VectorRegisterFile.getElementUnsigned(src1Op, i, sew);
                } else {
                    b = scalarVal;
                }
                long res = compute(a, b, sew);
                if (isCompare) {
                    VectorRegisterFile.setMaskBit(vd, i, res != 0);
                } else {
                    VectorRegisterFile.setElement(vd, i, sew, res);
                }
            }

            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public abstract static class IntMac extends BasicInstruction {
        protected final boolean isVx;

        protected IntMac(String example, String description, String mask, boolean isVx) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
            this.isVx = isVx;
        }

        protected abstract long compute(long src1Val, long vs2Val, long vdVal, int sew);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int src1Op = ops[1]; // vs1 or rs1
            int vs2 = ops[2];
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) {
                VectorRegisterFile.clearVstart();
                return;
            }

            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

            long scalarVal = isVx ? signExtend(RegisterFile.getValue(src1Op), sew) : 0;

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                long s1 = isVx ? scalarVal : VectorRegisterFile.getElementSigned(src1Op, i, sew);
                long s2 = VectorRegisterFile.getElementSigned(vs2, i, sew);
                long d = VectorRegisterFile.getElementSigned(vd, i, sew);
                long res = compute(s1, s2, d, sew);
                VectorRegisterFile.setElement(vd, i, sew, res);
            }

            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static long maskSew(long val, int sew) {
        switch (sew) {
            case 8: return val & 0xFFL;
            case 16: return val & 0xFFFFL;
            case 32: return val & 0xFFFFFFFFL;
            default: return val;
        }
    }

    public static long signExtend(long val, int sew) {
        switch (sew) {
            case 8: return (byte) val;
            case 16: return (short) val;
            case 32: return (int) val;
            default: return val;
        }
    }

    public static int shiftMask(int sew) {
        return sew - 1;
    }
}
