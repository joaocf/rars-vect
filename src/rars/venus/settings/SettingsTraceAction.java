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
        JCheckBox memOnlyBox = new JCheckBox("Log only memory accesses",
                settings.getBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY));
        JSpinner maxLinesSpinner = new JSpinner(
                new SpinnerNumberModel(settings.getTraceMaxLines(), 1, 1_000_000, 100));
        memOnlyBox.setEnabled(enableBox.isSelected());
        maxLinesSpinner.setEnabled(enableBox.isSelected());
        enableBox.addActionListener(ev -> {
            boolean on = enableBox.isSelected();
            memOnlyBox.setEnabled(on);
            maxLinesSpinner.setEnabled(on);
        });

        JPanel form = new JPanel(new GridLayout(3, 2, 8, 8));
        form.setBorder(new EmptyBorder(12, 12, 8, 12));
        form.add(enableBox);
        form.add(new JLabel());
        form.add(memOnlyBox);
        form.add(new JLabel());
        form.add(new JLabel("Maximum trace entries:"));
        form.add(maxLinesSpinner);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 8));
        JButton okBtn = new JButton("OK");
        okBtn.addActionListener(ev -> {
            settings.setBooleanSetting(Settings.Bool.TRACE_ENABLED, enableBox.isSelected());
            settings.setBooleanSetting(Settings.Bool.TRACE_MEMORY_ONLY, memOnlyBox.isSelected());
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
