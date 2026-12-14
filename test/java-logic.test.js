// Compiles the plain-Java print logic with the JDK and runs test/java/LogicTest.java.
const test = require('node:test');
const assert = require('node:assert');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const {execFileSync, spawnSync} = require('node:child_process');

const root = path.join(__dirname, '..');
const sdk = path.join(root, 'android/src/main/java/info/dataspec/rnbluetprn/escpos/command/sdk');
const hasJdk = spawnSync('javac', ['-version']).status === 0;

test('Java print logic', {skip: !hasJdk && 'javac not found'}, () => {
  const out = fs.mkdtempSync(path.join(os.tmpdir(), 'rn_blueprn-'));
  try {
    const sources = ['ColumnLayout.java', 'Command.java', 'PrinterCommand.java'].map(f => path.join(sdk, f));
    execFileSync('javac', ['-encoding', 'utf-8', '-d', out, ...sources, path.join(__dirname, 'java', 'android/util/Log.java'), path.join(__dirname, 'java', 'LogicTest.java')], {stdio: 'pipe'});
    const result = execFileSync('java', ['-cp', out, 'LogicTest'], {encoding: 'utf8'});
    assert.match(result, /ok/);
  } finally {
    fs.rmSync(out, {recursive: true, force: true});
  }
});
