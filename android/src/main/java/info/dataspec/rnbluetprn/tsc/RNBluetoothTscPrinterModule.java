package info.dataspec.rnbluetprn.tsc;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.util.Log;
import info.dataspec.rnbluetprn.BluetoothService;
import info.dataspec.rnbluetprn.BluetoothServiceStateObserver;
import com.facebook.react.bridge.*;

import java.util.Map;
import java.util.Vector;

/**
 * Created by januslo on 2018/9/22.
 */
public class RNBluetoothTscPrinterModule extends ReactContextBaseJavaModule
implements BluetoothServiceStateObserver{
    private static final String TAG="BluetoothTscPrinter";
    private BluetoothService mService;

    public RNBluetoothTscPrinterModule(ReactApplicationContext reactContext,BluetoothService bluetoothService) {
        super(reactContext);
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
        return "BluetoothTscPrinter";
    }

    @ReactMethod
    public void printLabel(final ReadableMap options, final Promise promise) {
        try {
            buildAndSendLabel(options, promise);
        } catch (Exception e) {
            // a missing key, wrong type or bad image must reject, not crash the app
            Log.e(TAG, "printLabel failed", e);
            promise.reject("INVALID_ARGUMENT", "printLabel: " + e.getMessage(), e);
        }
    }

    private void buildAndSendLabel(ReadableMap options, final Promise promise) {
        int width = options.getInt("width");
        int height = options.getInt("height");
        int gap = options.hasKey("gap") ? options.getInt("gap") : 0;
        TscCommand.SPEED speed = options.hasKey("speed")?this.findSpeed(options.getInt("speed")):null;
        TscCommand.ENABLE enable = options.hasKey("tear") ?
                options.getString("tear").equalsIgnoreCase(TscCommand.ENABLE.ON.getValue()) ? TscCommand.ENABLE.ON : TscCommand.ENABLE.OFF
                : TscCommand.ENABLE.OFF;
        ReadableArray texts = options.hasKey("text")? options.getArray("text"):null;
        ReadableArray qrCodes = options.hasKey("qrcode")? options.getArray("qrcode"):null;
        ReadableArray barCodes = options.hasKey("barcode")? options.getArray("barcode"):null;
        ReadableArray images = options.hasKey("image")? options.getArray("image"):null;
        ReadableArray reverses = options.hasKey("reverse")? options.getArray("reverse"):null;

        TscCommand.DIRECTION direction = options.hasKey("direction") ?
                TscCommand.DIRECTION.BACKWARD.getValue() == options.getInt("direction") ? TscCommand.DIRECTION.BACKWARD : TscCommand.DIRECTION.FORWARD
                : TscCommand.DIRECTION.FORWARD;
//        Not Support Yet
//        TscCommand.MIRROR mirror = options.hasKey("mirror") ?
//                TscCommand.MIRROR.MIRROR.getValue() == options.getInt("mirror") ? TscCommand.MIRROR.MIRROR : TscCommand.MIRROR.NORMAL
//                : TscCommand.MIRROR.NORMAL;
        TscCommand.DENSITY density = options.hasKey("density")?this.findDensity(options.getInt("density")):null;
        ReadableArray reference = options.hasKey("reference")?options.getArray("reference"):null;

        boolean sound = false;
        if (options.hasKey("sound") && options.getInt("sound") == 1) {
            sound = true;
        }
        boolean home = false;
        if(options.hasKey("home") && options.getInt("home")== 1){
            home = true;
        }
        TscCommand tsc = new TscCommand();
        if(speed != null){
            tsc.addSpeed(speed);// Set print speed
        }
        if(density != null){
            tsc.addDensity(density);// Set print density
        }
        tsc.addSize(width,height); // Set label size according to physical dimensions
        tsc.addGap(gap);           // Set label gap according to physical dimensions, set to 0 for continuous paper
         tsc.addDirection(direction);// Set print direction
        // Set origin coordinates
        if (reference != null && reference.size() == 2) {
            tsc.addReference(reference.getInt(0), reference.getInt(1));
        } else {
            tsc.addReference(0, 0);
        }
        tsc.addTear(enable); // Enable tear-off mode
        if(home) {
            tsc.addBackFeed(16);
            tsc.addHome();// Feed paper to the starting position
        }
        tsc.addCls();// Clear printer buffer
        // Draw text
        for (int i = 0;texts!=null&& i < texts.size(); i++) {
            ReadableMap text = texts.getMap(i);
            String t = text.getString("text");
            int x = text.getInt("x");
            int y = text.getInt("y");
            TscCommand.FONTTYPE fonttype = this.findFontType(stringOr(text, "fonttype", null));
            TscCommand.ROTATION rotation = this.findRotation(intOr(text, "rotation", 0));
            int xmul = intOr(text, "xscal", 1);
            TscCommand.FONTMUL xscal = this.findFontMul(xmul);
            TscCommand.FONTMUL yscal = this.findFontMul(intOr(text, "yscal", xmul));
            boolean bold = text.hasKey("bold") && text.getBoolean("bold");

            try {
                byte[] temp = t.getBytes("UTF-8");
                String temStr = new String(temp, "UTF-8");
                t = new String(temStr.getBytes("GB2312"), "GB2312");// Text to print
            } catch (Exception e) {
                promise.reject("INVALID_TEXT", e);
                return;
            }

            tsc.addText(x, y, fonttype/* Font type */,
                    rotation/* Rotation angle */, xscal/* Horizontal magnification */, yscal/* Vertical magnification */, t);

            if(bold){
                tsc.addText(x+1, y, fonttype,
                        rotation, xscal, yscal, t/* t here might need to be replaced with space characters of equivalent length */);
                tsc.addText(x, y+1, fonttype,
                        rotation, xscal, yscal, t/* t here might need to be replaced with space characters of equivalent length */);
            }
        }

        // Draw images
        if(images != null){
            for (int i = 0; i < images.size(); i++) {
                ReadableMap img = images.getMap(i);
                int x = img.getInt("x");
                int y = img.getInt("y");
                int imgWidth = img.getInt("width");
                TscCommand.BITMAP_MODE mode = this.findBitmapMode(intOr(img, "mode", 0));
                String image  = img.getString("image");
                byte[] decoded = Base64.decode(image, Base64.DEFAULT);
                Bitmap b = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                if (b == null) {
                    throw new IllegalArgumentException("image " + i + " could not be decoded");
                }
                tsc.addBitmap(x,y, mode, imgWidth,b);
            }
        }

        if (qrCodes != null) {
            for (int i = 0; i < qrCodes.size(); i++) {
                ReadableMap qr = qrCodes.getMap(i);
                int x = qr.getInt("x");
                int y = qr.getInt("y");
                int qrWidth = qr.getInt("width");
                TscCommand.EEC level = this.findEEC(stringOr(qr, "level", "L"));
                TscCommand.ROTATION rotation = this.findRotation(intOr(qr, "rotation", 0));
                String code = qr.getString("code");
                tsc.addQRCode(x, y, level, qrWidth, rotation, code);
            }
        }
        if (barCodes != null) {
            for (int i = 0; i < barCodes.size(); i++) {
                ReadableMap bar = barCodes.getMap(i);
                int x = bar.hasKey("x") ? bar.getInt("x") : 0;
                int y = bar.hasKey("y") ? bar.getInt("y") : 0;
                int barHeight = bar.hasKey("height") ? bar.getInt("height") : 200;
                int barWide = bar.hasKey("wide") ? bar.getInt("wide") : 2;
                int narrow = bar.hasKey("narrow") ? bar.getInt("narrow") : 1;
                TscCommand.ROTATION rotation = this.findRotation(intOr(bar, "rotation", 0));
                String code = bar.getString("code");
                TscCommand.BARCODETYPE type = this.findBarcodeType(bar.getString("type"));
                TscCommand.READABLE readable = this.findReadable(intOr(bar, "readable", 1));
                tsc.add1DBarcode(x, y, type, barHeight, barWide, narrow, readable, rotation, code);
            }
        }

        if(reverses != null){
            for(int i=0; i < reverses.size(); i++){
                ReadableMap area = reverses.getMap(i);
                int ax = area.getInt("x");
                int ay = area.getInt("y");
                int aWidth = area.getInt("width");
                int aHeight = area.getInt("height");
                tsc.addReverse(ax,ay,aWidth,aHeight);
            }
        }

        tsc.addPrint(1, 1); // Print label
        if (sound) {
            tsc.addSound(2, 100); // Buzzer sounds after printing label
        }
        byte[] tosend = tsc.getCommand();
        mService.write(tosend, new BluetoothService.WriteCallback() {
            @Override
            public void onResult(int result) {
                if (result == BluetoothService.WRITE_OK) {
                    promise.resolve(null);
                } else {
                    promise.reject("COMMAND_SEND_ERROR");
                }
            }
        });
    }

    private static int intOr(ReadableMap map, String key, int fallback) {
        return map.hasKey(key) ? map.getInt(key) : fallback;
    }

    private static String stringOr(ReadableMap map, String key, String fallback) {
        return map.hasKey(key) ? map.getString(key) : fallback;
    }

    private TscCommand.BARCODETYPE findBarcodeType(String type) {
        TscCommand.BARCODETYPE barcodeType = TscCommand.BARCODETYPE.CODE128;
        for (TscCommand.BARCODETYPE t : TscCommand.BARCODETYPE.values()) {
            if ((""+t.getValue()).equalsIgnoreCase(type)) {
                barcodeType = t;
                break;
            }
        }
        return barcodeType;
    }

    private TscCommand.READABLE findReadable(int readable) {
        TscCommand.READABLE ea = TscCommand.READABLE.EANBLE;
        if (TscCommand.READABLE.DISABLE.getValue() == readable) {
            ea = TscCommand.READABLE.DISABLE;
        }
        return ea;
    }

    private TscCommand.FONTMUL findFontMul(int scan) {
        TscCommand.FONTMUL mul = TscCommand.FONTMUL.MUL_1;
        for (TscCommand.FONTMUL m : TscCommand.FONTMUL.values()) {
            if (m.getValue() == scan) {
                mul = m;
                break;
            }
        }
        return mul;
    }

    private TscCommand.ROTATION findRotation(int rotation) {
        TscCommand.ROTATION rt = TscCommand.ROTATION.ROTATION_0;
        for (TscCommand.ROTATION r : TscCommand.ROTATION.values()) {
            if (r.getValue() == rotation) {
                rt = r;
                break;
            }
        }
        return rt;
    }

    private TscCommand.FONTTYPE findFontType(String fonttype) {
        TscCommand.FONTTYPE ft = TscCommand.FONTTYPE.FONT_CHINESE;
        for (TscCommand.FONTTYPE f : TscCommand.FONTTYPE.values()) {
            if ((""+f.getValue()).equalsIgnoreCase(fonttype)) {
                ft = f;
                break;
            }
        }
        return ft;
    }


    private TscCommand.SPEED findSpeed(int speed){
        TscCommand.SPEED sd = null;
        switch(speed){
            case 1:
                sd = TscCommand.SPEED.SPEED1DIV5;
                break;
            case 2:
                sd = TscCommand.SPEED.SPEED2;
                break;
            case 3:
                sd = TscCommand.SPEED.SPEED3;
                break;
            case 4:
                sd = TscCommand.SPEED.SPEED4;
                break;
        }
        return sd;
    }

    private TscCommand.EEC findEEC(String level) {
        TscCommand.EEC eec = TscCommand.EEC.LEVEL_L;
        for (TscCommand.EEC e : TscCommand.EEC.values()) {
            if (e.getValue().equalsIgnoreCase(level)) {
                eec = e;
                break;
            }
        }
        return eec;
    }

    private TscCommand.DENSITY findDensity(int density){
        TscCommand.DENSITY ds = null;
        for (TscCommand.DENSITY d : TscCommand.DENSITY.values()) {
            if (d.getValue() == density) {
                ds = d;
                break;
            }
        }
        return ds;
    }
    private TscCommand.BITMAP_MODE findBitmapMode(int mode){
        TscCommand.BITMAP_MODE bm = TscCommand.BITMAP_MODE.OVERWRITE;
        for (TscCommand.BITMAP_MODE m : TscCommand.BITMAP_MODE.values()) {
            if (m.getValue() == mode) {
                bm = m;
                break;
            }
        }
        return bm;
    }

    @Override
    public void onBluetoothServiceStateChanged(int state, Map<String, Object> boundle) {

    }
}
