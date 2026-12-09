package rars.venus.registers;

import rars.Globals;
import rars.Settings;
import rars.riscv.hardware.Register;
import rars.riscv.hardware.RegisterFile;
import rars.util.Observable;
import rars.venus.NumberDisplayBaseChooser;
import rars.venus.util.LaneMode;
import rars.venus.util.ValueFormat;

import javax.swing.*;
import java.awt.FlowLayout;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class RegistersWindow extends RegisterBlockWindow {
    /*
     * The tips to show when hovering over the names of the registers
     */
    private static final String[] regToolTips = {
                /* zero */  "constant 0",
                /* ra   */  "return address (used by function call)",
                /* sp   */  "stack pointer",
                /* gp   */  "pointer to global area",
                /* tp   */  "pointer to thread local data (not given a value)",
                /* t0   */  "temporary (not preserved across call)",
                /* t1   */  "temporary (not preserved across call)",
                /* t2   */  "temporary (not preserved across call)",
                /* s0   */  "saved temporary (preserved across call)",
                /* s1   */  "saved temporary (preserved across call)",
                /* a0   */  "argument 1 / return 1",
                /* a1   */  "argument 2 / return 2",
                /* a2   */  "argument 3",
                /* a3   */  "argument 4",
                /* a4   */  "argument 5",
                /* a5   */  "argument 6",
                /* a6   */  "argument 7",
                /* a7   */  "argument 8",
                /* s2   */  "saved temporary (preserved across call)",
                /* s3   */  "saved temporary (preserved across call)",
                /* s4   */  "saved temporary (preserved across call)",
                /* s5   */  "saved temporary (preserved across call)",
                /* s6   */  "saved temporary (preserved across call)",
                /* s7   */  "saved temporary (preserved across call)",
                /* s8   */  "saved temporary (preserved across call)",
                /* s9   */  "saved temporary (preserved across call)",
                /* s10  */  "saved temporary (preserved across call)",
                /* s11  */  "saved temporary (preserved across call)",
                /* t3   */  "temporary (not preserved across call)",
                /* t4   */  "temporary (not preserved across call)",
                /* t5   */  "temporary (not preserved across call)",
                /* t6   */  "temporary (not preserved across call)",
                /* pc   */  "program counter",
    };

    private LaneMode windowLaneMode = LaneMode.SCALAR;
    private final Map<Integer, LaneMode> laneOverrides = new HashMap<>();
    private final JComboBox<LaneMode> laneSelector;
    private final JPanel laneRow;

    public RegistersWindow() {
        super(getRegisters(), regToolTips, "Current 32 bit value");
        laneRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        laneRow.add(new JLabel("Lanes:"));
        laneSelector = new JComboBox<>(LaneMode.values());
        laneSelector.setToolTipText("Display integer registers as packed SIMD lanes (right-click a row to override)");
        laneSelector.addActionListener(e -> {
            LaneMode selected = (LaneMode) laneSelector.getSelectedItem();
            if (selected != null) {
                windowLaneMode = selected;
                adjustValueColumnWidth();
                updateRegisters();
            }
        });
        laneRow.add(laneSelector);
        getFormatBar().add(laneRow);
        laneRow.setVisible(isLanesEnabled());
        adjustValueColumnWidth();
    }

    public boolean isLanesEnabled() {
        return rars.riscv.InstructionSet.pExt || rars.venus.run.RunAssembleAction.isLastAssemblyUsingP();
    }

    public void updateLaneVisibility() {
        if (laneRow != null) {
            boolean visible = isLanesEnabled();
            if (laneRow.isVisible() != visible) {
                laneRow.setVisible(visible);
                getFormatBar().revalidate();
                getFormatBar().repaint();
            }
            adjustValueColumnWidth();
            updateRegisters();
        }
    }

    @Override
    public void clearWindow() {
        super.clearWindow();
        updateLaneVisibility();
    }

    public LaneMode getWindowLaneMode() {
        return windowLaneMode;
    }

    public void setWindowLaneMode(LaneMode mode) {
        if (mode == null) {
            mode = LaneMode.SCALAR;
        }
        windowLaneMode = mode;
        if (laneSelector != null) {
            laneSelector.setSelectedItem(mode);
        }
        adjustValueColumnWidth();
        updateRegisters();
    }

    public Map<Integer, LaneMode> getLaneOverrides() {
        return new HashMap<>(laneOverrides);
    }

    public void setLaneOverrides(Map<Integer, LaneMode> overrides) {
        laneOverrides.clear();
        if (overrides != null) {
            laneOverrides.putAll(overrides);
        }
        adjustValueColumnWidth();
        updateRegisters();
    }

    private LaneMode effectiveLane(int row) {
        if (laneOverrides == null || !isLanesEnabled()) {
            return LaneMode.SCALAR;
        }
        Register[] regs = getRegistersArray();
        if (row < 0 || row >= regs.length || regs[row].getNumber() == -1) {
            return LaneMode.SCALAR;
        }
        return laneOverrides.getOrDefault(row, windowLaneMode != null ? windowLaneMode : LaneMode.SCALAR);
    }

    private void adjustValueColumnWidth() {
        boolean anyPacked = isLanesEnabled() && (windowLaneMode != LaneMode.SCALAR || !laneOverrides.isEmpty());
        int targetWidth = anyPacked ? 260 : 120;
        if (getTable().getColumnModel().getColumn(2).getPreferredWidth() < targetWidth || !anyPacked) {
            getTable().getColumnModel().getColumn(2).setPreferredWidth(targetWidth);
        }
    }

    @Override
    protected String formatRowValue(int row, ValueFormat fmt, int globalBase) {
        LaneMode lane = effectiveLane(row);
        if (lane != LaneMode.SCALAR) {
            String formatted = LaneMode.formatLanes(getRegistersArray(), row, lane, fmt, globalBase);
            if (formatted != null) {
                return formatted;
            }
        }
        return super.formatRowValue(row, fmt, globalBase);
    }

    @Override
    protected void populateRowContextMenu(JPopupMenu popup, int modelRow) {
        if (!isLanesEnabled()) {
            return;
        }
        Register[] regs = getRegistersArray();
        if (modelRow < 0 || modelRow >= regs.length || regs[modelRow].getNumber() == -1) {
            return;
        }
        boolean allowPair = (modelRow + 1 < regs.length && regs[modelRow + 1].getNumber() != -1);
        LaneMode.addLaneMenuItems(
                popup,
                laneOverrides.get(modelRow),
                allowPair,
                mode -> {
                    if (mode == null) {
                        laneOverrides.remove(modelRow);
                    } else {
                        laneOverrides.put(modelRow, mode);
                    }
                    adjustValueColumnWidth();
                    updateRegisterCell(modelRow);
                },
                !laneOverrides.isEmpty(),
                () -> {
                    laneOverrides.clear();
                    adjustValueColumnWidth();
                    updateRegisters();
                }
        );
    }

    @Override
    protected boolean isRowEditable(int row) {
        return effectiveLane(row) == LaneMode.SCALAR;
    }

    @Override
    public void update(Observable observable, Object obj) {
        super.update(observable, obj);
        if (observable instanceof Register) {
            Register reg = (Register) observable;
            int num = reg.getNumber();
            if (num >= 0) {
                int partner = num ^ 1;
                if (effectiveLane(num).isPair()) {
                    updateRegisterCell(num);
                }
                if (effectiveLane(partner).isPair()) {
                    updateRegisterCell(partner);
                }
            }
        }
    }

    /*
     * A simple wrapper to add pc into the Registers array
     */
    private static Register[] getRegisters() {
        Register[] base = RegisterFile.getRegisters();
        Register[] out = Arrays.copyOf(base, base.length + 1);
        out[base.length] = RegisterFile.getProgramCounterRegister();
        return out;
    }

    protected String formatRegister(Register value, int base) {
        if (Globals.getSettings().getBooleanSetting(Settings.Bool.RV64_ENABLED)){
            return NumberDisplayBaseChooser.formatNumber(value.getValue(), base);
        }else {
            return NumberDisplayBaseChooser.formatNumber((int)value.getValue(), base);
        }
    }

    protected void beginObserving() {
        RegisterFile.addRegistersObserver(this);
    }

    protected void endObserving() {
        RegisterFile.deleteRegistersObserver(this);
    }

    protected void resetRegisters() {
        RegisterFile.resetRegisters();
    }
}