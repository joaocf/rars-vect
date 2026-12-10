package rars.venus.settings;

import rars.Globals;
import rars.Settings;
import rars.venus.GuiAction;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Settings dialog for enabling/disabling instruction execution trace and setting max trace lines.
 */
public class SettingsTraceAction extends GuiAction {
    public SettingsTraceAction(String name, Icon icon, String descrip, Integer mnemonic, KeyStroke accel) {
        super(name, icon, descrip, mnemonic, accel);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        Settings settings = Globals.getSettings();
        JDialog dialog = new JDialog(Globals.getGui(), "Instruction Trace Settings", true);

        JCheckBox enableBox = new JCheckBox("Enable instruction execution trace",
                settings.getBooleanSetting(Settings.Bool.TRACE_ENABLED));
        boolean initCombined = settings.getBooleanSetting(Settings.Bool.TRACE_ID_COMBINED);
        boolean initMemOnly = !initCombined && settings.getBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY);
        JRadioButton instrOnlyRadio = new JRadioButton("Instructions only", !initCombined && !initMemOnly);
        JRadioButton memOnlyRadio = new JRadioButton("Memory accesses only", initMemOnly);
        JRadioButton combinedRadio = new JRadioButton("Instructions + Data (I+D for cache-sim)", initCombined);
        ButtonGroup modeGroup = new ButtonGroup();
        modeGroup.add(instrOnlyRadio);
        modeGroup.add(memOnlyRadio);
        modeGroup.add(combinedRadio);

        JSpinner maxLinesSpinner = new JSpinner(
                new SpinnerNumberModel(settings.getTraceMaxLines(), 1, 1_000_000, 100));
        boolean initEnabled = enableBox.isSelected();
        instrOnlyRadio.setEnabled(initEnabled);
        memOnlyRadio.setEnabled(initEnabled);
        combinedRadio.setEnabled(initEnabled);
        maxLinesSpinner.setEnabled(initEnabled);
        enableBox.addActionListener(ev -> {
            boolean on = enableBox.isSelected();
            instrOnlyRadio.setEnabled(on);
            memOnlyRadio.setEnabled(on);
            combinedRadio.setEnabled(on);
            maxLinesSpinner.setEnabled(on);
        });

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(new EmptyBorder(12, 12, 8, 12));
        enableBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(enableBox);
        form.add(Box.createVerticalStrut(6));

        JPanel modePanel = new JPanel(new GridLayout(3, 1, 4, 4));
        modePanel.setBorder(new EmptyBorder(0, 18, 6, 0));
        modePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        modePanel.add(instrOnlyRadio);
        modePanel.add(memOnlyRadio);
        modePanel.add(combinedRadio);
        form.add(modePanel);

        JPanel maxRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        maxRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        maxRow.add(new JLabel("Maximum trace entries:"));
        maxRow.add(maxLinesSpinner);
        form.add(maxRow);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 8));
        JButton okBtn = new JButton("OK");
        okBtn.addActionListener(ev -> {
            settings.setBooleanSetting(Settings.Bool.TRACE_ENABLED, enableBox.isSelected());
            settings.setBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY, memOnlyRadio.isSelected());
            settings.setBooleanSetting(Settings.Bool.TRACE_ID_COMBINED, combinedRadio.isSelected());
            settings.setTraceMaxLines(((Number) maxLinesSpinner.getValue()).intValue());
            dialog.dispose();
        });
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(ev -> dialog.dispose());
        buttons.add(okBtn);
        buttons.add(cancelBtn);

        JPanel root = new JPanel(new BorderLayout());
        root.add(form, BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(root);
        dialog.pack();
        dialog.setLocationRelativeTo(Globals.getGui());
        dialog.setVisible(true);
    }
}
