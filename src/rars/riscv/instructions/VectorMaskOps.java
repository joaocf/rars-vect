package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Vector Mask-Register instructions.
 */
public final class VectorMaskOps {
    private VectorMaskOps() {
    }

    public abstract static class MaskLogic extends BasicInstruction {
        protected MaskLogic(String example, String description, String mask) {
            super(example, description, BasicInstructionFormat.R_FORMAT, mask);
        }

        protected abstract boolean op(boolean a, boolean b);

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1], vs1 = ops[2];
            int vl = VectorRegisterFile.getVl();
            VectorRegisterFile.saveForBackStep(vd);
            for (int i = 0; i < vl; i++) {
                boolean a = VectorRegisterFile.getMaskBit(vs2, i);
                boolean b = VectorRegisterFile.getMaskBit(vs1, i);
                VectorRegisterFile.setMaskBit(vd, i, op(a, b));
            }
            VectorRegisterFile.notifyWrite(vd, 1);
            VectorRegisterFile.clearVstart();
        }
    }

    public static class VMAND_MM extends MaskLogic {
        public VMAND_MM() { super("vmand.mm v1, v2, v3", "Mask logical AND", "011001 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a && b; }
    }
    public static class VMNAND_MM extends MaskLogic {
        public VMNAND_MM() { super("vmnand.mm v1, v2, v3", "Mask logical NAND", "011101 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return !(a && b); }
    }
    public static class VMANDN_MM extends MaskLogic {
        public VMANDN_MM() { super("vmandn.mm v1, v2, v3", "Mask logical AND-NOT", "011000 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a && !b; }
    }
    public static class VMXOR_MM extends MaskLogic {
        public VMXOR_MM() { super("vmxor.mm v1, v2, v3", "Mask logical XOR", "011011 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a ^ b; }
    }
    public static class VMOR_MM extends MaskLogic {
        public VMOR_MM() { super("vmor.mm v1, v2, v3", "Mask logical OR", "011010 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a || b; }
    }
    public static class VMNOR_MM extends MaskLogic {
        public VMNOR_MM() { super("vmnor.mm v1, v2, v3", "Mask logical NOR", "011110 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return !(a || b); }
    }
    public static class VMORN_MM extends MaskLogic {
        public VMORN_MM() { super("vmorn.mm v1, v2, v3", "Mask logical OR-NOT", "011100 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a || !b; }
    }
    public static class VMXNOR_MM extends MaskLogic {
        public VMXNOR_MM() { super("vmxnor.mm v1, v2, v3", "Mask logical XNOR", "011111 1 sssss ttttt 010 fffff 1010111"); }
        @Override protected boolean op(boolean a, boolean b) { return a == b; }
    }

    // --- vcpop.m & vfirst.m ---
    public static class VCPOP_M extends BasicInstruction {
        public VCPOP_M() { this(false); }
        protected VCPOP_M(boolean m) {
            super(m ? "vcpop.m t0, v1, v0.t" : "vcpop.m t0, v1", "Vector mask population count",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010000 0 sssss 10000 010 fffff 1010111" : "010000 1 sssss 10000 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int count = 0;
            for (int i = 0; i < vl; i++) {
                if ((!masked || VectorRegisterFile.getMaskBit(0, i)) && VectorRegisterFile.getMaskBit(ops[1], i)) {
                    count++;
                }
            }
            if (ops[0] != 0) RegisterFile.updateRegister(ops[0], count);
            VectorRegisterFile.clearVstart();
        }
        public static class Masked extends VCPOP_M { public Masked() { super(true); } }
    }

    public static class VFIRST_M extends BasicInstruction {
        public VFIRST_M() { this(false); }
        protected VFIRST_M(boolean m) {
            super(m ? "vfirst.m t0, v1, v0.t" : "vfirst.m t0, v1", "Find first set mask bit",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010000 0 sssss 10001 010 fffff 1010111" : "010000 1 sssss 10001 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int first = -1;
            for (int i = 0; i < vl; i++) {
                if ((!masked || VectorRegisterFile.getMaskBit(0, i)) && VectorRegisterFile.getMaskBit(ops[1], i)) {
                    first = i;
                    break;
                }
            }
            if (ops[0] != 0) RegisterFile.updateRegister(ops[0], first);
            VectorRegisterFile.clearVstart();
        }
        public static class Masked extends VFIRST_M { public Masked() { super(true); } }
    }

    // --- vmsbf.m, vmsif.m, vmsof.m ---
    private static void simulateSetBefore(ProgramStatement statement, boolean includeFirst, boolean onlyFirst) throws SimulationException {
        VectorMemoryHelper.checkValidVtype(statement);
        int[] ops = statement.getOperands();
        int vd = ops[0], vs2 = ops[1];
        boolean masked = VectorMemoryHelper.isMasked(statement);
        int vl = VectorRegisterFile.getVl();
        VectorRegisterFile.saveForBackStep(vd);
        boolean found = false;
        for (int i = 0; i < vl; i++) {
            if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                continue;
            }
            boolean bit = VectorRegisterFile.getMaskBit(vs2, i);
            if (!found && bit) {
                found = true;
                VectorRegisterFile.setMaskBit(vd, i, includeFirst || onlyFirst);
            } else {
                VectorRegisterFile.setMaskBit(vd, i, !onlyFirst && !found);
            }
        }
        VectorRegisterFile.notifyWrite(vd, 1);
        VectorRegisterFile.clearVstart();
    }

    public static class VMSBF_M extends BasicInstruction {
        public VMSBF_M() { this(false); }
        protected VMSBF_M(boolean m) {
            super(m ? "vmsbf.m v1, v2, v0.t" : "vmsbf.m v1, v2", "Set-before-first mask bit",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010100 0 sssss 00001 010 fffff 1010111" : "010100 1 sssss 00001 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSetBefore(s, false, false); }
        public static class Masked extends VMSBF_M { public Masked() { super(true); } }
    }

    public static class VMSIF_M extends BasicInstruction {
        public VMSIF_M() { this(false); }
        protected VMSIF_M(boolean m) {
            super(m ? "vmsif.m v1, v2, v0.t" : "vmsif.m v1, v2", "Set-including-first mask bit",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010100 0 sssss 00011 010 fffff 1010111" : "010100 1 sssss 00011 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSetBefore(s, true, false); }
        public static class Masked extends VMSIF_M { public Masked() { super(true); } }
    }

    public static class VMSOF_M extends BasicInstruction {
        public VMSOF_M() { this(false); }
        protected VMSOF_M(boolean m) {
            super(m ? "vmsof.m v1, v2, v0.t" : "vmsof.m v1, v2", "Set-only-first mask bit",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010100 0 sssss 00010 010 fffff 1010111" : "010100 1 sssss 00010 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement s) throws SimulationException { simulateSetBefore(s, false, true); }
        public static class Masked extends VMSOF_M { public Masked() { super(true); } }
    }

    // --- viota.m & vid.v ---
    public static class VIOTA_M extends BasicInstruction {
        public VIOTA_M() { this(false); }
        protected VIOTA_M(boolean m) {
            super(m ? "viota.m v1, v2, v0.t" : "viota.m v1, v2", "Vector iota",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010100 0 sssss 10000 010 fffff 1010111" : "010100 1 sssss 10000 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0], vs2 = ops[1];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            int acc = 0;
            for (int i = 0; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                VectorRegisterFile.setElement(vd, i, sew, acc);
                if (VectorRegisterFile.getMaskBit(vs2, i)) {
                    acc++;
                }
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
        public static class Masked extends VIOTA_M { public Masked() { super(true); } }
    }

    public static class VID_V extends BasicInstruction {
        public VID_V() { this(false); }
        protected VID_V(boolean m) {
            super(m ? "vid.v v1, v0.t" : "vid.v v1", "Vector element index",
                    BasicInstructionFormat.R_FORMAT,
                    m ? "010100 0 00000 10001 010 fffff 1010111" : "010100 1 00000 10001 010 fffff 1010111");
        }
        @Override public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            boolean masked = VectorMemoryHelper.isMasked(statement);
            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }
            int sew = VectorRegisterFile.getSew();
            int numRegs = VectorRegisterFile.getNumRegsInGroup();
            VectorRegisterFile.saveGroupForBackStep(vd, numRegs);
            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                VectorRegisterFile.setElement(vd, i, sew, i);
            }
            VectorRegisterFile.notifyWrite(vd, numRegs);
            VectorRegisterFile.clearVstart();
        }
        public static class Masked extends VID_V { public Masked() { super(true); } }
    }
}
