import assert from 'node:assert/strict';
import test from 'node:test';
import { createQrCode } from '../src/vendor/qrcode-generator.js';

test('AMAL canonical menu URL generates a standalone SVG QR code', () => {
  const payload = 'https://amal.et/m/kebena-coffee-a1b2c3';
  const code = createQrCode(0, 'M');
  code.addData(payload);
  code.make();

  const svg = code.createSvgTag({
    cellSize: 6,
    margin: 24,
    scalable: true,
    alt: { text: 'AMAL digital menu QR code' },
  });

  assert.match(svg, /^<svg\b/);
  assert.match(svg, /<path\b/);
  assert.match(svg, /<rect\b/);
  assert.match(svg, /AMAL digital menu QR code/);
  assert.equal(svg.includes(payload), false);
  assert.ok(code.getModuleCount() >= 21);
});
