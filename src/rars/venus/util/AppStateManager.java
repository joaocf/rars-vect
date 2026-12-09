package rars.venus.util;

import rars.Globals;
import rars.Settings;
import rars.venus.*;
import rars.venus.registers.*;

import javax.swing.*;
import java.awt.*;
import java.beans.PropertyVetoException;
import java.io.File;
import java.util.*;
import java.util.List;
import java.util.prefs.Preferences;

/**
 * Persists and restores application state (window arrangement, value format choices,
 * open working files) and the recently opened files list via Java Preferences.
 */
public final class AppStateManager {
    public static final int MAX_RECENT_FILES = 10;

    private static final Preferences PREFS = Preferences.userNodeForPackage(AppStateManager.class);

    private static final String KEY_RECENT_FILES = "recentFiles";
    private static final String KEY_HAS_STATE = "hasSavedState";

    private static final String KEY_FRAME_STATE = "frameExtendedState";
    private static final String KEY_FRAME_BOUNDS = "frameBounds";
    private static final String KEY_SPLITTER = "splitterDivider";
    private static final String KEY_HORIZON_SPLITTER = "horizonSplitterDivider";
    private static final String KEY_REG_TAB = "registersTabIndex";
    private static final String KEY_MAIN_TAB = "mainTabIndex";
    private static final String KEY_LABEL_VISIBLE = "labelWindowVisible";

    private static final String KEY_TEXT_FRAME = "textSegmentBounds";
    private static final String KEY_DATA_FRAME = "dataSegmentBounds";
    private static final String KEY_LABEL_FRAME = "labelValuesBounds";

    private static final String KEY_REGS_FMT = "regsFormat";
    private static final String KEY_REGS_OVR = "regsOverrides";
    private static final String KEY_REGS_LANE = "regsLaneMode";
    private static final String KEY_REGS_LANE_OVR = "regsLaneOverrides";
    private static final String KEY_FP_FMT = "fpFormat";
    private static final String KEY_FP_OVR = "fpOverrides";
    private static final String KEY_CSR_FMT = "csrFormat";
    private static final String KEY_CSR_OVR = "csrOverrides";
    private static final String KEY_VEC_SEW = "vecSew";
    private static final String KEY_VEC_FMT = "vecFormat";
    private static final String KEY_VEC_OVR = "vecOverrides";
    private static final String KEY_DATA_FMT = "dataFormat";
    private static final String KEY_DATA_BASE = "dataBaseIndex";
    private static final String KEY_DATA_OVR = "dataOverrides";

    private static final String KEY_OPEN_FILES = "openFiles";
    private static final String KEY_ACTIVE_FILE = "activeFile";

    private AppStateManager() {
    }

    // --- Recent files ---

    public static List<String> getRecentFiles() {
        String raw = PREFS.get(KEY_RECENT_FILES, "");
        List<String> result = new ArrayList<>();
        if (raw.isEmpty()) {
            return result;
        }
        for (String line : raw.split("\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && !result.contains(trimmed)) {
                result.add(trimmed);
            }
        }
        return result;
    }

    public static void addRecentFile(String path) {
        if (path == null || path.trim().isEmpty()) {
            return;
        }
        String canonical = canonicalize(path);
        List<String> files = getRecentFiles();
        files.remove(canonical);
        files.add(0, canonical);
        while (files.size() > MAX_RECENT_FILES) {
            files.remove(files.size() - 1);
        }
        putBounded(KEY_RECENT_FILES, String.join("\n", files));
    }

    public static void clearRecentFiles() {
        PREFS.remove(KEY_RECENT_FILES);
    }

    // --- App state persistence ---

    public static boolean hasSavedState() {
        return PREFS.getBoolean(KEY_HAS_STATE, false);
    }

    public static void saveState(VenusUI ui) {
        String[] openPaths = ui.getEditor().getOpenFilePaths();
        EditPane activePane = ui.getMainPane().getEditPane();
        String activePath = (activePane != null && !activePane.isNew()) ? activePane.getPathname() : "";
        saveStateWithFiles(ui, openPaths, activePath);
    }

    public static void saveStateWithFiles(VenusUI ui, String[] openPaths, String activePath) {
        PREFS.putBoolean(KEY_HAS_STATE, true);

        // 1. Window arrangement
        int extState = ui.getExtendedState();
        PREFS.putInt(KEY_FRAME_STATE, extState);
        if ((extState & Frame.MAXIMIZED_BOTH) == 0) {
            Rectangle b = ui.getBounds();
            PREFS.put(KEY_FRAME_BOUNDS, b.x + "," + b.y + "," + b.width + "," + b.height);
        }
        PREFS.putInt(KEY_SPLITTER, ui.getSplitter().getDividerLocation());
        PREFS.putInt(KEY_HORIZON_SPLITTER, ui.getHorizonSplitter().getDividerLocation());

        RegistersPane regPane = ui.getRegistersPane();
        PREFS.putInt(KEY_REG_TAB, regPane.getSelectedIndex());

        MainPane mainPane = ui.getMainPane();
        PREFS.putInt(KEY_MAIN_TAB, mainPane.getSelectedIndex());

        ExecutePane execPane = mainPane.getExecutePane();
        PREFS.putBoolean(KEY_LABEL_VISIBLE, execPane.isLabelWindowVisible());
        saveInternalFrame(KEY_TEXT_FRAME, execPane.getTextSegmentWindow());
        saveInternalFrame(KEY_DATA_FRAME, execPane.getDataSegmentWindow());
        saveInternalFrame(KEY_LABEL_FRAME, execPane.getLabelsWindow());

        // 2. Format choices
        RegistersWindow regsWin = regPane.getRegistersWindow();
        PREFS.put(KEY_REGS_FMT, regsWin.getWindowFormat().name());
        putBounded(KEY_REGS_OVR, serializeIntMap(regsWin.getRowOverrides()));
        PREFS.put(KEY_REGS_LANE, regsWin.getWindowLaneMode().name());
        putBounded(KEY_REGS_LANE_OVR, serializeLaneMap(regsWin.getLaneOverrides()));

        FloatingPointWindow fpWin = regPane.getFloatingPointWindow();
        PREFS.put(KEY_FP_FMT, fpWin.getWindowFormat().name());
        putBounded(KEY_FP_OVR, serializeIntMap(fpWin.getRowOverrides()));

        ControlAndStatusWindow csrWin = regPane.getControlAndStatusWindow();
        PREFS.put(KEY_CSR_FMT, csrWin.getWindowFormat().name());
        putBounded(KEY_CSR_OVR, serializeIntMap(csrWin.getRowOverrides()));

        VectorWindow vecWin = regPane.getVectorWindow();
        PREFS.put(KEY_VEC_SEW, vecWin.getSelectedSew() != null ? vecWin.getSelectedSew() : "Auto");
        PREFS.put(KEY_VEC_FMT, vecWin.getWindowFormat().name());
        putBounded(KEY_VEC_OVR, serializeIntMap(vecWin.getRowOverrides()));

        DataSegmentWindow dataWin = execPane.getDataSegmentWindow();
        PREFS.put(KEY_DATA_FMT, dataWin.getWindowFormat().name());
        PREFS.putInt(KEY_DATA_BASE, dataWin.getBaseAddressIndex());
        putBounded(KEY_DATA_OVR, serializeIntMap(dataWin.getCellOverrides()));

        // 3. Working files
        List<String> validOpen = new ArrayList<>();
        if (openPaths != null) {
            for (String p : openPaths) {
                if (p != null && !p.trim().isEmpty()) {
                    File f = new File(p);
                    if (f.exists() && f.isFile()) {
                        validOpen.add(canonicalize(p));
                    }
                }
            }
        }
        putBounded(KEY_OPEN_FILES, String.join("\n", validOpen));
        PREFS.put(KEY_ACTIVE_FILE, (activePath != null && !activePath.trim().isEmpty()) ? canonicalize(activePath) : "");
    }

    public static void restoreLayoutAndFormats(VenusUI ui) {
        if (!hasSavedState()) {
            return;
        }

        // 1. Window arrangement
        String boundsStr = PREFS.get(KEY_FRAME_BOUNDS, "");
        int[] rect = parseInts(boundsStr, 4);
        if (rect != null && rect[2] > 100 && rect[3] > 100) {
            ui.setBounds(rect[0], rect[1], rect[2], rect[3]);
        }
        int extState = PREFS.getInt(KEY_FRAME_STATE, Frame.MAXIMIZED_BOTH);
        ui.setExtendedState(extState);

        int splitLoc = PREFS.getInt(KEY_SPLITTER, -1);
        if (splitLoc > 0) {
            ui.getSplitter().setDividerLocation(splitLoc);
        }
        int horizLoc = PREFS.getInt(KEY_HORIZON_SPLITTER, -1);
        if (horizLoc > 0) {
            ui.getHorizonSplitter().setDividerLocation(horizLoc);
        }

        RegistersPane regPane = ui.getRegistersPane();
        int regTab = PREFS.getInt(KEY_REG_TAB, 0);
        if (regTab >= 0 && regTab < regPane.getTabCount()) {
            regPane.setSelectedIndex(regTab);
        }

        MainPane mainPane = ui.getMainPane();
        ExecutePane execPane = mainPane.getExecutePane();

        boolean labelVis = PREFS.getBoolean(KEY_LABEL_VISIBLE,
                Globals.getSettings().getBooleanSetting(Settings.Bool.LABEL_WINDOW_VISIBILITY));
        execPane.setLabelWindowVisibility(labelVis);
        ui.syncLabelWindowMenu(labelVis);

        boolean restoredAnyFrame = false;
        restoredAnyFrame |= restoreInternalFrame(KEY_TEXT_FRAME, execPane.getTextSegmentWindow());
        restoredAnyFrame |= restoreInternalFrame(KEY_DATA_FRAME, execPane.getDataSegmentWindow());
        restoredAnyFrame |= restoreInternalFrame(KEY_LABEL_FRAME, execPane.getLabelsWindow());
        if (restoredAnyFrame) {
            execPane.setCustomBoundsRestored(true);
        }

        // 2. Format choices
        RegistersWindow regsWin = regPane.getRegistersWindow();
        regsWin.setWindowFormat(parseFormat(PREFS.get(KEY_REGS_FMT, ValueFormat.GLOBAL.name()), ValueFormat.GLOBAL));
        regsWin.setRowOverrides(parseIntMap(PREFS.get(KEY_REGS_OVR, "")));
        regsWin.setWindowLaneMode(parseLaneMode(PREFS.get(KEY_REGS_LANE, LaneMode.SCALAR.name()), LaneMode.SCALAR));
        regsWin.setLaneOverrides(parseLaneMap(PREFS.get(KEY_REGS_LANE_OVR, "")));

        FloatingPointWindow fpWin = regPane.getFloatingPointWindow();
        fpWin.setWindowFormat(parseFormat(PREFS.get(KEY_FP_FMT, ValueFormat.GLOBAL.name()), ValueFormat.GLOBAL));
        fpWin.setRowOverrides(parseIntMap(PREFS.get(KEY_FP_OVR, "")));

        ControlAndStatusWindow csrWin = regPane.getControlAndStatusWindow();
        csrWin.setWindowFormat(parseFormat(PREFS.get(KEY_CSR_FMT, ValueFormat.GLOBAL.name()), ValueFormat.GLOBAL));
        csrWin.setRowOverrides(parseIntMap(PREFS.get(KEY_CSR_OVR, "")));

        VectorWindow vecWin = regPane.getVectorWindow();
        vecWin.setSelectedSew(PREFS.get(KEY_VEC_SEW, "Auto"));
        vecWin.setWindowFormat(parseFormat(PREFS.get(KEY_VEC_FMT, ValueFormat.HEX.name()), ValueFormat.HEX));
        vecWin.setRowOverrides(parseIntMap(PREFS.get(KEY_VEC_OVR, "")));

        DataSegmentWindow dataWin = execPane.getDataSegmentWindow();
        dataWin.setWindowFormat(parseFormat(PREFS.get(KEY_DATA_FMT, ValueFormat.GLOBAL.name()), ValueFormat.GLOBAL));
        int baseIdx = PREFS.getInt(KEY_DATA_BASE, -1);
        if (baseIdx >= 0) {
            dataWin.setBaseAddressIndex(baseIdx);
        }
        dataWin.setCellOverrides(parseIntMap(PREFS.get(KEY_DATA_OVR, "")));
    }

    public static void restoreWorkingFiles(VenusUI ui) {
        if (!hasSavedState()) {
            return;
        }
        String rawFiles = PREFS.get(KEY_OPEN_FILES, "");
        if (rawFiles.isEmpty()) {
            return;
        }
        ArrayList<String> toOpen = new ArrayList<>();
        for (String line : rawFiles.split("\n")) {
            String p = line.trim();
            if (!p.isEmpty() && new File(p).isFile()) {
                toOpen.add(p);
            }
        }
        if (!toOpen.isEmpty()) {
            ui.getEditor().open(toOpen);
            String active = PREFS.get(KEY_ACTIVE_FILE, "");
            if (!active.isEmpty()) {
                EditTabbedPane tabbed = (EditTabbedPane) ui.getMainPane().getEditTabbedPane();
                EditPane activePane = tabbed.getEditPaneForFile(active);
                if (activePane != null) {
                    tabbed.setSelectedComponent(activePane);
                }
            }
        }
    }

    public static void resetLayout(VenusUI ui) {
        ui.setExtendedState(Frame.MAXIMIZED_BOTH);
        ui.getSplitter().resetToPreferredSizes();
        ui.getHorizonSplitter().resetToPreferredSizes();
        ExecutePane execPane = ui.getMainPane().getExecutePane();
        execPane.setCustomBoundsRestored(false);
        execPane.setWindowBounds();
    }

    // --- Helpers ---

    private static void saveInternalFrame(String key, JInternalFrame frame) {
        if (frame == null) {
            return;
        }
        Rectangle b = frame.isMaximum() ? frame.getNormalBounds() : frame.getBounds();
        if (b == null) {
            b = frame.getBounds();
        }
        PREFS.put(key, b.x + "," + b.y + "," + b.width + "," + b.height + ","
                + (frame.isIcon() ? 1 : 0) + "," + (frame.isMaximum() ? 1 : 0));
    }

    private static boolean restoreInternalFrame(String key, JInternalFrame frame) {
        if (frame == null) {
            return false;
        }
        int[] vals = parseInts(PREFS.get(key, ""), 6);
        if (vals == null || vals[2] <= 0 || vals[3] <= 0) {
            return false;
        }
        try {
            frame.setMaximum(false);
            frame.setIcon(false);
        } catch (PropertyVetoException ignored) {
        }
        frame.setBounds(vals[0], vals[1], vals[2], vals[3]);
        try {
            if (vals[4] == 1) {
                frame.setIcon(true);
            } else if (vals[5] == 1) {
                frame.setMaximum(true);
            }
        } catch (PropertyVetoException ignored) {
        }
        return true;
    }

    private static String serializeIntMap(Map<Integer, ValueFormat> map) {
        if (map == null || map.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, ValueFormat> entry : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue().name());
        }
        return sb.toString();
    }

    private static Map<Integer, ValueFormat> parseIntMap(String raw) {
        Map<Integer, ValueFormat> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                try {
                    int key = Integer.parseInt(pair.substring(0, eq));
                    ValueFormat fmt = ValueFormat.valueOf(pair.substring(eq + 1));
                    map.put(key, fmt);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return map;
    }

    private static ValueFormat parseFormat(String name, ValueFormat fallback) {
        if (name == null || name.isEmpty()) {
            return fallback;
        }
        try {
            return ValueFormat.valueOf(name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static String serializeLaneMap(Map<Integer, LaneMode> map) {
        if (map == null || map.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, LaneMode> entry : map.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(entry.getKey()).append('=').append(entry.getValue().name());
        }
        return sb.toString();
    }

    private static Map<Integer, LaneMode> parseLaneMap(String raw) {
        Map<Integer, LaneMode> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                try {
                    int key = Integer.parseInt(pair.substring(0, eq));
                    LaneMode mode = LaneMode.valueOf(pair.substring(eq + 1));
                    map.put(key, mode);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return map;
    }

    private static LaneMode parseLaneMode(String name, LaneMode fallback) {
        if (name == null || name.isEmpty()) {
            return fallback;
        }
        try {
            return LaneMode.valueOf(name);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private static int[] parseInts(String raw, int count) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        String[] parts = raw.split(",");
        if (parts.length != count) {
            return null;
        }
        int[] out = new int[count];
        try {
            for (int i = 0; i < count; i++) {
                out[i] = Integer.parseInt(parts[i].trim());
            }
            return out;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String canonicalize(String path) {
        try {
            return new File(path).getCanonicalPath();
        } catch (Exception e) {
            return path;
        }
    }

    private static void putBounded(String key, String value) {
        if (value == null) {
            value = "";
        }
        int max = Preferences.MAX_VALUE_LENGTH - 64;
        if (value.length() > max) {
            int cut = value.lastIndexOf('\n', max);
            if (cut < 0) {
                cut = value.lastIndexOf(';', max);
            }
            value = (cut > 0) ? value.substring(0, cut) : value.substring(0, max);
        }
        PREFS.put(key, value);
    }
}
