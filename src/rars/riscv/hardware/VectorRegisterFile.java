package rars.riscv.hardware;

import rars.Globals;

import rars.util.Observer;

/**
 * Represents the RISC-V Vector register file (v0-v31) and RVV configuration helpers.
 * Targets RV32 with ELEN=32 (Zve32x/Zve32f) and configurable VLEN (default 128 bits).
 */
public class VectorRegisterFile {
    public static final int ELEN = 32;
    public static final int NUM_REGISTERS = 32;
    public static final int DEFAULT_VLEN = 128;

    private static int vlen = DEFAULT_VLEN;
    private static final VectorRegister[] registers = new VectorRegister[NUM_REGISTERS];

    static {
        int vlenBytes = vlen / 8;
        for (int i = 0; i < NUM_REGISTERS; i++) {
            registers[i] = new VectorRegister("v" + i, i, vlenBytes);
        }
    }

    public static int getVlen() {
        return vlen;
    }

    public static int getVlenBytes() {
        return vlen / 8;
    }

    public static void setVlen(int newVlen) {
        if (newVlen < 32 || (newVlen & (newVlen - 1)) != 0) {
            throw new IllegalArgumentException("VLEN must be a power of 2 >= 32: " + newVlen);
        }
        vlen = newVlen;
        int vlenBytes = vlen / 8;
        for (VectorRegister reg : registers) {
            reg.resize(vlenBytes);
        }
        ControlAndStatusRegisterFile.updateRegisterBackdoor("vlenb", vlenBytes);
    }

    public static VectorRegister[] getRegisters() {
        return registers;
    }

    public static VectorRegister getRegister(String name) {
        if (name == null || !name.startsWith("v") || name.length() < 2 || name.length() > 3) {
            return null;
        }
        for (int i = 1; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }
        int num = Integer.parseInt(name.substring(1));
        if (num >= 0 && num < NUM_REGISTERS) {
            return registers[num];
        }
        return null;
    }

    public static VectorRegister getRegister(int num) {
        if (num >= 0 && num < NUM_REGISTERS) {
            return registers[num];
        }
        return null;
    }

    public static void resetRegisters() {
        for (VectorRegister reg : registers) {
            reg.resetValue();
        }
    }

    /**
     * Snapshots the current value of vector register `num` into BackStepper if back-stepping is enabled.
     * Call once per modified vector register before mutating its elements.
     */
    public static void saveForBackStep(int num) {
        if (Globals.getSettings().getBackSteppingEnabled()) {
            Globals.program.getBackStepper().addVectorRegisterRestore(num, registers[num].getBytesNoNotify());
        }
    }

    public static void updateRegisterBytes(int num, byte[] newBytes) {
        if (Globals.getSettings().getBackSteppingEnabled()) {
            Globals.program.getBackStepper().addVectorRegisterRestore(num, registers[num].setBytes(newBytes));
        } else {
            registers[num].setBytes(newBytes);
        }
    }

    public static void restoreRegisterBytes(int num, byte[] oldBytes) {
        registers[num].setBytes(oldBytes);
    }

    // --- Element & Mask Accessors ---

    public static long getElementUnsigned(int vreg, int elemIndex, int sew) {
        int elemsPerReg = vlen / sew;
        int regOffset = elemIndex / elemsPerReg;
        int localIndex = elemIndex % elemsPerReg;
        return registers[vreg + regOffset].getElementUnsigned(localIndex, sew);
    }

    public static long getElementSigned(int vreg, int elemIndex, int sew) {
        int elemsPerReg = vlen / sew;
        int regOffset = elemIndex / elemsPerReg;
        int localIndex = elemIndex % elemsPerReg;
        return registers[vreg + regOffset].getElementSigned(localIndex, sew);
    }

    public static void setElement(int vreg, int elemIndex, int sew, long value) {
        int elemsPerReg = vlen / sew;
        int regOffset = elemIndex / elemsPerReg;
        int localIndex = elemIndex % elemsPerReg;
        registers[vreg + regOffset].setElement(localIndex, sew, value);
    }

    public static boolean getMaskBit(int vreg, int elemIndex) {
        return registers[vreg].getMaskBit(elemIndex);
    }

    public static void setMaskBit(int vreg, int elemIndex, boolean val) {
        registers[vreg].setMaskBit(elemIndex, val);
    }

    public static void notifyWrite(int vreg, int numRegs) {
        for (int i = 0; i < numRegs; i++) {
            registers[vreg + i].notifyWrite();
        }
    }

    public static void saveGroupForBackStep(int vreg, int numRegs) {
        if (Globals.getSettings().getBackSteppingEnabled()) {
            for (int i = 0; i < numRegs; i++) {
                saveForBackStep(vreg + i);
            }
        }
    }

    // --- RVV CSR Decoding Helpers ---

    public static int getVtype() {
        return (int) ControlAndStatusRegisterFile.getValueNoNotify("vtype");
    }

    public static int getVl() {
        return (int) ControlAndStatusRegisterFile.getValueNoNotify("vl");
    }

    public static int getVstart() {
        return (int) ControlAndStatusRegisterFile.getValueNoNotify("vstart");
    }

    public static void clearVstart() {
        if (getVstart() != 0) {
            ControlAndStatusRegisterFile.updateRegister("vstart", 0);
        }
    }

    public static boolean isVill() {
        return (getVtype() & 0x80000000) != 0;
    }

    public static int getSew() {
        int vsew = (getVtype() >>> 3) & 0x7;
        return 8 << vsew;
    }

    /**
     * Returns LMUL * 8 (e.g. mf8=1, mf4=2, mf2=4, m1=8, m2=16, m4=32, m8=64).
     */
    public static int getLmulTimes8() {
        int vlmul = getVtype() & 0x7;
        switch (vlmul) {
            case 0: return 8;   // m1
            case 1: return 16;  // m2
            case 2: return 32;  // m4
            case 3: return 64;  // m8
            case 5: return 4;   // mf2
            case 6: return 2;   // mf4
            case 7: return 1;   // mf8
            default: return 0;  // reserved
        }
    }

    public static int getNumRegsInGroup() {
        int lmul8 = getLmulTimes8();
        return Math.max(1, lmul8 / 8);
    }

    public static int getVlmax() {
        return getVlmax(getSew(), getLmulTimes8());
    }

    public static int getVlmax(int sew, int lmulTimes8) {
        if (sew <= 0 || lmulTimes8 <= 0) {
            return 0;
        }
        return (vlen / sew) * lmulTimes8 / 8;
    }

    public static void addRegistersObserver(Observer observer) {
        for (VectorRegister reg : registers) {
            reg.addObserver(observer);
        }
    }

    public static void deleteRegistersObserver(Observer observer) {
        for (VectorRegister reg : registers) {
            reg.deleteObserver(observer);
        }
    }
}
