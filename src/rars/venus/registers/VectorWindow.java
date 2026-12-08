package rars.venus.registers;

import rars.Globals;
import rars.Settings;
import rars.riscv.hardware.AccessNotice;
import rars.riscv.hardware.RegisterAccessNotice;
import rars.riscv.hardware.VectorRegister;
import rars.riscv.hardware.VectorRegisterFile;
import rars.simulator.Simulator;
import rars.simulator.SimulatorNotice;
import rars.venus.MonoRightCellRenderer;
import rars.venus.NumberDisplayBaseChooser;
import rars.venus.util.TableCopyHelper;
import rars.venus.util.ValueFormat;

import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;
import rars.util.Observable;
import rars.util.Observer;

/**
 * Displays RISC-V Vector registers (v0-v31) with selectable element width and format.
 */
public class VectorWindow extends JPanel implements Observer {
    private static final int NAME_COL = 0;
    private static final int VALUE_COL = 1;

    private final JTable table;
    private final VectorTableModel tableModel;
    private final JComboBox<String> sewSelector;
    private final JComboBox<ValueFormat> formatSelector;
    private final Map<Integer, ValueFormat> rowOverrides = new HashMap<>();

    private boolean highlighting = false;
    private int highlightRow = -1;
    private Settings settings;

    public VectorWindow() {
        this.settings = Globals.getSettings();
        Simulator.getInstance().addObserver(this);
        settings.addObserver(this);

        setLayout(new BorderLayout());

        // Controls bar
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 2));
        sewSelector = new JComboBox<>(new String[]{"Auto", "e8", "e16", "e32"});
        sewSelector.setToolTipText("Element width for displaying vector registers");
        sewSelector.addActionListener(e -> updateRegisters());

        formatSelector = new JComboBox<>(ValueFormat.overrideFormatsWithFloat());
        formatSelector.setToolTipText("Display format for vector elements (right-click a row to override individual registers)");
        formatSelector.addActionListener(e -> updateRegisters());

        controls.add(new JLabel("SEW:"));
        controls.add(sewSelector);
        controls.add(new JLabel("Fmt:"));
        controls.add(formatSelector);
        add(controls, BorderLayout.NORTH);

        tableModel = new VectorTableModel();
        table = new JTable(tableModel);
        table.getColumnModel().getColumn(NAME_COL).setPreferredWidth(55);
        table.getColumnModel().getColumn(VALUE_COL).setPreferredWidth(420);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.getTableHeader().setResizingAllowed(true);
        table.getColumnModel().getColumn(NAME_COL).setResizable(true);
        table.getColumnModel().getColumn(VALUE_COL).setResizable(true);
        table.getColumnModel().getColumn(NAME_COL).setCellRenderer(new VectorCellRenderer(SwingConstants.LEFT));
        table.getColumnModel().getColumn(VALUE_COL).setCellRenderer(new VectorCellRenderer(SwingConstants.LEFT));
        table.setRowSelectionAllowed(true);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        TableCopyHelper.install(table, -1, true, (popup, point) -> {
            int viewRow = table.rowAtPoint(point);
            if (viewRow >= 0 && viewRow < table.getRowCount()) {
                int modelRow = table.convertRowIndexToModel(viewRow);
                ValueFormat.addFormatMenuItems(
                        popup,
                        rowOverrides.get(modelRow),
                        ValueFormat.overrideFormatsWithFloat(),
                        fmt -> {
                            if (fmt == null) {
                                rowOverrides.remove(modelRow);
                            } else {
                                rowOverrides.put(modelRow, fmt);
                            }
                            updateRegisterCell(modelRow);
                        },
                        !rowOverrides.isEmpty(),
                        () -> {
                            rowOverrides.clear();
                            updateRegisters();
                        }
                );
            }
        });

        add(new JScrollPane(table, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED),
                BorderLayout.CENTER);
    }

    private int getDisplaySew() {
        String sel = (String) sewSelector.getSelectedItem();
        if ("e8".equals(sel)) return 8;
        if ("e16".equals(sel)) return 16;
        if ("e32".equals(sel)) return 32;
        if (!VectorRegisterFile.isVill()) {
            int sew = VectorRegisterFile.getSew();
            if (sew == 8 || sew == 16 || sew == 32) return sew;
        }
        return 32;
    }

    public String getSelectedSew() {
        return (String) sewSelector.getSelectedItem();
    }

    public void setSelectedSew(String sew) {
        if (sew != null) {
            sewSelector.setSelectedItem(sew);
        }
    }

    public ValueFormat getWindowFormat() {
        ValueFormat sel = (ValueFormat) formatSelector.getSelectedItem();
        return sel != null ? sel : ValueFormat.HEX;
    }

    public void setWindowFormat(ValueFormat fmt) {
        if (fmt != null) {
            formatSelector.setSelectedItem(fmt);
            updateRegisters();
        }
    }

    public Map<Integer, ValueFormat> getRowOverrides() {
        return new HashMap<>(rowOverrides);
    }

    public void setRowOverrides(Map<Integer, ValueFormat> overrides) {
        rowOverrides.clear();
        if (overrides != null) {
            rowOverrides.putAll(overrides);
        }
        updateRegisters();
    }

    private ValueFormat effectiveFormat(int row) {
        ValueFormat override = rowOverrides.get(row);
        if (override != null) {
            return override;
        }
        ValueFormat selected = (ValueFormat) formatSelector.getSelectedItem();
        return selected != null ? selected : ValueFormat.HEX;
    }

    private String formatVectorRegister(VectorRegister reg, ValueFormat fmt) {
        int sew = getDisplaySew();
        int count = VectorRegisterFile.getVlen() / sew;
        StringBuilder sb = new StringBuilder("[");
        for (int i = count - 1; i >= 0; i--) {
            if (i < count - 1) sb.append(", ");
            sb.append(ValueFormat.formatElement(reg.getElementUnsigned(i, sew), sew, fmt));
        }
        sb.append("]");
        return sb.toString();
    }

    public void updateRegisters() {
        VectorRegister[] regs = VectorRegisterFile.getRegisters();
        for (int i = 0; i < regs.length; i++) {
            tableModel.setDisplayAndUpdate(i, VALUE_COL, formatVectorRegister(regs[i], effectiveFormat(i)));
        }
    }

    private void updateRegisterCell(int row) {
        VectorRegister[] regs = VectorRegisterFile.getRegisters();
        if (row >= 0 && row < regs.length) {
            tableModel.setDisplayAndUpdate(row, VALUE_COL, formatVectorRegister(regs[row], effectiveFormat(row)));
        }
    }

    public void clearWindow() {
        clearHighlighting();
        VectorRegisterFile.resetRegisters();
        updateRegisters();
    }

    public void clearHighlighting() {
        highlighting = false;
        highlightRow = -1;
        table.repaint();
    }

    public void refresh() {
        table.repaint();
    }

    @Override
    public void update(Observable observable, Object obj) {
        if (observable == Simulator.getInstance()) {
            SimulatorNotice notice = (SimulatorNotice) obj;
            if (notice.getAction() == SimulatorNotice.SIMULATOR_START) {
                if (notice.getRunSpeed() != rars.venus.run.RunSpeedPanel.UNLIMITED_SPEED || notice.getMaxSteps() == 1) {
                    VectorRegisterFile.addRegistersObserver(this);
                }
            } else {
                VectorRegisterFile.deleteRegistersObserver(this);
            }
        } else if (obj instanceof RegisterAccessNotice) {
            RegisterAccessNotice access = (RegisterAccessNotice) obj;
            if (access.getAccessType() == AccessNotice.WRITE) {
                highlighting = true;
                String name = access.getRegisterName();
                VectorRegister reg = VectorRegisterFile.getRegister(name);
                if (reg != null) {
                    highlightRow = reg.getNumber();
                    tableModel.setDisplayAndUpdate(highlightRow, VALUE_COL, formatVectorRegister(reg, effectiveFormat(highlightRow)));
                }
            }
        } else if (observable == settings) {
            updateRowHeight();
            updateRegisters();
        }
    }

    private void updateRowHeight() {
        Font[] fonts = {
                settings.getFontByPosition(Settings.REGISTER_HIGHLIGHT_FONT),
                settings.getFontByPosition(Settings.EVEN_ROW_FONT),
                settings.getFontByPosition(Settings.ODD_ROW_FONT)
        };
        int maxH = 16;
        for (Font f : fonts) {
            int h = table.getFontMetrics(f).getHeight();
            if (h > maxH) maxH = h;
        }
        table.setRowHeight(maxH);
    }

    private class VectorTableModel extends AbstractTableModel {
        private final String[] columnNames = {"Name", "Value"};
        private final Object[][] data;

        VectorTableModel() {
            VectorRegister[] regs = VectorRegisterFile.getRegisters();
            data = new Object[regs.length][2];
            for (int i = 0; i < regs.length; i++) {
                data[i][NAME_COL] = regs[i].getName();
                data[i][VALUE_COL] = formatVectorRegister(regs[i], effectiveFormat(i));
            }
        }

        @Override public int getColumnCount() { return columnNames.length; }
        @Override public int getRowCount() { return data.length; }
        @Override public String getColumnName(int col) { return columnNames[col]; }
        @Override public Object getValueAt(int row, int col) { return data[row][col]; }
        @Override public boolean isCellEditable(int row, int col) { return false; }

        void setDisplayAndUpdate(int row, int col, Object val) {
            data[row][col] = val;
            fireTableCellUpdated(row, col);
        }
    }

    private class VectorCellRenderer extends DefaultTableCellRenderer {
        private final int alignment;

        VectorCellRenderer(int alignment) {
            this.alignment = alignment;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            JLabel cell = (JLabel) super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            cell.setHorizontalAlignment(alignment);
            if (highlighting && row == highlightRow) {
                cell.setBackground(settings.getColorSettingByPosition(Settings.REGISTER_HIGHLIGHT_BACKGROUND));
                cell.setForeground(settings.getColorSettingByPosition(Settings.REGISTER_HIGHLIGHT_FOREGROUND));
                cell.setFont(settings.getFontByPosition(Settings.REGISTER_HIGHLIGHT_FONT));
            } else if (row % 2 == 0) {
                cell.setBackground(settings.getColorSettingByPosition(Settings.EVEN_ROW_BACKGROUND));
                cell.setForeground(settings.getColorSettingByPosition(Settings.EVEN_ROW_FOREGROUND));
                cell.setFont(settings.getFontByPosition(Settings.EVEN_ROW_FONT));
            } else {
                cell.setBackground(settings.getColorSettingByPosition(Settings.ODD_ROW_BACKGROUND));
                cell.setForeground(settings.getColorSettingByPosition(Settings.ODD_ROW_FOREGROUND));
                cell.setFont(settings.getFontByPosition(Settings.ODD_ROW_FONT));
            }
            return cell;
        }
    }
}
