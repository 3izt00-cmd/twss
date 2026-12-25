import assert from "node:assert/strict";
import crypto from "node:crypto";
import test from "node:test";
import { base64ToBytes, bytesToBase64, open, seal, sha256Hex, utf8, fromUtf8 } from "./vaultCrypto.js";

test("the digest is the one everybody else gets", () => {
  for (const text of ["", "abc", "account:محمد:كلمة 12345", "x".repeat(55), "x".repeat(56), "x".repeat(200)])
    assert.equal(sha256Hex(text), crypto.createHash("sha256").update(text).digest("hex"));
});

test("what is locked here opens elsewhere and the other way round", () => {
  for (const size of [0, 1, 15, 16, 17, 63, 64, 65, 1000, 70001]) {
    const key = crypto.randomBytes(32);
    const nonce = crypto.randomBytes(12);
    const plain = crypto.randomBytes(size);
    const cipher = crypto.createCipheriv("chacha20-poly1305", key, nonce, { authTagLength: 16 });
    const theirs = Buffer.concat([nonce, cipher.update(plain), cipher.final(), cipher.getAuthTag()]);
    assert.deepEqual(Buffer.from(seal(key, nonce, plain)), theirs);
    assert.deepEqual(Buffer.from(open(key, theirs)), plain);
    theirs[12 + (size >> 1)] ^= 1;
    assert.equal(open(key, theirs), null);
  }
});

test("edges of the sum", () => {
  for (let i = 0; i < 400; i += 1) {
    const key = crypto.randomBytes(32);
    const nonce = crypto.randomBytes(12);
    const plain = Buffer.alloc(16 * (i % 5) + (i % 3), 255);
    const cipher = crypto.createCipheriv("chacha20-poly1305", key, nonce, { authTagLength: 16 });
    const theirs = Buffer.concat([nonce, cipher.update(plain), cipher.final(), cipher.getAuthTag()]);
    assert.deepEqual(Buffer.from(seal(key, nonce, plain)), theirs);
  }
});

test("letters and pieces survive the way", () => {
  assert.equal(fromUtf8(utf8("سلام 🎬 TWSS")), "سلام 🎬 TWSS");
  const bytes = crypto.randomBytes(20000);
  assert.equal(bytesToBase64(bytes), bytes.toString("base64"));
  assert.deepEqual(Buffer.from(base64ToBytes(bytes.toString("base64"))), bytes);
});
