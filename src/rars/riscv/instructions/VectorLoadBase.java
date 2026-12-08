package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * Abstract base class for RVV element loads (unit-stride, strided, indexed).
 */
public abstract class VectorLoadBase extends BasicInstruction {
    public enum Mode { UNIT_STRIDE, STRIDED, INDEXED }

    protected final int eew;
    protected final Mode mode;

    protected VectorLoadBase(String example, String description, String mask, int eew, Mode mode) {
        super(example, description, BasicInstructionFormat.I_FORMAT, mask);
        this.eew = eew;
        this.mode = mode;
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
        if (vstart >= vl) {
            VectorRegisterFile.clearVstart();
            return;
        }

        int numRegs = (mode == Mode.INDEXED) ? VectorRegisterFile.getNumRegsInGroup() : VectorMemoryHelper.numRegsForEew(eew);
        VectorRegisterFile.saveGroupForBackStep(vd, numRegs);

        int stride = (mode == Mode.STRIDED) ? RegisterFile.getValue(ops[2]) : (eew >>> 3);
        int vs2 = (mode == Mode.INDEXED) ? ops[2] : 0;
        int sew = VectorRegisterFile.getSew();
        int dataEew = (mode == Mode.INDEXED) ? sew : eew;

        try {
            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                int addr;
                if (mode == Mode.INDEXED) {
                    long offset = VectorRegisterFile.getElementUnsigned(vs2, i, eew);
                    addr = baseAddr + (int) offset;
                } else {
                    addr = baseAddr + i * stride;
                }
                long val = VectorMemoryHelper.readElement(addr, dataEew);
                VectorRegisterFile.setElement(vd, i, dataEew, val);
            }
        } catch (AddressErrorException e) {
            throw new SimulationException(statement, e);
        }

        VectorRegisterFile.notifyWrite(vd, numRegs);
        VectorRegisterFile.clearVstart();
    }
}
