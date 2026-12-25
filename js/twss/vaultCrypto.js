// The same lock as the phone app's AccountCipher.kt: ChaCha20-Poly1305 (RFC 8439) and SHA-256, written
// out because TVs from 2016 on have neither a cipher nor BigInt for pages.

const K = new Uint32Array(64);
const START = new Uint32Array(8);
(function primes() {
  let found = 0;
  for (let n = 2; found < 64; n += 1) {
    let prime = true;
    for (let d = 2; d * d <= n; d += 1) if (n % d === 0) prime = false;
    if (!prime) continue;
    const part = (root) => ((root - Math.floor(root)) * 4294967296) >>> 0;
    if (found < 8) START[found] = part(Math.pow(n, 1 / 2));
    K[found] = part(Math.pow(n, 1 / 3));
    found += 1;
  }
})();

export function utf8(text) {
  const raw = unescape(encodeURIComponent(text));
  const bytes = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i += 1) bytes[i] = raw.charCodeAt(i);
  return bytes;
}

export function fromUtf8(bytes) {
  if (typeof TextDecoder === "function") return new TextDecoder("utf-8").decode(bytes);
  let raw = "";
  for (let at = 0; at < bytes.length; at += 8192)
    raw += String.fromCharCode.apply(null, bytes.subarray(at, at + 8192));
  return decodeURIComponent(escape(raw));
}

const W = new Uint32Array(64);

export function sha256Hex(text) {
  const plain = utf8(text);
  const blocks = ((plain.length + 8) >> 6) + 1;
  const data = new Uint8Array(blocks * 64);
  data.set(plain);
  data[plain.length] = 0x80;
  const view = new DataView(data.buffer);
  view.setUint32(data.length - 8, Math.floor(plain.length / 536870912));
  view.setUint32(data.length - 4, (plain.length * 8) >>> 0);
  const h = new Uint32Array(START);
  for (let block = 0; block < blocks; block += 1) {
    for (let i = 0; i < 16; i += 1) W[i] = view.getUint32(block * 64 + i * 4);
    for (let i = 16; i < 64; i += 1) {
      const x = W[i - 15];
      const y = W[i - 2];
      const s0 = ((x >>> 7) | (x << 25)) ^ ((x >>> 18) | (x << 14)) ^ (x >>> 3);
      const s1 = ((y >>> 17) | (y << 15)) ^ ((y >>> 19) | (y << 13)) ^ (y >>> 10);
      W[i] = (W[i - 16] + s0 + W[i - 7] + s1) | 0;
    }
    let a = h[0] | 0;
    let b = h[1] | 0;
    let c = h[2] | 0;
    let d = h[3] | 0;
    let e = h[4] | 0;
    let f = h[5] | 0;
    let g = h[6] | 0;
    let j = h[7] | 0;
    for (let i = 0; i < 64; i += 1) {
      const s1 = ((e >>> 6) | (e << 26)) ^ ((e >>> 11) | (e << 21)) ^ ((e >>> 25) | (e << 7));
      const t1 = (j + s1 + ((e & f) ^ (~e & g)) + K[i] + W[i]) | 0;
      const s0 = ((a >>> 2) | (a << 30)) ^ ((a >>> 13) | (a << 19)) ^ ((a >>> 22) | (a << 10));
      const t2 = (s0 + ((a & b) ^ (a & c) ^ (b & c))) | 0;
      j = g;
      g = f;
      f = e;
      e = (d + t1) | 0;
      d = c;
      c = b;
      b = a;
      a = (t1 + t2) | 0;
    }
    h[0] += a;
    h[1] += b;
    h[2] += c;
    h[3] += d;
    h[4] += e;
    h[5] += f;
    h[6] += g;
    h[7] += j;
  }
  let hex = "";
  for (let i = 0; i < 8; i += 1) hex += ("0000000" + h[i].toString(16)).slice(-8);
  return hex;
}

function word(bytes, at) {
  return bytes[at] | (bytes[at + 1] << 8) | (bytes[at + 2] << 16) | (bytes[at + 3] << 24);
}

function quarter(x, a, b, c, d) {
  let t;
  x[a] += x[b];
  t = x[d] ^ x[a];
  x[d] = (t << 16) | (t >>> 16);
  x[c] += x[d];
  t = x[b] ^ x[c];
  x[b] = (t << 12) | (t >>> 20);
  x[a] += x[b];
  t = x[d] ^ x[a];
  x[d] = (t << 8) | (t >>> 24);
  x[c] += x[d];
  t = x[b] ^ x[c];
  x[b] = (t << 7) | (t >>> 25);
}

function chacha(key, nonce, firstBlock, data) {
  const start = new Int32Array(16);
  start[0] = 0x61707865;
  start[1] = 0x3320646e;
  start[2] = 0x79622d32;
  start[3] = 0x6b206574;
  for (let i = 0; i < 8; i += 1) start[4 + i] = word(key, i * 4);
  for (let i = 0; i < 3; i += 1) start[13 + i] = word(nonce, i * 4);
  const x = new Int32Array(16);
  let block = firstBlock;
  for (let done = 0; done < data.length; done += 64) {
    start[12] = block;
    block += 1;
    x.set(start);
    for (let round = 0; round < 10; round += 1) {
      quarter(x, 0, 4, 8, 12);
      quarter(x, 1, 5, 9, 13);
      quarter(x, 2, 6, 10, 14);
      quarter(x, 3, 7, 11, 15);
      quarter(x, 0, 5, 10, 15);
      quarter(x, 1, 6, 11, 12);
      quarter(x, 2, 7, 8, 13);
      quarter(x, 3, 4, 9, 14);
    }
    const count = Math.min(64, data.length - done);
    for (let i = 0; i < count; i += 1) {
      if ((i & 3) === 0) x[i >> 2] += start[i >> 2];
      data[done + i] ^= x[i >> 2] >>> (8 * (i & 3));
    }
  }
}

/** Poly1305 over 13-bit limbs, which plain numbers hold without losing a bit. */
function poly1305(once, message) {
  const limbs = (bytes, at, top) => {
    const b = (i) => bytes[at + i] | 0;
    const out = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
    for (let i = 0; i < 128; i += 1)
      if ((b(i >> 3) >> (i & 7)) & 1) out[(i / 13) | 0] += 1 << (i % 13);
    if (top) out[9] += 1 << 11;
    return out;
  };
  const clamped = new Uint8Array(once.subarray(0, 16));
  for (let i = 3; i < 16; i += 4) clamped[i] &= 15;
  for (let i = 4; i < 16; i += 4) clamped[i] &= 252;
  const r = limbs(clamped, 0, false);
  const h = [0, 0, 0, 0, 0, 0, 0, 0, 0, 0];
  const d = new Array(10);
  const m = message;
  for (let at = 0; at < m.length; at += 16) {
    const t0 = m[at] | (m[at + 1] << 8);
    const t1 = m[at + 2] | (m[at + 3] << 8);
    const t2 = m[at + 4] | (m[at + 5] << 8);
    const t3 = m[at + 6] | (m[at + 7] << 8);
    const t4 = m[at + 8] | (m[at + 9] << 8);
    const t5 = m[at + 10] | (m[at + 11] << 8);
    const t6 = m[at + 12] | (m[at + 13] << 8);
    const t7 = m[at + 14] | (m[at + 15] << 8);
    h[0] += t0 & 8191;
    h[1] += ((t0 >>> 13) | (t1 << 3)) & 8191;
    h[2] += ((t1 >>> 10) | (t2 << 6)) & 8191;
    h[3] += ((t2 >>> 7) | (t3 << 9)) & 8191;
    h[4] += ((t3 >>> 4) | (t4 << 12)) & 8191;
    h[5] += (t4 >>> 1) & 8191;
    h[6] += ((t4 >>> 14) | (t5 << 2)) & 8191;
    h[7] += ((t5 >>> 11) | (t6 << 5)) & 8191;
    h[8] += ((t6 >>> 8) | (t7 << 8)) & 8191;
    h[9] += (t7 >>> 5) | 2048;
    for (let i = 0; i < 10; i += 1) {
      let sum = 0;
      for (let j = 0; j < 10; j += 1) sum += h[j] * (j <= i ? r[i - j] : 5 * r[i + 10 - j]);
      d[i] = sum;
    }
    let carry = 0;
    for (let i = 0; i < 10; i += 1) {
      const value = d[i] + carry;
      carry = Math.floor(value / 8192);
      h[i] = value - carry * 8192;
    }
    h[0] += carry * 5;
    carry = h[0] >>> 13;
    h[0] &= 8191;
    h[1] += carry;
  }
  for (let turn = 0; turn < 2; turn += 1) {
    let carry = 0;
    for (let i = 0; i < 10; i += 1) {
      h[i] += carry;
      carry = h[i] >>> 13;
      h[i] &= 8191;
    }
    h[0] += carry * 5;
  }
  const g = h.slice();
  let carry = 5;
  for (let i = 0; i < 10; i += 1) {
    g[i] += carry;
    carry = g[i] >>> 13;
    g[i] &= 8191;
  }
  const last = carry ? g : h;
  const out = new Uint8Array(16);
  for (let i = 0; i < 128; i += 1)
    if ((last[(i / 13) | 0] >> (i % 13)) & 1) out[i >> 3] |= 1 << (i & 7);
  let over = 0;
  for (let i = 0; i < 16; i += 1) {
    over += out[i] + once[16 + i];
    out[i] = over & 255;
    over >>= 8;
  }
  return out;
}

function tag(key, nonce, sealed) {
  const once = new Uint8Array(64);
  chacha(key, nonce, 0, once);
  const padded = new Uint8Array(((sealed.length + 15) >> 4) * 16 + 16);
  padded.set(sealed);
  let size = sealed.length;
  for (let i = 0; i < 6; i += 1) {
    padded[padded.length - 8 + i] = size % 256;
    size = Math.floor(size / 256);
  }
  return poly1305(once, padded);
}

/** The nonce goes in front and must never be used twice with one key. */
export function seal(key, nonce, plain) {
  const body = new Uint8Array(plain);
  chacha(key, nonce, 1, body);
  const out = new Uint8Array(12 + body.length + 16);
  out.set(nonce);
  out.set(body, 12);
  out.set(tag(key, nonce, body), 12 + body.length);
  return out;
}

/** Null when the key is not the one, or anything in it was changed. */
export function open(key, sealed) {
  if (key.length !== 32 || sealed.length < 28) return null;
  const nonce = sealed.subarray(0, 12);
  const body = new Uint8Array(sealed.subarray(12, sealed.length - 16));
  const expected = tag(key, nonce, body);
  let difference = 0;
  for (let i = 0; i < 16; i += 1) difference |= expected[i] ^ sealed[sealed.length - 16 + i];
  if (difference) return null;
  chacha(key, nonce, 1, body);
  return body;
}

export function hexToBytes(hex) {
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i += 1) out[i] = parseInt(hex.substr(i * 2, 2), 16);
  return out;
}

export function base64ToBytes(text) {
  const raw = atob(text);
  const out = new Uint8Array(raw.length);
  for (let i = 0; i < raw.length; i += 1) out[i] = raw.charCodeAt(i);
  return out;
}

export function bytesToBase64(bytes) {
  let raw = "";
  for (let at = 0; at < bytes.length; at += 8190)
    raw += btoa(String.fromCharCode.apply(null, bytes.subarray(at, at + 8190)));
  return raw;
}

export function randomBytes(count) {
  const out = new Uint8Array(count);
  const source = globalThis.crypto || globalThis.msCrypto;
  if (!source || !source.getRandomValues) throw new Error("No safe randomness here");
  source.getRandomValues(out);
  return out;
}
