package rars.riscv.instructions;

import rars.Globals;
import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * Shared helpers for RVV memory and arithmetic instructions.
 */
public final class VectorMemoryHelper {
    private VectorMemoryHelper() {
    }

    public static void checkValidVtype(ProgramStatement statement) throws SimulationException {
        if (VectorRegisterFile.isVill()) {
            throw new SimulationException(statement, "Illegal vector configuration (vill=1)");
        }
    }

    public static boolean isMasked(ProgramStatement statement) {
        return ((statement.getBinaryStatement() >>> 25) & 1) == 0;
    }

    public static long readElement(int address, int eew) throws AddressErrorException {
        switch (eew) {
            case 8:
                return Globals.memory.getByte(address) & 0xFFL;
            case 16:
                return Globals.memory.getHalf(address) & 0xFFFFL;
            case 32:
                return Globals.memory.getWord(address) & 0xFFFFFFFFL;
            default:
                throw new IllegalArgumentException("Unsupported EEW: " + eew);
        }
    }

    public static void writeElement(int address, int eew, long value) throws AddressErrorException {
        switch (eew) {
            case 8:
                Globals.memory.setByte(address, (int) (value & 0xFFL));
                break;
            case 16:
                Globals.memory.setHalf(address, (int) (value & 0xFFFFL));
                break;
            case 32:
                Globals.memory.setWord(address, (int) (value & 0xFFFFFFFFL));
                break;
            default:
                throw new IllegalArgumentException("Unsupported EEW: " + eew);
        }
    }

    public static int numRegsForEew(int eew) {
        int sew = VectorRegisterFile.getSew();
        int lmul8 = VectorRegisterFile.getLmulTimes8();
        int emul8 = lmul8 * eew / sew;
        return Math.max(1, emul8 / 8);
    }
}
