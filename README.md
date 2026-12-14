# rn_blueprn

React Native library for printing to Bluetooth thermal printers: ESC/POS receipts and TSC labels. **Android only**, Bluetooth Classic (SPP) printers; BLE-only printers are not supported.

[![GitHub license](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A maintained fork of [react-native-bluetooth-escpos-printer](https://github.com/januslo/react-native-bluetooth-escpos-printer) by [januslo](https://github.com/januslo).

## Contents
- [What changed from upstream](#what-changed-from-upstream)
- [Requirements](#requirements)
- [Installation](#installation)
- [Permissions](#permissions)
- [Quick start](#quick-start)
- [BluetoothManager](#bluetoothmanager)
- [BluetoothEscposPrinter](#bluetoothescposprinter)
- [BluetoothTscPrinter](#bluetoothtscprinter)
- [Errors](#errors)
- [Receipt demo](#receipt-demo)

## What changed from upstream
- Builds with Gradle 8 / AGP 8 and follows the Android 12-15 permission model. iOS support was removed.
- Print calls return promises that report real results, and `printRaw` sends a whole receipt in one write.
- Default text encoding is `ISO-8859-1` (was GBK).
- TypeScript types for all three modules.

New in 0.4.0 (see [CHANGELOG.md](CHANGELOG.md)):
- `printColumn` rejects widths that do not fit on one line, and sends all its rows in one write.
- Printing runs in the background, so a stalled printer can still be disconnected.
- `connect` also tries the SPP UUID when channel 1 fails.

## Requirements
- React Native >= 0.76 (community CLI), Android minSdk 24. Works with the old architecture, and with the New Architecture through React Native's interop layer.
- Not published on npm; install from git or a local path.

## Installation
```bash
npm install github:gajendhir/rn_blueprn#v0.4.0   # or: npm install /path/to/blueprn
```
The package is autolinked; no manual `settings.gradle` or `MainApplication` edits are needed. Rebuild the Android app afterwards. With a local path install, add the folder to Metro's `watchFolders` (or use `npm pack` / `yalc`).

The host project can override SDK levels with `ext { compileSdkVersion, minSdkVersion, targetSdkVersion }` in the root `build.gradle`.

## Permissions
The library declares its permissions in the manifest but **never prompts**. Request them before scanning or connecting:

```javascript
import {PermissionsAndroid, Platform} from 'react-native';

async function askBluetoothPermissions() {
  if (Platform.OS !== 'android') return false;
  const perms = Platform.Version >= 31
    ? [PermissionsAndroid.PERMISSIONS.BLUETOOTH_SCAN, PermissionsAndroid.PERMISSIONS.BLUETOOTH_CONNECT]
    : [PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION];
  const res = await PermissionsAndroid.requestMultiple(perms);
  return perms.every(p => res[p] === PermissionsAndroid.RESULTS.GRANTED);
}
```
`scanDevices()` rejects with `PERMISSION_DENIED` if they are missing. Location permissions are declared only up to API 30, and `BLUETOOTH_SCAN` is declared `neverForLocation`.

## Quick start
```javascript
import {BluetoothManager, BluetoothEscposPrinter, BluetoothTscPrinter} from 'rn_blueprn';

await askBluetoothPermissions();
await BluetoothManager.connect('00:11:22:33:44:55'); // your printer's address
await BluetoothEscposPrinter.printText('Hello\n\r\n\r\n\r', {});
await BluetoothManager.disconnect('00:11:22:33:44:55');
```

## BluetoothManager

| Method | Resolves with |
|---|---|
| `isBluetoothEnabled()` | `true` / `false` |
| `enableBluetooth()` | Array of paired devices, each a JSON string `{name, address}` |
| `disableBluetooth()` | `true` / `false` |
| `scanDevices()` | JSON string `{paired, found}` when the scan finishes |
| `connect(address)` | Name of the connected device. Android shows the pairing dialog if needed |
| `isDeviceConnected()` | `true` if a printer connection is open |
| `getConnectedDeviceAddress()` | Address of the last printer connected; empty if none |
| `disconnect(address)` | The address |
| `unpair(address)` | The address |

`disconnect` waits for print calls already made to finish, for at most 15 seconds, then closes the connection anyway.

Calling `enableBluetooth`, `scanDevices` or `connect` again while the same call is pending rejects the older promise with `SUPERSEDED`. The newer call carries on: `connect` abandons the earlier attempt, and `scanDevices` takes over the running scan. Ignore that code if a double tap is harmless.

```javascript
const paired = (await BluetoothManager.enableBluetooth()).map(d => JSON.parse(d));

const {paired: known, found} = JSON.parse(await BluetoothManager.scanDevices());
```

### Events
```javascript
import {DeviceEventEmitter} from 'react-native';

const sub = DeviceEventEmitter.addListener(BluetoothManager.EVENT_DEVICE_FOUND, ({device}) => {
  const {name, address} = JSON.parse(device);
});
// later: sub.remove();
```

| Event | Emitted when | Payload |
|---|---|---|
| `EVENT_DEVICE_ALREADY_PAIRED` | A scan starts | `devices`: JSON string array |
| `EVENT_DEVICE_FOUND` | A new device is found | `device`: JSON string |
| `EVENT_DEVICE_DISCOVER_DONE` | A scan finishes | `paired`, `found`: JSON string arrays |
| `EVENT_CONNECTED` | A connection is made outside a `connect` call | `device_name` |
| `EVENT_CONNECTION_LOST` | The connection drops or is closed | none |
| `EVENT_UNABLE_CONNECT` | A connection fails outside a `connect` call | none |
| `EVENT_BLUETOOTH_NOT_SUPPORT` | The phone has no Bluetooth | none |

## BluetoothEscposPrinter
All methods return a promise, except `setWidth` (returns nothing) and `selfTest` (uses a callback).

### Text and layout
| Method | Description |
|---|---|
| `printerInit()` | Resets the printer |
| `printText(text, options)` | Prints text |
| `printColumn(widths, aligns, texts, options)` | Prints columns, wrapping long text |
| `printerAlign(align)` | `ALIGN.LEFT`, `ALIGN.CENTER` or `ALIGN.RIGHT` |
| `printerLineSpace(dots)` | Line spacing; `0` restores the default |
| `printerLeftSpace(dots)` | Left margin, 0-255 |
| `printerUnderLine(line)` | `0` off, `1` on, `2` thicker |
| `setBlob(weight)` | Bold: `1` on, `0` off |
| `rotate(rotate)` | 90-degree rotated characters: `ROTATION.ON` or `ROTATION.OFF` |
| `printAndFeed(dots)` | Prints the buffer and feeds the paper, 0-255 |

Options of `printText` and `printColumn`:

| Option | Default | Description |
|---|---|---|
| `encoding` | `'ISO-8859-1'` | Java charset name |
| `codepage` | `0` | Printer code page (`ESC t`) |
| `widthtimes` | `0` | Extra width, 0-3 (`1` = double) |
| `heigthtimes` | `0` | Extra height, 0-3. The spelling is `heigthtimes` |
| `fonttype` | `0` | `0` = font A, `1` = font B (smaller) |

For non-Latin text, pass the `encoding` and `codepage` your printer supports. Characters outside the encoding, such as the rupee sign or Devanagari in the default one, print as `?`; to print them, draw the text in your app and use `printPic`.

### Columns
`widths` are in characters (a Chinese character counts as 2), `aligns` use the `ALIGN` values, and the three arrays must be the same length. The widths must add up to no more than one printed line, or the call rejects with `COLUNM_WIDTHS_TOO_LARGE`:

| Paper (`setWidth`) | `fonttype: 0` | `fonttype: 1` |
|---|---|---|
| 58 mm (`width58` = 384, default) | 32 | 42 |
| 80 mm (`width80` = 576) | 48 | 64 |

`widthtimes: 1` halves these, `2` gives a third, and so on.

### Images, codes and hardware
| Method | Description |
|---|---|
| `setWidth(dots)` | Paper width: `width58` or `width80` |
| `printPic(base64, {width, left})` | Prints an image (base64 without the `data:` prefix). `width` defaults to, and cannot exceed, the paper width; `left` is the left padding in dots. Each call resets the printer, then feeds and cuts, so send a receipt as one image rather than several |
| `printQRCode(content, size, level)` | `size` in dots; `level` from `ERROR_CORRECTION` |
| `printBarCode(text, type, widthX, height, hriFont, hriPosition)` | `type` from `BARCODETYPE`; `widthX` 2-6; `height` 1-255; `hriPosition` 0 none, 1 above, 2 below, 3 both |
| `openDrawer(mode, time1, time2)` | `mode` 0 or 1; pulse times 0-255, e.g. `openDrawer(0, 250, 250)` |
| `cutOnePoint()` | Partial cut |
| `selfTest(ok => {})` | Prints the printer's self-test page |

### Sending a whole receipt
`printRaw(base64Bytes)` sends an ESC/POS byte buffer you built yourself in one write, so one promise covers one receipt. Use it to avoid partly printed bills.

## BluetoothTscPrinter
For label printers. It has one method, `printLabel(options)`.

```javascript
await BluetoothTscPrinter.printLabel({
  width: 40,   // label size in mm
  height: 30,
  gap: 2,      // mm between labels; 0 for continuous paper
  direction: BluetoothTscPrinter.DIRECTION.FORWARD,
  reference: [0, 0],
  tear: BluetoothTscPrinter.TEAR.ON,
  sound: 0,
  text: [{
    text: 'DataSpec Demo', x: 20, y: 0,
    fonttype: BluetoothTscPrinter.FONTTYPE.FONT_3,
    rotation: BluetoothTscPrinter.ROTATION.ROTATION_0,
    xscal: BluetoothTscPrinter.FONTMUL.MUL_1,
    yscal: BluetoothTscPrinter.FONTMUL.MUL_1,
  }],
  qrcode: [{x: 20, y: 96, width: 3, level: BluetoothTscPrinter.EEC.LEVEL_L, code: 'DataSpec Demo'}],
  barcode: [{x: 120, y: 96, height: 40, type: BluetoothTscPrinter.BARCODETYPE.CODE128, readable: 1, code: '1234567890'}],
});
```

| Option | Description |
|---|---|
| `width`, `height` | Label size in mm (required) |
| `gap` | Gap between labels in mm |
| `direction` | `DIRECTION.FORWARD` / `DIRECTION.BACKWARD` |
| `reference` | Zero position `[x, y]`; default `[0, 0]` |
| `speed` | `PRINT_SPEED` value |
| `density` | `DENSITY` value |
| `tear` | `TEAR.ON` / `TEAR.OFF` |
| `sound` | `1` beeps after printing |
| `home` | `1` feeds to the start position first |
| `text` | `{text, x, y, fonttype, rotation, xscal, yscal, bold}` |
| `qrcode` | `{code, x, y, width, level, rotation}` |
| `barcode` | `{code, type, x, y, height, wide, narrow, rotation, readable}`; `wide` and `narrow` are bar widths in dots |
| `image` | `{image, x, y, width, mode}`; base64 image, height follows the image ratio |
| `reverse` | `{x, y, width, height}`; area to print inverted |

| Constant | Values |
|---|---|
| `FONTTYPE` | `FONT_1` to `FONT_8` (`"1"`-`"8"`), `SIMPLIFIED_CHINESE` (`"TSS24.BF2"`, the default), `TRADITIONAL_CHINESE` (`"TST24.BF2"`), `KOREAN` (`"K"`) |
| `ROTATION` | `ROTATION_0`, `ROTATION_90`, `ROTATION_180`, `ROTATION_270` |
| `FONTMUL` | `MUL_1` to `MUL_10` |
| `EEC` | `LEVEL_L`, `LEVEL_M`, `LEVEL_Q`, `LEVEL_H` |
| `BITMAP_MODE` | `OVERWRITE` (0), `OR` (1), `XOR` (2) |
| `READABLE` | `DISABLE` (0), `EANBLE` (1) |
| `BARCODETYPE` | `CODE128`, `CODE128M`, `EAN128`, `ITF25`, `ITF25C`, `CODE39`, `CODE39C`, `CODE39S`, `CODE93`, `EAN13`, `EAN13_2`, `EAN13_5`, `EAN8`, `EAN8_2`, `EAN8_5`, `CODABAR`, `POST`, `UPCA`, `UPCA_2`, `UPCA_5`, `UPCE`, `UPCE_2`, `UPCE_5`, `CPOST`, `MSI`, `MSIC`, `PLESSEY`, `ITF14`, `EAN14` |

## Errors
Print promises reject with one of these codes. `await` every print call or add `.catch`, otherwise a failure shows up as an unhandled rejection.

| Code | Meaning |
|---|---|
| `NOT_CONNECTED` | No live printer connection |
| `WRITE_FAILED` | The write failed; the connection is dropped and `EVENT_CONNECTION_LOST` is emitted |
| `INVALID_ARGUMENT` | A missing or out-of-range value, unknown encoding, bad label options or a malformed address |
| `INVALID_BASE64` | `printRaw`, `printPic` |
| `INVALID_IMAGE` | `printPic` |
| `PRINT_FAILED` | The job could not be built |
| `COLUNM_WIDTHS_TOO_LARGE` | Column widths exceed the line |
| `COLUMN_WIDTHS_ALIGNS_AND_TEXTS_NOT_MATCH` | Column arrays differ in length |
| `COMMAND_SEND_ERROR` | `printLabel` could not send the label |

A resolved promise means the bytes reached the printer's connection, not that paper came out.

## Receipt demo
For 58 mm paper:

```javascript
const {ALIGN} = BluetoothEscposPrinter;
const line = '--------------------------------\n\r';

await BluetoothEscposPrinter.printerAlign(ALIGN.CENTER);
await BluetoothEscposPrinter.printText('DataSpec Demo\n\r', {widthtimes: 1, heigthtimes: 1});
await BluetoothEscposPrinter.printText('Sales Receipt\n\r', {});

await BluetoothEscposPrinter.printerAlign(ALIGN.LEFT);
await BluetoothEscposPrinter.printText('Customer: Retail Customer\n\r', {});
await BluetoothEscposPrinter.printText('Order No: DEMO-0001\n\r', {});
await BluetoothEscposPrinter.printText('Date: 2026-12-14 10:30\n\r', {});
await BluetoothEscposPrinter.printText(line, {});

const widths = [12, 6, 6, 8]; // 32 characters
const aligns = [ALIGN.LEFT, ALIGN.CENTER, ALIGN.CENTER, ALIGN.RIGHT];
await BluetoothEscposPrinter.printColumn(widths, aligns, ['Item', 'Qty', 'Price', 'Amount'], {});
await BluetoothEscposPrinter.printColumn(widths, aligns, ['Notebook', '2', '40', '80.00'], {});
await BluetoothEscposPrinter.printColumn(widths, aligns, ['A long item name that wraps', '1', '120', '120.00'], {});
await BluetoothEscposPrinter.printText(line, {});
await BluetoothEscposPrinter.printColumn([20, 12], [ALIGN.LEFT, ALIGN.RIGHT], ['Total', '200.00'], {});

await BluetoothEscposPrinter.printerAlign(ALIGN.CENTER);
await BluetoothEscposPrinter.printText('Thank you for your visit\n\r\n\r\n\r', {});
await BluetoothEscposPrinter.printerAlign(ALIGN.LEFT);
```

## License
MIT. See [LICENSE](LICENSE).
