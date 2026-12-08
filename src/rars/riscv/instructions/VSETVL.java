package rars.riscv.instructions;

import rars.ProgramStatement;
import rars.SimulationException;
import rars.riscv.BasicInstruction;
import rars.riscv.BasicInstructionFormat;
import rars.riscv.hardware.RegisterFile;

public class VSETVL extends BasicInstruction {
    public VSETVL() {
        super("vsetvl t0, t1, t2",
                "Set vector length and type using registers",
                BasicInstructionFormat.R_FORMAT,
                "1000000 ttttt sssss 111 fffff 1010111");
    }

    @Override
    public void simulate(ProgramStatement statement) throws SimulationException {
        int[] ops = statement.getOperands();
        int vtypeVal = RegisterFile.getValue(ops[2]);
        VectorConfigHelper.executeVsetvl(ops[0], ops[1], false, 0, vtypeVal);
    }
}
