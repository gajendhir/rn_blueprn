// Keeps index.d.ts and README.md in step with the native @ReactMethod API.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const read = file => fs.readFileSync(path.join(root, file), 'utf8');
const java = 'android/src/main/java/info/dataspec/rnbluetprn/';

const dts = read('index.d.ts');

function nativeMethods(file) {
  const found = [...read(java + file).matchAll(/@ReactMethod\s+public\s+void\s+(\w+)\s*\(/g)];
  return found.map(m => m[1]).sort();
}

function declaredMethods(name) {
  const body = dts.match(new RegExp(`interface ${name} \\{([\\s\\S]*?)\\n\\}`))[1];
  return [...body.matchAll(/^ {2}(\w+)\(/gm)].map(m => m[1]).sort();
}

test('BluetoothManager types match the native methods', () => {
  assert.deepStrictEqual(declaredMethods('BluetoothManagerStatic'), nativeMethods('RNBluetoothManagerModule.java'));
});

test('BluetoothEscposPrinter types match the native methods', () => {
  assert.deepStrictEqual(
    declaredMethods('BluetoothEscposPrinterStatic'),
    nativeMethods('escpos/RNBluetoothEscposPrinterModule.java'),
  );
});

test('BluetoothTscPrinter types match the native methods', () => {
  assert.deepStrictEqual(
    declaredMethods('BluetoothTscPrinterStatic'),
    nativeMethods('tsc/RNBluetoothTscPrinterModule.java'),
  );
});

test('every ESC/POS method is mentioned in README.md', () => {
  const readme = read('README.md');
  const missing = nativeMethods('escpos/RNBluetoothEscposPrinterModule.java').filter(n => !readme.includes(n));
  assert.deepStrictEqual(missing, []);
});
