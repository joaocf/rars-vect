package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.ControlAndStatusRegisterFile;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * RVV 1.0 Segment Load instructions (nf = 2..8, unit-stride, fault-only-first, strided, indexed).
 */
public final class VectorSegmentLoads {
    private VectorSegmentLoads() {
    }

    public enum SegMode { UNIT, FF, STRIDED, INDEXED }

    private static String nfBits(int nf) {
        return String.format("%3s", Integer.toBinaryString(nf - 1)).replace(' ', '0');
    }

    private static String widthBits(int eew) {
        return eew == 8 ? "000" : (eew == 16 ? "101" : "110");
    }

    private static String buildMask(int nf, int eew, SegMode mode, boolean ordered, boolean masked) {
        String vm = masked ? "0" : "1";
        String w = widthBits(eew);
        String n = nfBits(nf);
        switch (mode) {
            case UNIT:    return n + "000" + vm + "00000 sssss " + w + " fffff 0000111";
            case FF:      return n + "000" + vm + "10000 sssss " + w + " fffff 0000111";
            case STRIDED: return n + "010" + vm + "ttttt sssss " + w + " fffff 0000111";
            case INDEXED: return n + (ordered ? "011" : "001") + vm + "ttttt sssss " + w + " fffff 0000111";
            default: throw new IllegalArgumentException();
        }
    }

    public abstract static class SegLoad extends BasicInstruction {
        private final int nf;
        private final int eew;
        private final SegMode mode;

        protected SegLoad(int nf, int eew, SegMode mode, boolean ordered, boolean masked) {
            super(exampleStr(nf, eew, mode, ordered, masked),
                    "Segment vector load (nf=" + nf + ", e" + eew + ")",
                    BasicInstructionFormat.I_FORMAT,
                    buildMask(nf, eew, mode, ordered, masked));
            this.nf = nf;
            this.eew = eew;
            this.mode = mode;
        }

        private static String exampleStr(int nf, int eew, SegMode mode, boolean ordered, boolean masked) {
            String m = masked ? ", v0.t" : "";
            switch (mode) {
                case UNIT:    return "vlseg" + nf + "e" + eew + ".v v1, (t0)" + m;
                case FF:      return "vlseg" + nf + "e" + eew + "ff.v v1, (t0)" + m;
                case STRIDED: return "vlsseg" + nf + "e" + eew + ".v v1, (t0), t1" + m;
                case INDEXED: return (ordered ? "vloxseg" : "vluxseg") + nf + "ei" + eew + ".v v1, (t0), v2" + m;
                default: throw new IllegalArgumentException();
            }
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vd = ops[0];
            int baseAddr = RegisterFile.getValue(ops[1]);
            boolean masked = VectorMemoryHelper.isMasked(statement);

            int vl = VectorRegisterFile.getVl();
            int vstart = VectorRegisterFile.getVstart();
            if (vstart >= vl) { VectorRegisterFile.clearVstart(); return; }

            int sew = VectorRegisterFile.getSew();
            int dataEew = (mode == SegMode.INDEXED) ? sew : eew;
            int stepBytes = dataEew >>> 3;
            int emulRegs = (mode == SegMode.INDEXED) ? VectorRegisterFile.getNumRegsInGroup() : VectorMemoryHelper.numRegsForEew(eew);
            int stride = (mode == SegMode.STRIDED) ? RegisterFile.getValue(ops[2]) : (nf * stepBytes);
            int vs2 = (mode == SegMode.INDEXED) ? ops[2] : 0;

            VectorRegisterFile.saveGroupForBackStep(vd, nf * emulRegs);

            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                int elemBase = (mode == SegMode.INDEXED)
                        ? (baseAddr + (int) VectorRegisterFile.getElementUnsigned(vs2, i, eew))
                        : (baseAddr + i * stride);
                for (int f = 0; f < nf; f++) {
                    try {
                        long val = VectorMemoryHelper.readElement(elemBase + f * stepBytes, dataEew);
                        VectorRegisterFile.setElement(vd + f * emulRegs, i, dataEew, val);
                    } catch (AddressErrorException e) {
                        if (mode == SegMode.FF && i > vstart) {
                            ControlAndStatusRegisterFile.updateRegisterBackdoor("vl", i & 0xFFFFFFFFL);
                            VectorRegisterFile.notifyWrite(vd, nf * emulRegs);
                            VectorRegisterFile.clearVstart();
                            return;
                        }
                        throw new SimulationException(statement, e);
                    }
                }
            }
            VectorRegisterFile.notifyWrite(vd, nf * emulRegs);
            VectorRegisterFile.clearVstart();
        }
    }

    // Unit-stride segment loads (nf=2..8, e8/e16/e32)
    public static class VLSEG2E8 extends SegLoad { public VLSEG2E8() { this(false); } protected VLSEG2E8(boolean m) { super(2, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG2E8 { public Masked() { super(true); } } }
    public static class VLSEG3E8 extends SegLoad { public VLSEG3E8() { this(false); } protected VLSEG3E8(boolean m) { super(3, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG3E8 { public Masked() { super(true); } } }
    public static class VLSEG4E8 extends SegLoad { public VLSEG4E8() { this(false); } protected VLSEG4E8(boolean m) { super(4, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG4E8 { public Masked() { super(true); } } }
    public static class VLSEG5E8 extends SegLoad { public VLSEG5E8() { this(false); } protected VLSEG5E8(boolean m) { super(5, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG5E8 { public Masked() { super(true); } } }
    public static class VLSEG6E8 extends SegLoad { public VLSEG6E8() { this(false); } protected VLSEG6E8(boolean m) { super(6, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG6E8 { public Masked() { super(true); } } }
    public static class VLSEG7E8 extends SegLoad { public VLSEG7E8() { this(false); } protected VLSEG7E8(boolean m) { super(7, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG7E8 { public Masked() { super(true); } } }
    public static class VLSEG8E8 extends SegLoad { public VLSEG8E8() { this(false); } protected VLSEG8E8(boolean m) { super(8, 8, SegMode.UNIT, false, m); } public static class Masked extends VLSEG8E8 { public Masked() { super(true); } } }

    public static class VLSEG2E16 extends SegLoad { public VLSEG2E16() { this(false); } protected VLSEG2E16(boolean m) { super(2, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG2E16 { public Masked() { super(true); } } }
    public static class VLSEG3E16 extends SegLoad { public VLSEG3E16() { this(false); } protected VLSEG3E16(boolean m) { super(3, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG3E16 { public Masked() { super(true); } } }
    public static class VLSEG4E16 extends SegLoad { public VLSEG4E16() { this(false); } protected VLSEG4E16(boolean m) { super(4, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG4E16 { public Masked() { super(true); } } }
    public static class VLSEG5E16 extends SegLoad { public VLSEG5E16() { this(false); } protected VLSEG5E16(boolean m) { super(5, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG5E16 { public Masked() { super(true); } } }
    public static class VLSEG6E16 extends SegLoad { public VLSEG6E16() { this(false); } protected VLSEG6E16(boolean m) { super(6, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG6E16 { public Masked() { super(true); } } }
    public static class VLSEG7E16 extends SegLoad { public VLSEG7E16() { this(false); } protected VLSEG7E16(boolean m) { super(7, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG7E16 { public Masked() { super(true); } } }
    public static class VLSEG8E16 extends SegLoad { public VLSEG8E16() { this(false); } protected VLSEG8E16(boolean m) { super(8, 16, SegMode.UNIT, false, m); } public static class Masked extends VLSEG8E16 { public Masked() { super(true); } } }

    public static class VLSEG2E32 extends SegLoad { public VLSEG2E32() { this(false); } protected VLSEG2E32(boolean m) { super(2, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG2E32 { public Masked() { super(true); } } }
    public static class VLSEG3E32 extends SegLoad { public VLSEG3E32() { this(false); } protected VLSEG3E32(boolean m) { super(3, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG3E32 { public Masked() { super(true); } } }
    public static class VLSEG4E32 extends SegLoad { public VLSEG4E32() { this(false); } protected VLSEG4E32(boolean m) { super(4, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG4E32 { public Masked() { super(true); } } }
    public static class VLSEG5E32 extends SegLoad { public VLSEG5E32() { this(false); } protected VLSEG5E32(boolean m) { super(5, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG5E32 { public Masked() { super(true); } } }
    public static class VLSEG6E32 extends SegLoad { public VLSEG6E32() { this(false); } protected VLSEG6E32(boolean m) { super(6, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG6E32 { public Masked() { super(true); } } }
    public static class VLSEG7E32 extends SegLoad { public VLSEG7E32() { this(false); } protected VLSEG7E32(boolean m) { super(7, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG7E32 { public Masked() { super(true); } } }
    public static class VLSEG8E32 extends SegLoad { public VLSEG8E32() { this(false); } protected VLSEG8E32(boolean m) { super(8, 32, SegMode.UNIT, false, m); } public static class Masked extends VLSEG8E32 { public Masked() { super(true); } } }

    // Fault-only-first segment loads
    public static class VLSEG2E8FF extends SegLoad { public VLSEG2E8FF() { this(false); } protected VLSEG2E8FF(boolean m) { super(2, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG2E8FF { public Masked() { super(true); } } }
    public static class VLSEG3E8FF extends SegLoad { public VLSEG3E8FF() { this(false); } protected VLSEG3E8FF(boolean m) { super(3, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG3E8FF { public Masked() { super(true); } } }
    public static class VLSEG4E8FF extends SegLoad { public VLSEG4E8FF() { this(false); } protected VLSEG4E8FF(boolean m) { super(4, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG4E8FF { public Masked() { super(true); } } }
    public static class VLSEG5E8FF extends SegLoad { public VLSEG5E8FF() { this(false); } protected VLSEG5E8FF(boolean m) { super(5, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG5E8FF { public Masked() { super(true); } } }
    public static class VLSEG6E8FF extends SegLoad { public VLSEG6E8FF() { this(false); } protected VLSEG6E8FF(boolean m) { super(6, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG6E8FF { public Masked() { super(true); } } }
    public static class VLSEG7E8FF extends SegLoad { public VLSEG7E8FF() { this(false); } protected VLSEG7E8FF(boolean m) { super(7, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG7E8FF { public Masked() { super(true); } } }
    public static class VLSEG8E8FF extends SegLoad { public VLSEG8E8FF() { this(false); } protected VLSEG8E8FF(boolean m) { super(8, 8, SegMode.FF, false, m); } public static class Masked extends VLSEG8E8FF { public Masked() { super(true); } } }

    public static class VLSEG2E16FF extends SegLoad { public VLSEG2E16FF() { this(false); } protected VLSEG2E16FF(boolean m) { super(2, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG2E16FF { public Masked() { super(true); } } }
    public static class VLSEG3E16FF extends SegLoad { public VLSEG3E16FF() { this(false); } protected VLSEG3E16FF(boolean m) { super(3, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG3E16FF { public Masked() { super(true); } } }
    public static class VLSEG4E16FF extends SegLoad { public VLSEG4E16FF() { this(false); } protected VLSEG4E16FF(boolean m) { super(4, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG4E16FF { public Masked() { super(true); } } }
    public static class VLSEG5E16FF extends SegLoad { public VLSEG5E16FF() { this(false); } protected VLSEG5E16FF(boolean m) { super(5, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG5E16FF { public Masked() { super(true); } } }
    public static class VLSEG6E16FF extends SegLoad { public VLSEG6E16FF() { this(false); } protected VLSEG6E16FF(boolean m) { super(6, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG6E16FF { public Masked() { super(true); } } }
    public static class VLSEG7E16FF extends SegLoad { public VLSEG7E16FF() { this(false); } protected VLSEG7E16FF(boolean m) { super(7, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG7E16FF { public Masked() { super(true); } } }
    public static class VLSEG8E16FF extends SegLoad { public VLSEG8E16FF() { this(false); } protected VLSEG8E16FF(boolean m) { super(8, 16, SegMode.FF, false, m); } public static class Masked extends VLSEG8E16FF { public Masked() { super(true); } } }

    public static class VLSEG2E32FF extends SegLoad { public VLSEG2E32FF() { this(false); } protected VLSEG2E32FF(boolean m) { super(2, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG2E32FF { public Masked() { super(true); } } }
    public static class VLSEG3E32FF extends SegLoad { public VLSEG3E32FF() { this(false); } protected VLSEG3E32FF(boolean m) { super(3, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG3E32FF { public Masked() { super(true); } } }
    public static class VLSEG4E32FF extends SegLoad { public VLSEG4E32FF() { this(false); } protected VLSEG4E32FF(boolean m) { super(4, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG4E32FF { public Masked() { super(true); } } }
    public static class VLSEG5E32FF extends SegLoad { public VLSEG5E32FF() { this(false); } protected VLSEG5E32FF(boolean m) { super(5, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG5E32FF { public Masked() { super(true); } } }
    public static class VLSEG6E32FF extends SegLoad { public VLSEG6E32FF() { this(false); } protected VLSEG6E32FF(boolean m) { super(6, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG6E32FF { public Masked() { super(true); } } }
    public static class VLSEG7E32FF extends SegLoad { public VLSEG7E32FF() { this(false); } protected VLSEG7E32FF(boolean m) { super(7, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG7E32FF { public Masked() { super(true); } } }
    public static class VLSEG8E32FF extends SegLoad { public VLSEG8E32FF() { this(false); } protected VLSEG8E32FF(boolean m) { super(8, 32, SegMode.FF, false, m); } public static class Masked extends VLSEG8E32FF { public Masked() { super(true); } } }

    // Strided segment loads
    public static class VLSSEG2E8 extends SegLoad { public VLSSEG2E8() { this(false); } protected VLSSEG2E8(boolean m) { super(2, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG2E8 { public Masked() { super(true); } } }
    public static class VLSSEG3E8 extends SegLoad { public VLSSEG3E8() { this(false); } protected VLSSEG3E8(boolean m) { super(3, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG3E8 { public Masked() { super(true); } } }
    public static class VLSSEG4E8 extends SegLoad { public VLSSEG4E8() { this(false); } protected VLSSEG4E8(boolean m) { super(4, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG4E8 { public Masked() { super(true); } } }
    public static class VLSSEG5E8 extends SegLoad { public VLSSEG5E8() { this(false); } protected VLSSEG5E8(boolean m) { super(5, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG5E8 { public Masked() { super(true); } } }
    public static class VLSSEG6E8 extends SegLoad { public VLSSEG6E8() { this(false); } protected VLSSEG6E8(boolean m) { super(6, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG6E8 { public Masked() { super(true); } } }
    public static class VLSSEG7E8 extends SegLoad { public VLSSEG7E8() { this(false); } protected VLSSEG7E8(boolean m) { super(7, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG7E8 { public Masked() { super(true); } } }
    public static class VLSSEG8E8 extends SegLoad { public VLSSEG8E8() { this(false); } protected VLSSEG8E8(boolean m) { super(8, 8, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG8E8 { public Masked() { super(true); } } }

    public static class VLSSEG2E16 extends SegLoad { public VLSSEG2E16() { this(false); } protected VLSSEG2E16(boolean m) { super(2, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG2E16 { public Masked() { super(true); } } }
    public static class VLSSEG3E16 extends SegLoad { public VLSSEG3E16() { this(false); } protected VLSSEG3E16(boolean m) { super(3, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG3E16 { public Masked() { super(true); } } }
    public static class VLSSEG4E16 extends SegLoad { public VLSSEG4E16() { this(false); } protected VLSSEG4E16(boolean m) { super(4, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG4E16 { public Masked() { super(true); } } }
    public static class VLSSEG5E16 extends SegLoad { public VLSSEG5E16() { this(false); } protected VLSSEG5E16(boolean m) { super(5, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG5E16 { public Masked() { super(true); } } }
    public static class VLSSEG6E16 extends SegLoad { public VLSSEG6E16() { this(false); } protected VLSSEG6E16(boolean m) { super(6, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG6E16 { public Masked() { super(true); } } }
    public static class VLSSEG7E16 extends SegLoad { public VLSSEG7E16() { this(false); } protected VLSSEG7E16(boolean m) { super(7, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG7E16 { public Masked() { super(true); } } }
    public static class VLSSEG8E16 extends SegLoad { public VLSSEG8E16() { this(false); } protected VLSSEG8E16(boolean m) { super(8, 16, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG8E16 { public Masked() { super(true); } } }

    public static class VLSSEG2E32 extends SegLoad { public VLSSEG2E32() { this(false); } protected VLSSEG2E32(boolean m) { super(2, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG2E32 { public Masked() { super(true); } } }
    public static class VLSSEG3E32 extends SegLoad { public VLSSEG3E32() { this(false); } protected VLSSEG3E32(boolean m) { super(3, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG3E32 { public Masked() { super(true); } } }
    public static class VLSSEG4E32 extends SegLoad { public VLSSEG4E32() { this(false); } protected VLSSEG4E32(boolean m) { super(4, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG4E32 { public Masked() { super(true); } } }
    public static class VLSSEG5E32 extends SegLoad { public VLSSEG5E32() { this(false); } protected VLSSEG5E32(boolean m) { super(5, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG5E32 { public Masked() { super(true); } } }
    public static class VLSSEG6E32 extends SegLoad { public VLSSEG6E32() { this(false); } protected VLSSEG6E32(boolean m) { super(6, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG6E32 { public Masked() { super(true); } } }
    public static class VLSSEG7E32 extends SegLoad { public VLSSEG7E32() { this(false); } protected VLSSEG7E32(boolean m) { super(7, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG7E32 { public Masked() { super(true); } } }
    public static class VLSSEG8E32 extends SegLoad { public VLSSEG8E32() { this(false); } protected VLSSEG8E32(boolean m) { super(8, 32, SegMode.STRIDED, false, m); } public static class Masked extends VLSSEG8E32 { public Masked() { super(true); } } }

    // Indexed unordered segment loads
    public static class VLUXSEG2EI8 extends SegLoad { public VLUXSEG2EI8() { this(false); } protected VLUXSEG2EI8(boolean m) { super(2, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG2EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG3EI8 extends SegLoad { public VLUXSEG3EI8() { this(false); } protected VLUXSEG3EI8(boolean m) { super(3, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG3EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG4EI8 extends SegLoad { public VLUXSEG4EI8() { this(false); } protected VLUXSEG4EI8(boolean m) { super(4, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG4EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG5EI8 extends SegLoad { public VLUXSEG5EI8() { this(false); } protected VLUXSEG5EI8(boolean m) { super(5, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG5EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG6EI8 extends SegLoad { public VLUXSEG6EI8() { this(false); } protected VLUXSEG6EI8(boolean m) { super(6, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG6EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG7EI8 extends SegLoad { public VLUXSEG7EI8() { this(false); } protected VLUXSEG7EI8(boolean m) { super(7, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG7EI8 { public Masked() { super(true); } } }
    public static class VLUXSEG8EI8 extends SegLoad { public VLUXSEG8EI8() { this(false); } protected VLUXSEG8EI8(boolean m) { super(8, 8, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG8EI8 { public Masked() { super(true); } } }

    public static class VLUXSEG2EI16 extends SegLoad { public VLUXSEG2EI16() { this(false); } protected VLUXSEG2EI16(boolean m) { super(2, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG2EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG3EI16 extends SegLoad { public VLUXSEG3EI16() { this(false); } protected VLUXSEG3EI16(boolean m) { super(3, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG3EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG4EI16 extends SegLoad { public VLUXSEG4EI16() { this(false); } protected VLUXSEG4EI16(boolean m) { super(4, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG4EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG5EI16 extends SegLoad { public VLUXSEG5EI16() { this(false); } protected VLUXSEG5EI16(boolean m) { super(5, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG5EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG6EI16 extends SegLoad { public VLUXSEG6EI16() { this(false); } protected VLUXSEG6EI16(boolean m) { super(6, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG6EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG7EI16 extends SegLoad { public VLUXSEG7EI16() { this(false); } protected VLUXSEG7EI16(boolean m) { super(7, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG7EI16 { public Masked() { super(true); } } }
    public static class VLUXSEG8EI16 extends SegLoad { public VLUXSEG8EI16() { this(false); } protected VLUXSEG8EI16(boolean m) { super(8, 16, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG8EI16 { public Masked() { super(true); } } }

    public static class VLUXSEG2EI32 extends SegLoad { public VLUXSEG2EI32() { this(false); } protected VLUXSEG2EI32(boolean m) { super(2, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG2EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG3EI32 extends SegLoad { public VLUXSEG3EI32() { this(false); } protected VLUXSEG3EI32(boolean m) { super(3, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG3EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG4EI32 extends SegLoad { public VLUXSEG4EI32() { this(false); } protected VLUXSEG4EI32(boolean m) { super(4, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG4EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG5EI32 extends SegLoad { public VLUXSEG5EI32() { this(false); } protected VLUXSEG5EI32(boolean m) { super(5, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG5EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG6EI32 extends SegLoad { public VLUXSEG6EI32() { this(false); } protected VLUXSEG6EI32(boolean m) { super(6, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG6EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG7EI32 extends SegLoad { public VLUXSEG7EI32() { this(false); } protected VLUXSEG7EI32(boolean m) { super(7, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG7EI32 { public Masked() { super(true); } } }
    public static class VLUXSEG8EI32 extends SegLoad { public VLUXSEG8EI32() { this(false); } protected VLUXSEG8EI32(boolean m) { super(8, 32, SegMode.INDEXED, false, m); } public static class Masked extends VLUXSEG8EI32 { public Masked() { super(true); } } }

    // Indexed ordered segment loads
    public static class VLOXSEG2EI8 extends SegLoad { public VLOXSEG2EI8() { this(false); } protected VLOXSEG2EI8(boolean m) { super(2, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG2EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG3EI8 extends SegLoad { public VLOXSEG3EI8() { this(false); } protected VLOXSEG3EI8(boolean m) { super(3, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG3EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG4EI8 extends SegLoad { public VLOXSEG4EI8() { this(false); } protected VLOXSEG4EI8(boolean m) { super(4, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG4EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG5EI8 extends SegLoad { public VLOXSEG5EI8() { this(false); } protected VLOXSEG5EI8(boolean m) { super(5, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG5EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG6EI8 extends SegLoad { public VLOXSEG6EI8() { this(false); } protected VLOXSEG6EI8(boolean m) { super(6, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG6EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG7EI8 extends SegLoad { public VLOXSEG7EI8() { this(false); } protected VLOXSEG7EI8(boolean m) { super(7, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG7EI8 { public Masked() { super(true); } } }
    public static class VLOXSEG8EI8 extends SegLoad { public VLOXSEG8EI8() { this(false); } protected VLOXSEG8EI8(boolean m) { super(8, 8, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG8EI8 { public Masked() { super(true); } } }

    public static class VLOXSEG2EI16 extends SegLoad { public VLOXSEG2EI16() { this(false); } protected VLOXSEG2EI16(boolean m) { super(2, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG2EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG3EI16 extends SegLoad { public VLOXSEG3EI16() { this(false); } protected VLOXSEG3EI16(boolean m) { super(3, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG3EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG4EI16 extends SegLoad { public VLOXSEG4EI16() { this(false); } protected VLOXSEG4EI16(boolean m) { super(4, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG4EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG5EI16 extends SegLoad { public VLOXSEG5EI16() { this(false); } protected VLOXSEG5EI16(boolean m) { super(5, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG5EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG6EI16 extends SegLoad { public VLOXSEG6EI16() { this(false); } protected VLOXSEG6EI16(boolean m) { super(6, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG6EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG7EI16 extends SegLoad { public VLOXSEG7EI16() { this(false); } protected VLOXSEG7EI16(boolean m) { super(7, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG7EI16 { public Masked() { super(true); } } }
    public static class VLOXSEG8EI16 extends SegLoad { public VLOXSEG8EI16() { this(false); } protected VLOXSEG8EI16(boolean m) { super(8, 16, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG8EI16 { public Masked() { super(true); } } }

    public static class VLOXSEG2EI32 extends SegLoad { public VLOXSEG2EI32() { this(false); } protected VLOXSEG2EI32(boolean m) { super(2, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG2EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG3EI32 extends SegLoad { public VLOXSEG3EI32() { this(false); } protected VLOXSEG3EI32(boolean m) { super(3, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG3EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG4EI32 extends SegLoad { public VLOXSEG4EI32() { this(false); } protected VLOXSEG4EI32(boolean m) { super(4, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG4EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG5EI32 extends SegLoad { public VLOXSEG5EI32() { this(false); } protected VLOXSEG5EI32(boolean m) { super(5, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG5EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG6EI32 extends SegLoad { public VLOXSEG6EI32() { this(false); } protected VLOXSEG6EI32(boolean m) { super(6, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG6EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG7EI32 extends SegLoad { public VLOXSEG7EI32() { this(false); } protected VLOXSEG7EI32(boolean m) { super(7, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG7EI32 { public Masked() { super(true); } } }
    public static class VLOXSEG8EI32 extends SegLoad { public VLOXSEG8EI32() { this(false); } protected VLOXSEG8EI32(boolean m) { super(8, 32, SegMode.INDEXED, true, m); } public static class Masked extends VLOXSEG8EI32 { public Masked() { super(true); } } }
}
