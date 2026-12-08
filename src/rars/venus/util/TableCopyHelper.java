package rars.venus.util;

import javax.swing.*;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Installs Ctrl/Cmd+C and right-click Copy Column / Copy Selected / Copy All support on JTables.
 */
public final class TableCopyHelper {
    private TableCopyHelper() {
    }

    public static void install(JTable table, int skipModelColumn) {
        KeyStroke copyKey = KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        table.getInputMap(JComponent.WHEN_FOCUSED).put(copyKey, "copySelectedRows");
        table.getActionMap().put("copySelectedRows", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copyRows(table, false, skipModelColumn);
            }
        });

        final int[] lastClickedCol = {0};
        JPopupMenu popup = new JPopupMenu();
        JMenuItem copyColItem = new JMenuItem("Copy Column");
        copyColItem.addActionListener(e -> copyColumn(table, lastClickedCol[0]));
        JMenuItem copySelItem = new JMenuItem("Copy Selected Rows");
        copySelItem.addActionListener(e -> copyRows(table, false, skipModelColumn));
        JMenuItem copyAllItem = new JMenuItem("Copy All Rows");
        copyAllItem.addActionListener(e -> copyRows(table, true, skipModelColumn));
        popup.add(copyColItem);
        popup.addSeparator();
        popup.add(copySelItem);
        popup.add(copyAllItem);

        MouseAdapter popupTrigger = new MouseAdapter() {
            private void maybeShow(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int col = table.columnAtPoint(e.getPoint());
                    if (col >= 0 && col < table.getColumnCount()) {
                        lastClickedCol[0] = col;
                        String name = table.getColumnName(col);
                        copyColItem.setText("Copy Column (" + name + ")");
                    }
                    popup.show(e.getComponent(), e.getX(), e.getY());
                }
            }

            @Override public void mousePressed(MouseEvent e) { maybeShow(e); }
            @Override public void mouseReleased(MouseEvent e) { maybeShow(e); }
        };

        table.addMouseListener(popupTrigger);
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.addMouseListener(popupTrigger);
        }
    }

    private static void copyColumn(JTable table, int viewCol) {
        if (viewCol < 0 || viewCol >= table.getColumnCount()) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < table.getRowCount(); r++) {
            Object val = table.getValueAt(r, viewCol);
            sb.append(val == null ? "" : val.toString()).append('\n');
        }
        setClipboard(sb.toString());
    }

    private static void copyRows(JTable table, boolean allRows, int skipModelColumn) {
        int[] rows;
        if (allRows || table.getSelectedRowCount() == 0) {
            rows = new int[table.getRowCount()];
            for (int i = 0; i < rows.length; i++) rows[i] = i;
        } else {
            rows = table.getSelectedRows();
        }
        StringBuilder sb = new StringBuilder();
        for (int r : rows) {
            boolean first = true;
            for (int c = 0; c < table.getColumnCount(); c++) {
                if (skipModelColumn >= 0 && table.convertColumnIndexToModel(c) == skipModelColumn) {
                    continue;
                }
                if (!first) sb.append('\t');
                Object val = table.getValueAt(r, c);
                sb.append(val == null ? "" : val.toString());
                first = false;
            }
            sb.append('\n');
        }
        setClipboard(sb.toString());
    }

    private static void setClipboard(String text) {
        StringSelection sel = new StringSelection(text);
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(sel, sel);
    }
}
