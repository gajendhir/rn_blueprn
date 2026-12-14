# Changelog

## 0.4.0

### Check your app before upgrading
- `printColumn` now rejects widths that do not fit on one line, instead of letting rows wrap: on 58 mm, at most 32 characters (`fonttype: 0`) or 42 (`fonttype: 1`), divided by `widthtimes + 1`. For 80 mm paper call `setWidth(576)`.

### Fixed
- `printColumn` sends all its rows in one write, so a failure no longer resolves part of the block.
- Printing no longer blocks other calls; a stalled printer can be disconnected.
- `connect` tries the SPP UUID when channel 1 fails.

### Added
- TypeScript types for `BluetoothTscPrinter`.

## 0.3.1

- ZXing (QR codes) 3.5.3 → 3.5.4.

## 0.3.0

### Check your app before upgrading
- Scanning on Android 10 and 11 now needs `ACCESS_FINE_LOCATION`. An app that requests only coarse location gets `PERMISSION_DENIED`.
- `printPic`, `printBarCode`, `openDrawer` and `cutOnePoint` return promises. `await` them or add `.catch`.
- A second `connect`, `scanDevices` or `enableBluetooth` while one is pending rejects the older promise with `SUPERSEDED`.
- TSC labels now use `yscal` for text height; before, `xscal` was used for both.
- A label with an image that cannot be decoded is rejected; before, the image was skipped.

### Fixed
- Bad input rejects with `INVALID_ARGUMENT` instead of crashing the app.
- Blank or transparent images no longer print solid black.
- Double quotes in TSC text, barcode and QR content are escaped.
- `printText("")` resolves instead of rejecting.

### Changed
- Android only: the iOS code and the old example app were removed.
- Depends on `react-android` and `androidx.core`; needs React Native 0.76 or later.
