
package info.dataspec.rnbluetprn.escpos;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.util.Log;
import info.dataspec.rnbluetprn.BluetoothService;
import info.dataspec.rnbluetprn.BluetoothServiceStateObserver;
import info.dataspec.rnbluetprn.escpos.command.sdk.ColumnLayout;
import info.dataspec.rnbluetprn.escpos.command.sdk.Command;
import info.dataspec.rnbluetprn.escpos.command.sdk.PrintPicture;
import info.dataspec.rnbluetprn.escpos.command.sdk.PrinterCommand;
import com.facebook.react.bridge.*;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.annotation.Nullable;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.util.*;

public class RNBluetoothEscposPrinterModule extends ReactContextBaseJavaModule
        implements BluetoothServiceStateObserver {
    private static final String TAG = "BluetoothEscposPrinter";

    public static final int WIDTH_58 = 384;
    public static final int WIDTH_80 = 576;
    /** Single-byte Latin default (was GBK). Pass options.encoding + options.codepage for anything else. */
    private static final String DEFAULT_ENCODING = "ISO-8859-1";
    private final ReactApplicationContext reactContext;
    /******************************************************************************************************/

    private int deviceWidth = WIDTH_58;
    private BluetoothService mService;


    public RNBluetoothEscposPrinterModule(ReactApplicationContext reactContext,
                                          BluetoothService bluetoothService) {
        super(reactContext);
        this.reactContext = reactContext;
        this.mService = bluetoothService;
        this.mService.addStateObserver(this);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        mService.removeStateObserver(this);
    }

    @Override
    public String getName() {
        return "BluetoothEscposPrinter";
    }


    @Override
    public
    @Nullable
    Map<String, Object> getConstants() {
        Map<String, Object> constants = new HashMap<>();
        constants.put("width58", WIDTH_58);
        constants.put("width80", WIDTH_80);
        return constants;
    }

    @ReactMethod
    public void printerInit(final Promise promise){
        sendAndSettle(PrinterCommand.POS_Set_PrtInit(), promise);
    }

    @ReactMethod
    public void printAndFeed(int feed,final Promise promise){
        sendAndSettle(PrinterCommand.POS_Set_PrtAndFeedPaper(feed), promise);
    }

    @ReactMethod
    public void printerLeftSpace(int sp,final Promise promise){
        sendAndSettle(PrinterCommand.POS_Set_LeftSP(sp), promise);
    }

    @ReactMethod
    public void printerLineSpace(int sp,final Promise promise){
        byte[] command = PrinterCommand.POS_Set_DefLineSpace();
        if(sp>0){
            command = PrinterCommand.POS_Set_LineSpace(sp);
        }
        sendAndSettle(command, promise);
    }

    /**
     * Under line switch, 0-off,1-on,2-deeper
     * @param line 0-off,1-on,2-deeper
     */
    @ReactMethod
    public void printerUnderLine(int line,final Promise promise){
        sendAndSettle(PrinterCommand.POS_Set_UnderLine(line), promise);
    }

    /**
     * When n=0 or 48, left justification is enabled
     * When n=1 or 49, center justification is enabled
     * When n=2 or 50, right justification is enabled
     * @param align
     * @param promise
     */
    @ReactMethod
    public void printerAlign(int align,final Promise promise){
        sendAndSettle(PrinterCommand.POS_S_Align(align), promise);
    }


    @ReactMethod
    public void printText(String text, @Nullable  ReadableMap options, final Promise promise) {
        try {
            String encoding = DEFAULT_ENCODING;
            int codepage = 0;
            int widthTimes = 0;
            int heigthTimes=0;
            int fonttype=0;
            if(options!=null) {
                encoding = options.hasKey("encoding") ? options.getString("encoding") : DEFAULT_ENCODING;
                codepage = options.hasKey("codepage") ? options.getInt("codepage") : 0;
                widthTimes = options.hasKey("widthtimes") ? options.getInt("widthtimes") : 0;
                heigthTimes = options.hasKey("heigthtimes") ? options.getInt("heigthtimes") : 0;
                fonttype = options.hasKey("fonttype") ? options.getInt("fonttype") : 0;
            }
            String toPrint = text;
//            if ("UTF-8".equalsIgnoreCase(encoding)) {
//                byte[] b = text.getBytes("UTF-8");
//                toPrint = new String(b, Charset.forName(encoding));
//            }

            if (toPrint.isEmpty()) {
                promise.resolve(null);
                return;
            }
            sendAndSettle(PrinterCommand.POS_Print_Text(toPrint, encoding, codepage, widthTimes, heigthTimes, fonttype), promise);
        }catch (Exception e){
            Log.e(TAG, "printText failed", e);
            promise.reject("INVALID_ARGUMENT", "printText: " + e.getMessage(), e);
        }
    }

    @ReactMethod
    public void printColumn(ReadableArray columnWidths,ReadableArray columnAligns,ReadableArray columnTexts,
                            @Nullable ReadableMap options,final Promise promise){
        try {
            buildAndSendColumns(columnWidths, columnAligns, columnTexts, options, promise);
        } catch (Exception e) {
            Log.e(TAG, "printColumn failed", e);
            promise.reject("INVALID_ARGUMENT", "printColumn: " + e.getMessage(), e);
        }
    }

    private void buildAndSendColumns(ReadableArray columnWidths, ReadableArray columnAligns, ReadableArray columnTexts,
                                     @Nullable ReadableMap options, Promise promise) {
        if(columnWidths.size()!=columnTexts.size() || columnWidths.size()!=columnAligns.size()){
            promise.reject("COLUMN_WIDTHS_ALIGNS_AND_TEXTS_NOT_MATCH");
            return;
        }
        String encoding = DEFAULT_ENCODING;
        int codepage = 0;
        int widthTimes = 0;
        int heigthTimes = 0;
        int fonttype = 0;
        if (options != null) {
            encoding = options.hasKey("encoding") ? options.getString("encoding") : DEFAULT_ENCODING;
            codepage = options.hasKey("codepage") ? options.getInt("codepage") : 0;
            widthTimes = options.hasKey("widthtimes") ? options.getInt("widthtimes") : 0;
            heigthTimes = options.hasKey("heigthtimes") ? options.getInt("heigthtimes") : 0;
            fonttype = options.hasKey("fonttype") ? options.getInt("fonttype") : 0;
        }

        int count = columnWidths.size();
        int[] widths = new int[count];
        int[] aligns = new int[count];
        String[] texts = new String[count];
        int totalLen = 0;
        for (int i = 0; i < count; i++) {
            widths[i] = columnWidths.getInt(i);
            aligns[i] = columnAligns.getInt(i);
            texts[i] = columnTexts.getString(i);
            totalLen += widths[i];
        }
        if (totalLen > ColumnLayout.maxChars(deviceWidth, fonttype, widthTimes)) {
            promise.reject("COLUNM_WIDTHS_TOO_LARGE");
            return;
        }

        String block = ColumnLayout.layout(widths, aligns, texts);
        if (block.isEmpty()) {
            promise.resolve(null);
            return;
        }
        // one write for all the rows, so a failure cannot resolve part of the block
        sendAndSettle(PrinterCommand.POS_Print_Text(block, encoding, codepage, widthTimes, heigthTimes, fonttype), promise);
    }

    @ReactMethod
    public void setWidth(int width) {
        deviceWidth = width;
    }

    @ReactMethod
    public void printPic(String base64encodeStr, @Nullable  ReadableMap options, final Promise promise) {
        byte[] bytes;
        try {
            bytes = Base64.decode(base64encodeStr, Base64.DEFAULT);
        } catch (IllegalArgumentException e) {
            promise.reject("INVALID_BASE64", "printPic expects a base64 encoded image");
            return;
        }
        try {
            int width = 0;
            int leftPadding = 0;
            if(options!=null){
                width = options.hasKey("width") ? options.getInt("width") : 0;
                leftPadding = options.hasKey("left")?options.getInt("left") : 0;
            }

            //cannot larger then devicesWith;
            if(width > deviceWidth || width == 0){
                width = deviceWidth;
            }

            Bitmap mBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (mBitmap == null) {
                promise.reject("INVALID_IMAGE", "printPic could not decode the image");
                return;
            }
            // one write, so one promise covers the whole image job
            ByteArrayOutputStream job = new ByteArrayOutputStream();
            job.write(Command.ESC_Init);
            job.write(Command.LF);
            job.write(PrintPicture.POS_PrintBMP(mBitmap, width, 0, leftPadding));
            job.write(PrinterCommand.POS_Set_PrtAndFeedPaper(30));
            job.write(PrinterCommand.POS_Set_Cut(1));
            job.write(PrinterCommand.POS_Set_PrtInit());
            sendAndSettle(job.toByteArray(), promise);
        } catch (Exception e) {
            Log.e(TAG, "printPic failed", e);
            promise.reject("PRINT_FAILED", e);
        }
    }


    @ReactMethod
    public void selfTest(@Nullable Callback cb) {
        final Callback callback = cb;
        mService.write(PrinterCommand.POS_Set_PrtSelfTest(), new BluetoothService.WriteCallback() {
            @Override
            public void onResult(int result) {
                if (callback != null) {
                    callback.invoke(result == BluetoothService.WRITE_OK);
                }
            }
        });
    }

    /**
     * Rotate 90 degree, 0-no rotate, 1-rotate
     * @param rotate  0-no rotate, 1-rotate
     */
    @ReactMethod
    public void rotate(int rotate,final Promise promise) {
        sendAndSettle(PrinterCommand.POS_Set_Rotate(rotate), promise);
    }

    @ReactMethod
    public void setBlob(int weight,final Promise promise) {
        sendAndSettle(PrinterCommand.POS_Set_Bold(weight), promise);
    }

    @ReactMethod
    public void printQRCode(String content, int size, int correctionLevel, final Promise promise) {
        try {
            // Convert the input text to a QR code
            Hashtable<EncodeHintType, Object> hints = new Hashtable<EncodeHintType, Object>();
            hints.put(EncodeHintType.CHARACTER_SET, "utf-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.forBits(correctionLevel));
            BitMatrix bitMatrix = new QRCodeWriter().encode(content,
                    BarcodeFormat.QR_CODE, size, size, hints);

            int width = bitMatrix.getWidth();
            int height = bitMatrix.getHeight();

            int[] pixels = new int[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    if (bitMatrix.get(x, y)) {
                        pixels[y * width + x] = 0xff000000;
                    } else {
                        pixels[y * width + x] = 0xffffffff;
                    }
                }
            }

            Bitmap bitmap = Bitmap.createBitmap(width, height,
                    Bitmap.Config.ARGB_8888);

            bitmap.setPixels(pixels, 0, width, 0, 0, width, height);

            //TODO: may need a left padding to align center.
            byte[] data = PrintPicture.POS_PrintBMP(bitmap, size, 0, 0);
            sendAndSettle(data, promise);
        } catch (Exception e) {
            promise.reject(e.getMessage(), e);
        }
    }

    @ReactMethod
    public void printBarCode(String str, int nType, int nWidthX, int nHeight,
                             int nHriFontType, int nHriFontPosition, final Promise promise) {
        byte[] command = str == null || str.length() > 255 ? null
                : PrinterCommand.getBarCodeCommand(str, nType, nWidthX, nHeight, nHriFontType, nHriFontPosition);
        if (command == null) {
            promise.reject("INVALID_ARGUMENT", "printBarCode: empty or too long text, or type/width/height out of range");
            return;
        }
        sendAndSettle(command, promise);
    }

    @ReactMethod
    public void openDrawer(int nMode, int nTime1, int nTime2, final Promise promise) {
        byte[] command = PrinterCommand.POS_Set_Cashbox(nMode, nTime1, nTime2);
        if (command == null) {
            promise.reject("INVALID_ARGUMENT", "openDrawer: mode must be 0-1 and times 0-255");
            return;
        }
        sendAndSettle(command, promise);
    }


    @ReactMethod
    public void cutOnePoint(final Promise promise) {
        sendAndSettle(PrinterCommand.POS_Cut_One_Point(), promise);
    }

    /**
     * Queues the bytes and settles the promise when they are written: NOT_CONNECTED when there
     * is no live connection, WRITE_FAILED when a write was attempted and failed.
     * A null command means a builder refused its arguments.
     */
    private void sendAndSettle(byte[] data, final Promise promise) {
        if (data == null) {
            promise.reject("INVALID_ARGUMENT", "A print option is out of range or the encoding is unknown");
            return;
        }
        mService.write(data, new BluetoothService.WriteCallback() {
            @Override
            public void onResult(int result) {
                if (result == BluetoothService.WRITE_OK) {
                    promise.resolve(null);
                } else if (result == BluetoothService.WRITE_NOT_CONNECTED) {
                    promise.reject("NOT_CONNECTED", "Printer is not connected");
                } else {
                    promise.reject("WRITE_FAILED", "Writing to the printer failed");
                }
            }
        });
    }

    /**
     * Sends a complete, app-built ESC/POS byte buffer in one write: one promise = one bill.
     * @param base64Bytes the raw bytes, base64 encoded
     */
    @ReactMethod
    public void printRaw(String base64Bytes, final Promise promise) {
        byte[] data;
        try {
            data = Base64.decode(base64Bytes, Base64.DEFAULT);
        } catch (IllegalArgumentException e) {
            promise.reject("INVALID_BASE64", "printRaw expects base64 encoded bytes");
            return;
        }
        if (data.length == 0) {
            promise.resolve(null);
            return;
        }
        sendAndSettle(data, promise);
    }

    @Override
    public void onBluetoothServiceStateChanged(int state, Map<String, Object> boundle) {

    }

}
