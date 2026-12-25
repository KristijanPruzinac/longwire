/* The little of Android's adb language that the setup needs. "pipe" is the cable: send(bytes) and receive(length). */
const CNXN = 0x4e584e43, AUTH = 0x48545541, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
const text = new TextEncoder(), plain = new TextDecoder();
const big = b => BigInt('0x' + [...b].map(x => x.toString(16).padStart(2, '0')).join(''));
const bytes = (n, length) => Uint8Array.from(n.toString(16).padStart(length * 2, '0').match(/../g), x => parseInt(x, 16));
const base64 = b => btoa(String.fromCharCode(...b));
const unbase64 = s => Uint8Array.from(atob(s.replace(/-/g, '+').replace(/_/g, '/')), c => c.charCodeAt(0));
function power(base, e, n) { let r = 1n; for (base %= n; e > 0n; e >>= 1n, base = base * base % n) if (e & 1n) r = r * base % n; return r; }

/** A key only for this one visit: it is never stored. */
export async function newKey() {
  const pair = await crypto.subtle.generateKey({ name: 'RSASSA-PKCS1-v1_5', modulusLength: 2048, publicExponent: new Uint8Array([1, 0, 1]), hash: 'SHA-1' }, true, ['sign', 'verify']);
  const j = await crypto.subtle.exportKey('jwk', pair.privateKey);
  return { n: big(unbase64(j.n)), d: big(unbase64(j.d)) };
}
/** The headset's 20 random bytes are signed as if they were a SHA-1 sum. */
function sign(key, token) {
  const kind = [0x30, 0x21, 0x30, 9, 6, 5, 0x2b, 0x0e, 3, 2, 0x1a, 5, 0, 4, 20], b = new Uint8Array(256).fill(255);
  b[0] = 0; b[1] = 1; b[256 - 36] = 0; b.set(kind, 256 - 35); b.set(token, 236);
  return bytes(power(big(b), key.d, key.n), 256);
}
/** Android's own way to write down a public key. */
function publicKey(key, name) {
  const b = new Uint8Array(524), v = new DataView(b.buffer), word = 1n << 32n;
  let inverse = 1n; for (let i = 0; i < 5; i++) inverse = inverse * (2n - key.n * inverse % word) % word;
  v.setUint32(0, 64, true); v.setUint32(4, Number((word - (inverse % word + word) % word) % word), true);
  b.set(bytes(key.n, 256).reverse(), 8); b.set(bytes((1n << 4096n) % key.n, 256).reverse(), 264); v.setUint32(520, 65537, true);
  return text.encode(base64(b) + ' ' + name + '\0');
}

export class Adb {
  constructor(pipe) { this.pipe = pipe; this.next = 1; this.most = 4096; }

  async send(kind, a, b, data = new Uint8Array()) {
    const h = new DataView(new ArrayBuffer(24));
    [kind, a, b, data.length, data.reduce((s, x) => s + x, 0) >>> 0, (kind ^ 0xffffffff) >>> 0].forEach((x, i) => h.setUint32(i * 4, x, true));
    await this.pipe.send(new Uint8Array(h.buffer));
    if (data.length) await this.pipe.send(data);
  }
  async receive() {
    const h = await this.pipe.receive(24), v = new DataView(h.buffer, h.byteOffset), length = v.getUint32(12, true);
    if ((v.getUint32(0, true) ^ v.getUint32(20, true)) >>> 0 !== 0xffffffff) return this.receive();       // left over from an earlier visit
    return { kind: v.getUint32(0, true), a: v.getUint32(4, true), b: v.getUint32(8, true), data: length ? await this.pipe.receive(length) : new Uint8Array() };
  }

  /** asked() is called when the person has to press Allow in the headset. */
  async connect(key, name, asked) {
    await this.send(CNXN, 0x01000000, 256 * 1024, text.encode('host::\0'));
    for (let tries = 0; ;) {
      const m = await this.receive();
      if (m.kind === CNXN) { this.most = Math.min(m.b, 256 * 1024); return; }
      if (m.kind !== AUTH || m.a !== 1) continue;
      if (tries++ === 0) await this.send(AUTH, 2, 0, sign(key, m.data));
      else if (tries === 2) { asked(); await this.send(AUTH, 3, 0, publicKey(key, name)); }
    }
  }

  /** Runs one service, gives it "input" and returns everything it says. */
  async run(service, input, progress = () => {}) {
    const me = this.next++; let other = 0, sent = 0, said = '', wait = true;
    await this.send(OPEN, me, 0, text.encode(service + '\0'));
    while (true) {
      const m = await this.receive();
      if (m.b !== me) { if (m.kind === WRTE) await this.send(CLSE, 0, m.a); continue; }
      if (m.kind === CLSE) { if (!other) throw new Error('The headset refused: ' + service); await this.send(CLSE, me, m.a); return said; }
      if (m.kind === OKAY) { other = m.a; wait = false; }
      if (m.kind === WRTE) { said += plain.decode(m.data); await this.send(OKAY, me, m.a); }
      if (!wait && input && sent < input.length) {
        const part = input.subarray(sent, sent + this.most);
        await this.send(WRTE, me, other, part); sent += part.length; wait = true; progress(sent / input.length);
      }
    }
  }
}

/** The cable, by the browser's own USB. */
export class Cable {
  static async choose() {
    const device = await navigator.usb.requestDevice({ filters: [{ classCode: 0xff, subclassCode: 0x42, protocolCode: 1 }] });
    await device.open();
    for (const c of device.configurations) for (const i of c.interfaces) for (const a of i.alternates)
      if (a.interfaceClass === 0xff && a.interfaceSubclass === 0x42 && a.interfaceProtocol === 1) {
        if (device.configuration?.configurationValue !== c.configurationValue) await device.selectConfiguration(c.configurationValue);
        await device.claimInterface(i.interfaceNumber);
        const end = d => a.endpoints.find(e => e.direction === d && e.type === 'bulk');
        return new Cable(device, end('in'), end('out'));
      }
    throw new Error('This device has no developer mode switched on.');
  }
  constructor(device, into, out) { Object.assign(this, { device, into, out }); }
  async send(b) {
    const r = await this.device.transferOut(this.out.endpointNumber, b);
    if (r.status !== 'ok') throw new Error('The cable stopped: ' + r.status);
    if (b.length % this.out.packetSize === 0) await this.device.transferOut(this.out.endpointNumber, new Uint8Array());
  }
  async receive(length) {
    const all = new Uint8Array(length), size = this.into.packetSize;
    for (let got = 0; got < length;) {
      const r = await this.device.transferIn(this.into.endpointNumber, Math.ceil((length - got) / size) * size);
      if (r.status !== 'ok') throw new Error('The cable stopped: ' + r.status);
      const b = new Uint8Array(r.data.buffer, r.data.byteOffset, Math.min(r.data.byteLength, length - got));
      all.set(b, got); got += b.length;
    }
    return all;
  }
  close() { return this.device.close().catch(() => {}); }
}
