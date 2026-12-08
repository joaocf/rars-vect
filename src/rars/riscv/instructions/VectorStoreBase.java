package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.AddressErrorException;
import rars.riscv.hardware.RegisterFile;
import rars.riscv.hardware.VectorRegisterFile;

/**
 * Abstract base class for RVV element stores (unit-stride, strided, indexed).
 */
public abstract class VectorStoreBase extends BasicInstruction {
    protected final int eew;
    protected final VectorLoadBase.Mode mode;

    protected VectorStoreBase(String example, String description, String mask, int eew, VectorLoadBase.Mode mode) {
        super(example, description, BasicInstructionFormat.S_FORMAT, mask);
        this.eew = eew;
        this.mode = mode;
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
        if (vstart >= vl) {
            VectorRegisterFile.clearVstart();
            return;
        }

        int stride = (mode == VectorLoadBase.Mode.STRIDED) ? RegisterFile.getValue(ops[2]) : (eew >>> 3);
        int vs2 = (mode == VectorLoadBase.Mode.INDEXED) ? ops[2] : 0;
        int sew = VectorRegisterFile.getSew();
        int dataEew = (mode == VectorLoadBase.Mode.INDEXED) ? sew : eew;

        try {
            for (int i = vstart; i < vl; i++) {
                if (masked && !VectorRegisterFile.getMaskBit(0, i)) {
                    continue;
                }
                int addr;
                if (mode == VectorLoadBase.Mode.INDEXED) {
                    long offset = VectorRegisterFile.getElementUnsigned(vs2, i, eew);
                    addr = baseAddr + (int) offset;
                } else {
                    addr = baseAddr + i * stride;
                }
                long val = VectorRegisterFile.getElementUnsigned(vs3, i, dataEew);
                VectorMemoryHelper.writeElement(addr, dataEew, val);
            }
        } catch (AddressErrorException e) {
            throw new SimulationException(statement, e);
        }

        VectorRegisterFile.clearVstart();
    }
}
