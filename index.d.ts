// Type declarations for rn_blueprn.

export type PrinterErrorCode =
  | 'NOT_CONNECTED' // no live connection to the printer
  | 'WRITE_FAILED' // bytes could not be written; the connection is dropped and EVENT_CONNECTION_LOST is emitted
  | 'INVALID_BASE64' // printRaw, printPic
  | 'INVALID_IMAGE' // printPic only
  | 'INVALID_ARGUMENT' // missing or out-of-range value, unknown encoding, bad address or label options
  | 'PRINT_FAILED' // the job could not be built
  | 'COLUMN_WIDTHS_ALIGNS_AND_TEXTS_NOT_MATCH'
  | 'COLUNM_WIDTHS_TOO_LARGE';

export interface TextOptions {
  /** Java charset name. Default: 'ISO-8859-1'. */
  encoding?: string;
  /** ESC t code page number the printer should switch to. Default: 0. */
  codepage?: number;
  widthtimes?: number;
  heigthtimes?: number;
  fonttype?: number;
}

export interface BluetoothManagerStatic {
  EVENT_DEVICE_ALREADY_PAIRED: string;
  EVENT_DEVICE_FOUND: string;
  EVENT_DEVICE_DISCOVER_DONE: string;
  EVENT_CONNECTION_LOST: string;
  EVENT_UNABLE_CONNECT: string;
  EVENT_CONNECTED: string;
  EVENT_BLUETOOTH_NOT_SUPPORT: string;
  DEVICE_NAME: string;

  isBluetoothEnabled(): Promise<boolean>;
  /**
   * `enableBluetooth`, `scanDevices` and `connect` reject with `SUPERSEDED` if the same
   * method is called again before they settle; the newer call carries on.
   */
  /** Resolves with paired devices (each a JSON string `{name,address}`). */
  enableBluetooth(): Promise<string[]>;
  disableBluetooth(): Promise<boolean>;
  /**
   * Starts discovery. The app must already hold BLUETOOTH_SCAN + BLUETOOTH_CONNECT
   * (Android 12+), ACCESS_FINE_LOCATION (Android 10-11) or
   * ACCESS_COARSE_LOCATION (older); otherwise rejects with
   * `PERMISSION_DENIED`. Resolves with a JSON string `{paired, found}`.
   */
  scanDevices(): Promise<string>;
  /** Resolves with the connected device name. */
  connect(address: string): Promise<string>;
  disconnect(address: string): Promise<string>;
  unpair(address: string): Promise<string>;
  isDeviceConnected(): Promise<boolean>;
  getConnectedDeviceAddress(): Promise<string>;
}

export interface BluetoothEscposPrinterStatic {
  /** 384 dots (58 mm). */
  width58: number;
  /** 576 dots (80 mm). */
  width80: number;
  ERROR_CORRECTION: {L: 1; M: 0; Q: 3; H: 2};
  BARCODETYPE: {
    UPC_A: 65;
    UPC_E: 66;
    JAN13: 67;
    JAN8: 68;
    CODE39: 69;
    ITF: 70;
    CODABAR: 71;
    CODE93: 72;
    CODE128: 73;
  };
  ROTATION: {OFF: 0; ON: 1};
  ALIGN: {LEFT: 0; CENTER: 1; RIGHT: 2};

  /**
   * Sends a complete ESC/POS byte buffer (base64) in a single write.
   * Resolves only when every byte was written; rejects with `PrinterErrorCode`.
   */
  printRaw(base64Bytes: string): Promise<void>;

  printerInit(): Promise<void>;
  printAndFeed(feed: number): Promise<void>;
  printerLeftSpace(sp: number): Promise<void>;
  printerLineSpace(sp: number): Promise<void>;
  printerUnderLine(line: 0 | 1 | 2): Promise<void>;
  printerAlign(align: 0 | 1 | 2): Promise<void>;
  printText(text: string, options?: TextOptions): Promise<void>;
  printColumn(
    columnWidths: number[],
    columnAligns: number[],
    columnTexts: string[],
    options?: TextOptions,
  ): Promise<void>;
  setWidth(width: number): void;
  printPic(base64Image: string, options?: {width?: number; left?: number}): Promise<void>;
  selfTest(cb?: (ok: boolean) => void): void;
  rotate(rotate: 0 | 1): Promise<void>;
  setBlob(weight: number): Promise<void>;
  printQRCode(content: string, size: number, correctionLevel: number): Promise<void>;
  printBarCode(
    str: string,
    type: number,
    widthX: number,
    height: number,
    hriFontType: number,
    hriFontPosition: number,
  ): Promise<void>;
  openDrawer(mode: number, time1: number, time2: number): Promise<void>;
  cutOnePoint(): Promise<void>;
}

export interface TscText {
  text: string;
  x: number;
  y: number;
  /** A BluetoothTscPrinter.FONTTYPE value. Default: 'TSS24.BF2'. */
  fonttype?: string;
  rotation?: number;
  xscal?: number;
  /** Default: same as xscal. */
  yscal?: number;
  bold?: boolean;
}

export interface TscQRCode {
  code: string;
  x: number;
  y: number;
  width: number;
  level?: 'L' | 'M' | 'Q' | 'H';
  rotation?: number;
}

export interface TscBarcode {
  code: string;
  /** A BluetoothTscPrinter.BARCODETYPE value. */
  type: string;
  x?: number;
  y?: number;
  height?: number;
  wide?: number;
  narrow?: number;
  rotation?: number;
  readable?: number;
}

export interface TscImage {
  /** Base64, without a data: prefix. */
  image: string;
  x: number;
  y: number;
  width: number;
  mode?: number;
}

export interface TscArea {
  x: number;
  y: number;
  width: number;
  height: number;
}

export interface TscLabelOptions {
  /** Label size in mm. */
  width: number;
  height: number;
  gap?: number;
  speed?: number;
  density?: number;
  direction?: number;
  reference?: [number, number];
  tear?: 'ON' | 'OFF';
  sound?: 0 | 1;
  home?: 0 | 1;
  text?: TscText[];
  qrcode?: TscQRCode[];
  barcode?: TscBarcode[];
  image?: TscImage[];
  reverse?: TscArea[];
}

/** TSC label printer. */
export interface BluetoothTscPrinterStatic {
  DIRECTION: {FORWARD: 0; BACKWARD: 1};
  DENSITY: Record<string, number>;
  BARCODETYPE: Record<string, string>;
  FONTTYPE: Record<string, string>;
  EEC: {LEVEL_L: 'L'; LEVEL_M: 'M'; LEVEL_Q: 'Q'; LEVEL_H: 'H'};
  ROTATION: {ROTATION_0: 0; ROTATION_90: 90; ROTATION_180: 180; ROTATION_270: 270};
  FONTMUL: Record<string, number>;
  BITMAP_MODE: {OVERWRITE: 0; OR: 1; XOR: 2};
  PRINT_SPEED: {SPEED1DIV5: 1; SPEED2: 2; SPEED3: 3; SPEED4: 4};
  TEAR: {ON: 'ON'; OFF: 'OFF'};
  READABLE: {DISABLE: 0; EANBLE: 1};

  /** Rejects with 'INVALID_ARGUMENT', 'INVALID_TEXT' or 'COMMAND_SEND_ERROR'. */
  printLabel(options: TscLabelOptions): Promise<void>;
}

export const BluetoothManager: BluetoothManagerStatic;
export const BluetoothEscposPrinter: BluetoothEscposPrinterStatic;
export const BluetoothTscPrinter: BluetoothTscPrinterStatic;
