package rars.venus.util;

import javax.swing.*;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;

/**
 * Enables row/column selection, Ctrl/Cmd+C, and right-click Copy Column / Copy Selected / Copy All on JTables.
 */
public final class TableCopyHelper {
    private TableCopyHelper() {
    }

    public static void install(JTable table, int skipModelColumn) {
        install(table, skipModelColumn, true, null);
    }

    public static void install(JTable table, int skipModelColumn, boolean headerClickSelectsColumn) {
        install(table, skipModelColumn, headerClickSelectsColumn, null);
    }

    public static void install(JTable table, int skipModelColumn, boolean headerClickSelectsColumn,
                               BiConsumer<JPopupMenu, Point> popupCustomizer) {
        table.setRowSelectionAllowed(true);
        table.setColumnSelectionAllowed(true);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);

        KeyStroke copyKey = KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        table.getInputMap(JComponent.WHEN_FOCUSED).put(copyKey, "copySelection");
        table.getActionMap().put("copySelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                copySelection(table, skipModelColumn);
            }
        });

        final int[] lastClickedCol = {0};

        MouseAdapter popupTrigger = new MouseAdapter() {
            private void maybeShow(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    JPopupMenu popup = new JPopupMenu();
                    int col = table.columnAtPoint(e.getPoint());
                    String copyColLabel = "Copy Column";
                    if (col >= 0 && col < table.getColumnCount()) {
                        lastClickedCol[0] = col;
                        copyColLabel = "Copy Column (" + table.getColumnName(col) + ")";
                    }
                    JMenuItem copyColItem = new JMenuItem(copyColLabel);
                    copyColItem.addActionListener(ev -> copyColumn(table, lastClickedCol[0]));
                    JMenuItem copySelItem = new JMenuItem("Copy Selected");
                    copySelItem.addActionListener(ev -> copySelection(table, skipModelColumn));
                    JMenuItem copyAllItem = new JMenuItem("Copy All");
                    copyAllItem.addActionListener(ev -> copyAll(table, skipModelColumn));
                    popup.add(copyColItem);
                    popup.addSeparator();
                    popup.add(copySelItem);
                    popup.add(copyAllItem);
                    if (popupCustomizer != null && e.getComponent() == table) {
                        popupCustomizer.accept(popup, e.getPoint());
                    }
                    popup.show(e.getComponent(), e.getX(), e.getY());
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                maybeShow(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeShow(e);
            }

            @Override
            public void mouseClicked(MouseEvent e) {
                if (!headerClickSelectsColumn || !SwingUtilities.isLeftMouseButton(e)
                        || !(e.getSource() instanceof JTableHeader) || table.getRowCount() == 0) {
                    return;
                }
                JTableHeader hdr = (JTableHeader) e.getSource();
                if (hdr.getResizingColumn() != null) {
                    return;
                }
                int col = table.columnAtPoint(e.getPoint());
                if (col < 0 || col >= table.getColumnCount()) {
                    return;
                }
                if (skipModelColumn >= 0 && table.convertColumnIndexToModel(col) == skipModelColumn) {
                    return;
                }
                if ((e.getModifiersEx() & Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()) != 0) {
                    table.addColumnSelectionInterval(col, col);
                } else {
                    table.setColumnSelectionInterval(col, col);
                }
                table.setRowSelectionInterval(0, table.getRowCount() - 1);
            }
        };

        table.addMouseListener(popupTrigger);
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.addMouseListener(popupTrigger);
            FontMetrics fm = header.getFontMetrics(header.getFont());
            for (int c = 0; c < table.getColumnCount(); c++) {
                String name = table.getColumnName(c);
                if (name != null) {
                    int minHeaderWidth = fm.stringWidth(name) + 18;
                    javax.swing.table.TableColumn col = table.getColumnModel().getColumn(c);
                    if (col.getPreferredWidth() < minHeaderWidth) {
                        col.setPreferredWidth(minHeaderWidth);
                    }
                }
            }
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

    private static void copySelection(JTable table, int skipModelColumn) {
        if (table.getSelectedRowCount() == 0) {
            copyAll(table, skipModelColumn);
            return;
        }
        int[] rows = table.getSelectedRows();
        int[] cols = table.getSelectedColumnCount() > 0 ? table.getSelectedColumns() : allColumns(table);
        copyGrid(table, rows, cols, skipModelColumn);
    }

    private static void copyAll(JTable table, int skipModelColumn) {
        int[] rows = new int[table.getRowCount()];
        for (int i = 0; i < rows.length; i++) rows[i] = i;
        copyGrid(table, rows, allColumns(table), skipModelColumn);
    }

    private static int[] allColumns(JTable table) {
        int[] cols = new int[table.getColumnCount()];
        for (int i = 0; i < cols.length; i++) cols[i] = i;
        return cols;
    }

    private static void copyGrid(JTable table, int[] rows, int[] cols, int skipModelColumn) {
        StringBuilder sb = new StringBuilder();
        for (int r : rows) {
            boolean first = true;
            for (int c : cols) {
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
