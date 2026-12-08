package rars.venus.settings;

import rars.Globals;
import rars.Settings;
import rars.venus.ExecutePane;
import rars.venus.GuiAction;
import rars.venus.util.AbstractFontSettingDialog;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Settings dialog for configuring font family, style, and size for each information category.
 */
public class SettingsFontsAction extends GuiAction {
    private static final int[] FONT_POSITIONS = {
            Settings.EDITOR_FONT,
            Settings.EVEN_ROW_FONT,
            Settings.ODD_ROW_FONT,
            Settings.TEXTSEGMENT_HIGHLIGHT_FONT,
            Settings.DATASEGMENT_HIGHLIGHT_FONT,
            Settings.REGISTER_HIGHLIGHT_FONT,
            Settings.MESSAGES_FONT
    };

    private static final String[] FONT_LABELS = {
            "Editor (Assembly Source)",
            "Tables & Registers (Even Rows)",
            "Tables & Registers (Odd Rows)",
            "Highlighted Code (Text Segment)",
            "Highlighted Data (Data Segment)",
            "Highlighted Register",
            "Messages & Console (Run I/O)"
    };

    public SettingsFontsAction(String name, Icon icon, String descrip, Integer mnemonic, KeyStroke accel) {
        super(name, icon, descrip, mnemonic, accel);
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        new FontsDialog(Globals.getGui()).setVisible(true);
    }

    private static class FontsDialog extends JDialog {
        private final Font[] currentFonts = new Font[FONT_POSITIONS.length];
        private final Font[] initialFonts = new Font[FONT_POSITIONS.length];
        private final JLabel[] sampleLabels = new JLabel[FONT_POSITIONS.length];

        FontsDialog(Frame owner) {
            super(owner, "Font Settings", true);
            Settings settings = Globals.getSettings();
            for (int i = 0; i < FONT_POSITIONS.length; i++) {
                initialFonts[i] = settings.getFontByPosition(FONT_POSITIONS[i]);
                currentFonts[i] = initialFonts[i];
            }

            JPanel content = new JPanel(new BorderLayout(8, 8));
            content.setBorder(new EmptyBorder(10, 10, 10, 10));

            JPanel grid = new JPanel(new GridLayout(FONT_POSITIONS.length, 3, 8, 6));
            for (int i = 0; i < FONT_POSITIONS.length; i++) {
                final int idx = i;
                grid.add(new JLabel(FONT_LABELS[i]));

                JLabel sample = new JLabel(formatFontDesc(currentFonts[i]));
                sample.setFont(currentFonts[i]);
                sampleLabels[i] = sample;
                grid.add(sample);

                JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
                JButton chooseBtn = new JButton("Choose...");
                chooseBtn.addActionListener(ev -> {
                    FontPicker picker = new FontPicker(this, FONT_LABELS[idx], currentFonts[idx]);
                    picker.setVisible(true);
                    if (picker.getSelectedFont() != null) {
                        currentFonts[idx] = picker.getSelectedFont();
                        sampleLabels[idx].setFont(currentFonts[idx]);
                        sampleLabels[idx].setText(formatFontDesc(currentFonts[idx]));
                        pack();
                    }
                });
                JButton defBtn = new JButton("Default");
                defBtn.addActionListener(ev -> {
                    currentFonts[idx] = settings.getDefaultFontByPosition(FONT_POSITIONS[idx]);
                    sampleLabels[idx].setFont(currentFonts[idx]);
                    sampleLabels[idx].setText(formatFontDesc(currentFonts[idx]));
                    pack();
                });
                btns.add(chooseBtn);
                btns.add(defBtn);
                grid.add(btns);
            }
            content.add(grid, BorderLayout.CENTER);

            JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
            JButton applyBtn = new JButton("Apply");
            applyBtn.addActionListener(ev -> applyFonts());
            JButton okBtn = new JButton("OK");
            okBtn.addActionListener(ev -> {
                applyFonts();
                dispose();
            });
            JButton resetBtn = new JButton("Reset");
            resetBtn.addActionListener(ev -> {
                for (int i = 0; i < FONT_POSITIONS.length; i++) {
                    currentFonts[i] = initialFonts[i];
                    sampleLabels[i].setFont(currentFonts[i]);
                    sampleLabels[i].setText(formatFontDesc(currentFonts[i]));
                }
                pack();
            });
            JButton cancelBtn = new JButton("Cancel");
            cancelBtn.addActionListener(ev -> dispose());

            bottom.add(okBtn);
            bottom.add(applyBtn);
            bottom.add(resetBtn);
            bottom.add(cancelBtn);
            content.add(bottom, BorderLayout.SOUTH);

            setContentPane(content);
            pack();
            setLocationRelativeTo(owner);
        }

        private void applyFonts() {
            Settings settings = Globals.getSettings();
            for (int i = 0; i < FONT_POSITIONS.length; i++) {
                settings.setFontByPosition(FONT_POSITIONS[i], currentFonts[i]);
            }
            ExecutePane executePane = Globals.getGui().getMainPane().getExecutePane();
            executePane.getRegistersWindow().refresh();
            executePane.getControlAndStatusWindow().refresh();
            executePane.getFloatingPointWindow().refresh();
            executePane.getVectorWindow().refresh();
            if (executePane.getTextSegmentWindow().getContentPane().getComponentCount() > 0) {
                executePane.getDataSegmentWindow().updateValues();
                executePane.getTextSegmentWindow().updateRowHeight();
                executePane.getTextSegmentWindow().repaint();
            }
        }

        private static String formatFontDesc(Font f) {
            String style = f.isBold() && f.isItalic() ? "Bold Italic"
                    : f.isBold() ? "Bold"
                    : f.isItalic() ? "Italic" : "Plain";
            return f.getFamily() + " " + style + " " + f.getSize();
        }
    }

    private static class FontPicker extends AbstractFontSettingDialog {
        private Font selectedFont = null;

        FontPicker(Dialog owner, String title, Font initialFont) {
            super(null, "Font: " + title, true, initialFont);
            setLocationRelativeTo(owner);
        }

        Font getSelectedFont() {
            return selectedFont;
        }

        @Override
        protected JPanel buildControlPanel() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6));
            JButton ok = new JButton("OK");
            ok.addActionListener(e -> {
                selectedFont = getFont();
                dispose();
            });
            JButton cancel = new JButton("Cancel");
            cancel.addActionListener(e -> dispose());
            p.add(ok);
            p.add(cancel);
            return p;
        }

        @Override
        protected void apply(Font font) {
            selectedFont = font;
        }
    }
}
