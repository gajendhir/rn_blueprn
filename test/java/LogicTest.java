import info.dataspec.rnbluetprn.escpos.command.sdk.ColumnLayout;
import info.dataspec.rnbluetprn.escpos.command.sdk.PrinterCommand;

import java.util.Arrays;

/** Off-device checks of the plain-Java print logic. Run by test/java-logic.test.js. */
public class LogicTest {

    private static void equal(Object expected, Object actual, String what) {
        if (!expected.equals(actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but got <" + actual + ">");
        }
    }

    private static String layout(int width, int align, String text) {
        return ColumnLayout.layout(new int[]{width}, new int[]{align}, new String[]{text});
    }

    public static void main(String[] args) {
        equal(32, ColumnLayout.maxChars(384, 0, 0), "58 mm font A");
        equal(42, ColumnLayout.maxChars(384, 1, 0), "58 mm font B");
        equal(42, ColumnLayout.maxChars(384, 49, 0), "font B given as ASCII '1'");
        equal(48, ColumnLayout.maxChars(576, 0, 0), "80 mm font A");
        equal(16, ColumnLayout.maxChars(384, 0, 1), "double width");

        equal("ab    \n\r", layout(6, 0, "ab"), "left");
        equal(" ab   \n\r", layout(6, 1, "ab"), "centre");
        equal("   ab \n\r", layout(6, 2, "ab"), "right");
        equal("abc \n\rde  \n\r", layout(4, 0, "abcde"), "wrap");
        equal("", layout(6, 0, ""), "empty text");
        equal("中  \n\r", layout(4, 0, "中"), "a wide character takes two cells");
        equal("abc 1   \n\rde      \n\r",
                ColumnLayout.layout(new int[]{4, 4}, new int[]{0, 0}, new String[]{"abcde", "1"}),
                "shorter column is padded");

        byte[] text = PrinterCommand.POS_Print_Text("A", "ISO-8859-1", 16, 1, 1, 1);
        equal(Arrays.toString(new byte[]{0x1D, 0x21, 0x11, 0x1B, 0x74, 16, 0x1B, 0x4D, 1, 'A'}),
                Arrays.toString(text), "text command bytes");
        equal(true, PrinterCommand.POS_Print_Text("A", "no-such-charset", 0, 0, 0, 0) == null, "unknown encoding");

        System.out.println("ok");
    }
}
