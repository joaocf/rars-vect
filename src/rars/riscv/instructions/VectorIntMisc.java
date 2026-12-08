package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Integer Move and Merge instructions.
 */
public final class VectorIntMisc {
    private VectorIntMisc() {
    }

    public static class VMV_V_V extends BasicInstruction {
        public VMV_V_V() {
            super("vmv.v.v v1, v2", "Vector-to-vector move",
                    BasicInstructionFormat.R_FORMAT,
                    "010111 1 00000 sssss 000 fffff 1010111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs1 = ops[1];
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                VectorRegisterFile.setElement(vd, i, sew, VectorRegisterFile.getElementUnsigned(vs1, i, sew));
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMV_V_X extends BasicInstruction {
        public VMV_V_X() {
            super("vmv.v.x v1, t0", "Scalar-to-vector splat",
                    BasicInstructionFormat.R_FORMAT,
                    "010111 1 00000 sssss 100 fffff 1010111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            long val = RegisterFile.getValue(ops[1]);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                VectorRegisterFile.setElement(vd, i, sew, val);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMV_V_I extends BasicInstruction {
        public VMV_V_I() {
            super("vmv.v.i v1, -1", "Immediate-to-vector splat",
                    BasicInstructionFormat.I_FORMAT,
                    "010111 1 00000 sssss 011 fffff 1010111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            long simm5 = (ops[1] << 27) >> 27;
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                VectorRegisterFile.setElement(vd, i, sew, simm5);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMV_X_S extends BasicInstruction {
        public VMV_X_S() {
            super("vmv.x.s t0, v1", "Move vector element 0 to scalar register",
                    BasicInstructionFormat.R_FORMAT,
                    "010000 1 sssss 00000 010 fffff 1010111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int rd = ops[0], vs2 = ops[1];
            int sew = VectorRegisterFile.getSew();
            long val = VectorRegisterFile.getElementSigned(vs2, 0, sew);
            if (rd != 0) {
                RegisterFile.updateRegister(rd, (int) val);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMV_S_X extends BasicInstruction {
        public VMV_S_X() {
            super("vmv.s.x v1, t0", "Move scalar register to vector element 0",
                    BasicInstructionFormat.R_FORMAT,
                    "010000 1 00000 sssss 110 fffff 1010111");
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], rs1 = ops[1];
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vl > 0 && vstart == 0) {
                int sew = VectorRegisterFile.getSew();
                VectorRegisterFile.saveForBackStep(vd);
                VectorRegisterFile.setElement(vd, 0, sew, RegisterFile.getValue(rs1));
                VectorRegisterFile.notifyWrite(vd, 1);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    private static void simulateMerge(ProgramStatement statement, VectorArithBase.SrcType srcType) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        if (ops[3] != 0) {
            throw new SimulationException(statement, "vmerge mask register must be v0");
        }
        int vd = ops[0], vs2 = ops[1], src1 = ops[2];
        int vl = VectorRegisterFile.getVl();
        int vstart = VectorRegisterFile.getVstart();
        if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
        int sew = VectorRegisterFile.getSew();
        int numRegs = VectorRegisterFile.getNumRegsInGroup();
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

        long scalar = (srcType == VectorArithBase.SrcType.VX) ? RegisterFile.getValue(src1)
                : (srcType == VectorArithBase.SrcType.VI) ? ((src1 << 27) >> 27) : 0;

        for (int i = vstart; i < vl; i++) {
            long val = VectorRegisterFile.getMaskBit(0, i)
                    ? ((srcType == VectorArithBase.SrcType.VV) ? VectorRegisterFile.getElementUnsigned(src1, i, sew) : scalar)
                    : VectorRegisterFile.getElementUnsigned(vs2, i, sew);
            VectorRegisterFile.setElement(vd, i, sew, val);
        }
        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }

    public static class VMERGE_VVM extends BasicInstruction {
        public VMERGE_VVM() {
            super("vmerge.vvm v1, v2, v3, v0", "Vector merge (vvm)",
                    BasicInstructionFormat.R_FORMAT,
                    "010111 0 sssss ttttt 000 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            simulateMerge(statement, VectorArithBase.SrcType.VV);
        }
    }

    public static class VMERGE_VXM extends BasicInstruction {
        public VMERGE_VXM() {
            super("vmerge.vxm v1, v2, t0, v0", "Vector merge (vxm)",
                    BasicInstructionFormat.R_FORMAT,
                    "010111 0 sssss ttttt 100 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            simulateMerge(statement, VectorArithBase.SrcType.VX);
        }
    }

    public static class VMERGE_VIM extends BasicInstruction {
        public VMERGE_VIM() {
            super("vmerge.vim v1, v2, -1, v0", "Vector merge (vim)",
                    BasicInstructionFormat.I_FORMAT,
                    "010111 0 sssss ttttt 011 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            simulateMerge(statement, VectorArithBase.SrcType.VI);
        }
    }
}
