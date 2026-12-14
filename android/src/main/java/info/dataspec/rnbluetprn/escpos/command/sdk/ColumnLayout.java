package info.dataspec.rnbluetprn.escpos.command.sdk;

import java.util.ArrayList;
import java.util.List;

/** Lays out printColumn text in character cells. Plain Java, so it can be tested off-device. */
public final class ColumnLayout {

    private ColumnLayout() {
    }

    /** Characters that fit on one line: font A is 12 dots wide, font B 9, times the width multiplier. */
    public static int maxChars(int deviceWidth, int fontType, int widthTimes) {
        int charDots = (fontType == 1 || fontType == 49) ? 9 : 12;
        return deviceWidth / (charDots * (widthTimes + 1));
    }

    /**
     * Wraps and aligns each column, then joins the columns row by row.
     *
     * @return every row ending in "\n\r"; empty when all texts are empty
     */
    public static String layout(int[] widths, int[] aligns, String[] texts) {
        List<List<String>> table = new ArrayList<List<String>>();
        int maxRowCount = 0;
        for (int i = 0; i < widths.length; i++) {
            List<String> column = formatColumn(widths[i], aligns[i], texts[i]);
            maxRowCount = Math.max(maxRowCount, column.size());
            table.add(column);
        }

        StringBuilder block = new StringBuilder();
        for (int row = 0; row < maxRowCount; row++) {
            for (int column = 0; column < table.size(); column++) {
                List<String> rows = table.get(column);
                if (row < rows.size()) {
                    block.append(rows.get(row));
                } else {
                    appendSpaces(block, widths[column]);
                }
            }
            block.append("\n\r");
        }
        return block.toString();
    }

    private static List<String> formatColumn(int columnWidth, int align, String text) {
        int padding = 1;
        int width = columnWidth - padding; // 1 char padding

        List<String> formatted = new ArrayList<String>();
        int shorter = 0; // wide characters in the current piece; each takes two cells
        int counter = 0;
        StringBuilder piece = new StringBuilder();
        for (int c = 0; c < text.length(); c++) {
            char ch = text.charAt(c);
            int cells = isWide(ch) ? 2 : 1;
            if (cells == 2) {
                shorter++;
            }
            piece.append(ch);

            if (counter + cells < width) {
                counter += cells;
            } else {
                formatted.add(alignPiece(piece.toString(), shorter, width, padding, align));
                piece.setLength(0);
                counter = 0;
                shorter = 0;
            }
        }
        if (piece.length() > 0) {
            formatted.add(alignPiece(piece.toString(), shorter, width, padding, align));
        }
        return formatted;
    }

    private static String alignPiece(String piece, int shorter, int width, int padding, int align) {
        StringBuilder cell = new StringBuilder();
        appendSpaces(cell, width + padding - shorter);

        int room = width - shorter;
        int start = 0;
        if (align == 1 && piece.length() < room) {
            start = (room - piece.length()) / 2;
        } else if (align == 2 && piece.length() < room) {
            start = room - piece.length();
        }
        cell.replace(start, start + piece.length(), piece);
        return cell.toString();
    }

    private static void appendSpaces(StringBuilder out, int count) {
        for (int i = 0; i < count; i++) {
            out.append(' ');
        }
    }

    /** Chinese characters and full-width symbols, judged by Unicode block. */
    private static boolean isWide(char c) {
        Character.UnicodeBlock ub = Character.UnicodeBlock.of(c);
        return ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                || ub == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
                || ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                || ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B
                || ub == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
                || ub == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS
                || ub == Character.UnicodeBlock.GENERAL_PUNCTUATION;
    }
}
