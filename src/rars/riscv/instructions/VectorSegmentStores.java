package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;
import rars.riscv.instructions.VectorSegmentLoads.SegMode;

/**
 * RVV 1.0 Segment Store instructions (nf = 2..8, unit-stride, strided, indexed).
 */
public final class VectorSegmentStores {
    private VectorSegmentStores() {
    }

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
            case UNIT:    return n + "000" + vm + "00000 sssss " + w + " fffff 0100111";
            case STRIDED: return n + "010" + vm + "ttttt sssss " + w + " fffff 0100111";
            case INDEXED: return n + (ordered ? "011" : "001") + vm + "ttttt sssss " + w + " fffff 0100111";
            default: throw new IllegalArgumentException();
        }
    }

    public abstract static class SegStore extends BasicInstruction {
        private final int nf;
        private final int eew;
        private final SegMode mode;

        protected SegStore(int nf, int eew, SegMode mode, boolean ordered, boolean masked) {
            super(exampleStr(nf, eew, mode, ordered, masked),
                    "Segment vector store (nf=" + nf + ", e" + eew + ")",
                    BasicInstructionFormat.S_FORMAT,
                    buildMask(nf, eew, mode, ordered, masked));
            this.nf = nf;
            this.eew = eew;
            this.mode = mode;
        }

        private static String exampleStr(int nf, int eew, SegMode mode, boolean ordered, boolean masked) {
            String m = masked ? ", v0.t" : "";
            switch (mode) {
                case UNIT:    return "vsseg" + nf + "e" + eew + ".v v1, (t0)" + m;
                case STRIDED: return "vssseg" + nf + "e" + eew + ".v v1, (t0), t1" + m;
                case INDEXED: return (ordered ? "vsoxseg" : "vsuxseg") + nf + "ei" + eew + ".v v1, (t0), v2" + m;
                default: throw new IllegalArgumentException();
            }
        }

        @Override
        public void simulate(ProgramStatement statement) throws SimulationException {
            VectorMemoryHelper.checkValidVtype(statement);
            int[] ops = statement.getOperands();
            int vs3 = ops[0];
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

            try {
                for (int i = vstart; i < vl; i++) {
                    if (masked && !VectorRegisterFile.getMaskBit(0, i)) continue;
                    int elemBase = (mode == SegMode.INDEXED)
                            ? (baseAddr + (int) VectorRegisterFile.getElementUnsigned(vs2, i, eew))
                            : (baseAddr + i * stride);
                    for (int f = 0; f < nf; f++) {
                        long val = VectorRegisterFile.getElementUnsigned(vs3 + f * emulRegs, i, dataEew);
                        VectorMemoryHelper.writeElement(elemBase + f * stepBytes, dataEew, val);
                    }
                }
            } catch (AddressErrorException e) {
                throw new SimulationException(statement, e);
            }
            VectorRegisterFile.clearVstart();
        }
    }

    // Unit-stride segment stores
    public static class VSSEG2E8 extends SegStore { public VSSEG2E8() { this(false); } protected VSSEG2E8(boolean m) { super(2, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG2E8 { public Masked() { super(true); } } }
    public static class VSSEG3E8 extends SegStore { public VSSEG3E8() { this(false); } protected VSSEG3E8(boolean m) { super(3, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG3E8 { public Masked() { super(true); } } }
    public static class VSSEG4E8 extends SegStore { public VSSEG4E8() { this(false); } protected VSSEG4E8(boolean m) { super(4, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG4E8 { public Masked() { super(true); } } }
    public static class VSSEG5E8 extends SegStore { public VSSEG5E8() { this(false); } protected VSSEG5E8(boolean m) { super(5, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG5E8 { public Masked() { super(true); } } }
    public static class VSSEG6E8 extends SegStore { public VSSEG6E8() { this(false); } protected VSSEG6E8(boolean m) { super(6, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG6E8 { public Masked() { super(true); } } }
    public static class VSSEG7E8 extends SegStore { public VSSEG7E8() { this(false); } protected VSSEG7E8(boolean m) { super(7, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG7E8 { public Masked() { super(true); } } }
    public static class VSSEG8E8 extends SegStore { public VSSEG8E8() { this(false); } protected VSSEG8E8(boolean m) { super(8, 8, SegMode.UNIT, false, m); } public static class Masked extends VSSEG8E8 { public Masked() { super(true); } } }

    public static class VSSEG2E16 extends SegStore { public VSSEG2E16() { this(false); } protected VSSEG2E16(boolean m) { super(2, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG2E16 { public Masked() { super(true); } } }
    public static class VSSEG3E16 extends SegStore { public VSSEG3E16() { this(false); } protected VSSEG3E16(boolean m) { super(3, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG3E16 { public Masked() { super(true); } } }
    public static class VSSEG4E16 extends SegStore { public VSSEG4E16() { this(false); } protected VSSEG4E16(boolean m) { super(4, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG4E16 { public Masked() { super(true); } } }
    public static class VSSEG5E16 extends SegStore { public VSSEG5E16() { this(false); } protected VSSEG5E16(boolean m) { super(5, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG5E16 { public Masked() { super(true); } } }
    public static class VSSEG6E16 extends SegStore { public VSSEG6E16() { this(false); } protected VSSEG6E16(boolean m) { super(6, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG6E16 { public Masked() { super(true); } } }
    public static class VSSEG7E16 extends SegStore { public VSSEG7E16() { this(false); } protected VSSEG7E16(boolean m) { super(7, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG7E16 { public Masked() { super(true); } } }
    public static class VSSEG8E16 extends SegStore { public VSSEG8E16() { this(false); } protected VSSEG8E16(boolean m) { super(8, 16, SegMode.UNIT, false, m); } public static class Masked extends VSSEG8E16 { public Masked() { super(true); } } }

    public static class VSSEG2E32 extends SegStore { public VSSEG2E32() { this(false); } protected VSSEG2E32(boolean m) { super(2, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG2E32 { public Masked() { super(true); } } }
    public static class VSSEG3E32 extends SegStore { public VSSEG3E32() { this(false); } protected VSSEG3E32(boolean m) { super(3, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG3E32 { public Masked() { super(true); } } }
    public static class VSSEG4E32 extends SegStore { public VSSEG4E32() { this(false); } protected VSSEG4E32(boolean m) { super(4, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG4E32 { public Masked() { super(true); } } }
    public static class VSSEG5E32 extends SegStore { public VSSEG5E32() { this(false); } protected VSSEG5E32(boolean m) { super(5, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG5E32 { public Masked() { super(true); } } }
    public static class VSSEG6E32 extends SegStore { public VSSEG6E32() { this(false); } protected VSSEG6E32(boolean m) { super(6, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG6E32 { public Masked() { super(true); } } }
    public static class VSSEG7E32 extends SegStore { public VSSEG7E32() { this(false); } protected VSSEG7E32(boolean m) { super(7, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG7E32 { public Masked() { super(true); } } }
    public static class VSSEG8E32 extends SegStore { public VSSEG8E32() { this(false); } protected VSSEG8E32(boolean m) { super(8, 32, SegMode.UNIT, false, m); } public static class Masked extends VSSEG8E32 { public Masked() { super(true); } } }

    // Strided segment stores
    public static class VSSSEG2E8 extends SegStore { public VSSSEG2E8() { this(false); } protected VSSSEG2E8(boolean m) { super(2, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG2E8 { public Masked() { super(true); } } }
    public static class VSSSEG3E8 extends SegStore { public VSSSEG3E8() { this(false); } protected VSSSEG3E8(boolean m) { super(3, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG3E8 { public Masked() { super(true); } } }
    public static class VSSSEG4E8 extends SegStore { public VSSSEG4E8() { this(false); } protected VSSSEG4E8(boolean m) { super(4, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG4E8 { public Masked() { super(true); } } }
    public static class VSSSEG5E8 extends SegStore { public VSSSEG5E8() { this(false); } protected VSSSEG5E8(boolean m) { super(5, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG5E8 { public Masked() { super(true); } } }
    public static class VSSSEG6E8 extends SegStore { public VSSSEG6E8() { this(false); } protected VSSSEG6E8(boolean m) { super(6, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG6E8 { public Masked() { super(true); } } }
    public static class VSSSEG7E8 extends SegStore { public VSSSEG7E8() { this(false); } protected VSSSEG7E8(boolean m) { super(7, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG7E8 { public Masked() { super(true); } } }
    public static class VSSSEG8E8 extends SegStore { public VSSSEG8E8() { this(false); } protected VSSSEG8E8(boolean m) { super(8, 8, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG8E8 { public Masked() { super(true); } } }

    public static class VSSSEG2E16 extends SegStore { public VSSSEG2E16() { this(false); } protected VSSSEG2E16(boolean m) { super(2, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG2E16 { public Masked() { super(true); } } }
    public static class VSSSEG3E16 extends SegStore { public VSSSEG3E16() { this(false); } protected VSSSEG3E16(boolean m) { super(3, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG3E16 { public Masked() { super(true); } } }
    public static class VSSSEG4E16 extends SegStore { public VSSSEG4E16() { this(false); } protected VSSSEG4E16(boolean m) { super(4, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG4E16 { public Masked() { super(true); } } }
    public static class VSSSEG5E16 extends SegStore { public VSSSEG5E16() { this(false); } protected VSSSEG5E16(boolean m) { super(5, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG5E16 { public Masked() { super(true); } } }
    public static class VSSSEG6E16 extends SegStore { public VSSSEG6E16() { this(false); } protected VSSSEG6E16(boolean m) { super(6, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG6E16 { public Masked() { super(true); } } }
    public static class VSSSEG7E16 extends SegStore { public VSSSEG7E16() { this(false); } protected VSSSEG7E16(boolean m) { super(7, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG7E16 { public Masked() { super(true); } } }
    public static class VSSSEG8E16 extends SegStore { public VSSSEG8E16() { this(false); } protected VSSSEG8E16(boolean m) { super(8, 16, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG8E16 { public Masked() { super(true); } } }

    public static class VSSSEG2E32 extends SegStore { public VSSSEG2E32() { this(false); } protected VSSSEG2E32(boolean m) { super(2, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG2E32 { public Masked() { super(true); } } }
    public static class VSSSEG3E32 extends SegStore { public VSSSEG3E32() { this(false); } protected VSSSEG3E32(boolean m) { super(3, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG3E32 { public Masked() { super(true); } } }
    public static class VSSSEG4E32 extends SegStore { public VSSSEG4E32() { this(false); } protected VSSSEG4E32(boolean m) { super(4, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG4E32 { public Masked() { super(true); } } }
    public static class VSSSEG5E32 extends SegStore { public VSSSEG5E32() { this(false); } protected VSSSEG5E32(boolean m) { super(5, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG5E32 { public Masked() { super(true); } } }
    public static class VSSSEG6E32 extends SegStore { public VSSSEG6E32() { this(false); } protected VSSSEG6E32(boolean m) { super(6, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG6E32 { public Masked() { super(true); } } }
    public static class VSSSEG7E32 extends SegStore { public VSSSEG7E32() { this(false); } protected VSSSEG7E32(boolean m) { super(7, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG7E32 { public Masked() { super(true); } } }
    public static class VSSSEG8E32 extends SegStore { public VSSSEG8E32() { this(false); } protected VSSSEG8E32(boolean m) { super(8, 32, SegMode.STRIDED, false, m); } public static class Masked extends VSSSEG8E32 { public Masked() { super(true); } } }

    // Indexed unordered segment stores
    public static class VSUXSEG2EI8 extends SegStore { public VSUXSEG2EI8() { this(false); } protected VSUXSEG2EI8(boolean m) { super(2, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG2EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG3EI8 extends SegStore { public VSUXSEG3EI8() { this(false); } protected VSUXSEG3EI8(boolean m) { super(3, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG3EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG4EI8 extends SegStore { public VSUXSEG4EI8() { this(false); } protected VSUXSEG4EI8(boolean m) { super(4, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG4EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG5EI8 extends SegStore { public VSUXSEG5EI8() { this(false); } protected VSUXSEG5EI8(boolean m) { super(5, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG5EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG6EI8 extends SegStore { public VSUXSEG6EI8() { this(false); } protected VSUXSEG6EI8(boolean m) { super(6, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG6EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG7EI8 extends SegStore { public VSUXSEG7EI8() { this(false); } protected VSUXSEG7EI8(boolean m) { super(7, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG7EI8 { public Masked() { super(true); } } }
    public static class VSUXSEG8EI8 extends SegStore { public VSUXSEG8EI8() { this(false); } protected VSUXSEG8EI8(boolean m) { super(8, 8, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG8EI8 { public Masked() { super(true); } } }

    public static class VSUXSEG2EI16 extends SegStore { public VSUXSEG2EI16() { this(false); } protected VSUXSEG2EI16(boolean m) { super(2, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG2EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG3EI16 extends SegStore { public VSUXSEG3EI16() { this(false); } protected VSUXSEG3EI16(boolean m) { super(3, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG3EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG4EI16 extends SegStore { public VSUXSEG4EI16() { this(false); } protected VSUXSEG4EI16(boolean m) { super(4, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG4EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG5EI16 extends SegStore { public VSUXSEG5EI16() { this(false); } protected VSUXSEG5EI16(boolean m) { super(5, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG5EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG6EI16 extends SegStore { public VSUXSEG6EI16() { this(false); } protected VSUXSEG6EI16(boolean m) { super(6, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG6EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG7EI16 extends SegStore { public VSUXSEG7EI16() { this(false); } protected VSUXSEG7EI16(boolean m) { super(7, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG7EI16 { public Masked() { super(true); } } }
    public static class VSUXSEG8EI16 extends SegStore { public VSUXSEG8EI16() { this(false); } protected VSUXSEG8EI16(boolean m) { super(8, 16, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG8EI16 { public Masked() { super(true); } } }

    public static class VSUXSEG2EI32 extends SegStore { public VSUXSEG2EI32() { this(false); } protected VSUXSEG2EI32(boolean m) { super(2, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG2EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG3EI32 extends SegStore { public VSUXSEG3EI32() { this(false); } protected VSUXSEG3EI32(boolean m) { super(3, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG3EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG4EI32 extends SegStore { public VSUXSEG4EI32() { this(false); } protected VSUXSEG4EI32(boolean m) { super(4, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG4EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG5EI32 extends SegStore { public VSUXSEG5EI32() { this(false); } protected VSUXSEG5EI32(boolean m) { super(5, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG5EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG6EI32 extends SegStore { public VSUXSEG6EI32() { this(false); } protected VSUXSEG6EI32(boolean m) { super(6, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG6EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG7EI32 extends SegStore { public VSUXSEG7EI32() { this(false); } protected VSUXSEG7EI32(boolean m) { super(7, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG7EI32 { public Masked() { super(true); } } }
    public static class VSUXSEG8EI32 extends SegStore { public VSUXSEG8EI32() { this(false); } protected VSUXSEG8EI32(boolean m) { super(8, 32, SegMode.INDEXED, false, m); } public static class Masked extends VSUXSEG8EI32 { public Masked() { super(true); } } }

    // Indexed ordered segment stores
    public static class VSOXSEG2EI8 extends SegStore { public VSOXSEG2EI8() { this(false); } protected VSOXSEG2EI8(boolean m) { super(2, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG2EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG3EI8 extends SegStore { public VSOXSEG3EI8() { this(false); } protected VSOXSEG3EI8(boolean m) { super(3, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG3EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG4EI8 extends SegStore { public VSOXSEG4EI8() { this(false); } protected VSOXSEG4EI8(boolean m) { super(4, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG4EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG5EI8 extends SegStore { public VSOXSEG5EI8() { this(false); } protected VSOXSEG5EI8(boolean m) { super(5, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG5EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG6EI8 extends SegStore { public VSOXSEG6EI8() { this(false); } protected VSOXSEG6EI8(boolean m) { super(6, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG6EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG7EI8 extends SegStore { public VSOXSEG7EI8() { this(false); } protected VSOXSEG7EI8(boolean m) { super(7, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG7EI8 { public Masked() { super(true); } } }
    public static class VSOXSEG8EI8 extends SegStore { public VSOXSEG8EI8() { this(false); } protected VSOXSEG8EI8(boolean m) { super(8, 8, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG8EI8 { public Masked() { super(true); } } }

    public static class VSOXSEG2EI16 extends SegStore { public VSOXSEG2EI16() { this(false); } protected VSOXSEG2EI16(boolean m) { super(2, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG2EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG3EI16 extends SegStore { public VSOXSEG3EI16() { this(false); } protected VSOXSEG3EI16(boolean m) { super(3, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG3EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG4EI16 extends SegStore { public VSOXSEG4EI16() { this(false); } protected VSOXSEG4EI16(boolean m) { super(4, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG4EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG5EI16 extends SegStore { public VSOXSEG5EI16() { this(false); } protected VSOXSEG5EI16(boolean m) { super(5, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG5EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG6EI16 extends SegStore { public VSOXSEG6EI16() { this(false); } protected VSOXSEG6EI16(boolean m) { super(6, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG6EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG7EI16 extends SegStore { public VSOXSEG7EI16() { this(false); } protected VSOXSEG7EI16(boolean m) { super(7, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG7EI16 { public Masked() { super(true); } } }
    public static class VSOXSEG8EI16 extends SegStore { public VSOXSEG8EI16() { this(false); } protected VSOXSEG8EI16(boolean m) { super(8, 16, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG8EI16 { public Masked() { super(true); } } }

    public static class VSOXSEG2EI32 extends SegStore { public VSOXSEG2EI32() { this(false); } protected VSOXSEG2EI32(boolean m) { super(2, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG2EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG3EI32 extends SegStore { public VSOXSEG3EI32() { this(false); } protected VSOXSEG3EI32(boolean m) { super(3, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG3EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG4EI32 extends SegStore { public VSOXSEG4EI32() { this(false); } protected VSOXSEG4EI32(boolean m) { super(4, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG4EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG5EI32 extends SegStore { public VSOXSEG5EI32() { this(false); } protected VSOXSEG5EI32(boolean m) { super(5, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG5EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG6EI32 extends SegStore { public VSOXSEG6EI32() { this(false); } protected VSOXSEG6EI32(boolean m) { super(6, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG6EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG7EI32 extends SegStore { public VSOXSEG7EI32() { this(false); } protected VSOXSEG7EI32(boolean m) { super(7, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG7EI32 { public Masked() { super(true); } } }
    public static class VSOXSEG8EI32 extends SegStore { public VSOXSEG8EI32() { this(false); } protected VSOXSEG8EI32(boolean m) { super(8, 32, SegMode.INDEXED, true, m); } public static class Masked extends VSOXSEG8EI32 { public Masked() { super(true); } } }
}
