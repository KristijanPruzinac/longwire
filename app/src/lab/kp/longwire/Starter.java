package lab.kp.longwire;

import android.content.*;
import android.net.nsd.*;
import android.provider.Settings;
import android.security.keystore.*;
import android.util.*;
import java.io.*;
import java.math.BigInteger;
import java.net.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.util.concurrent.*;
import javax.net.ssl.*;

/**
 * Starts Grips without a computer. Apps may not read the controllers, but the headset's own adb may, so the app connects to that,
 * inside the headset only (127.0.0.1), with a key of its own. The user allows the key once, in the headset's own question; it is never asked a second time.
 * The key is made and kept in the headset's key store and cannot be copied out of it.
 */
class Starter {
    private static final String KEY = "longwire-adb", TAG = "Longwire";
    private static final int CNXN = 0x4e584e43, AUTH = 0x48545541, STLS = 0x534c5453, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    private static Thread running;

    /** Safe to call often. */
    static synchronized void start(Context c) {
        if (running != null) return;
        Context app = c.getApplicationContext();
        running = new Thread(() -> { while (true) { try { once(app); } catch (Exception e) { Log.i(TAG, "starter: " + e); } pause(8000); } });
        running.setDaemon(true);
        running.start();
    }

    private static void once(Context c) throws Exception {
        Adb a;
        try { a = new Adb(c, 5555); }
        catch (ConnectException closed) {                    // just restarted: from the changing port to the fixed one
            int port = findPort(c);
            if (port == 0) return;
            try (Adb t = new Adb(c, port)) { t.run("tcpip:5555", s -> {}); }
            Settings.Global.putInt(c.getContentResolver(), "adb_wifi_enabled", 0);      // not needed any more until the next restart
            pause(3000);
            a = new Adb(c, 5555);
        }
        try (Adb adb = a) {
            Log.i(TAG, "starter: starting the buttons");
            String room;
            try (InputStream in = c.getAssets().open("room.txt")) { room = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim().replace("\n", "' '"); }
            adb.run("shell:CLASSPATH=" + c.getPackageCodePath() + " exec app_process / lab.kp.longwire.Grips '" + room + "'", s -> {});
            Log.i(TAG, "starter: the buttons ended");
        }
    }

    /** Wireless debugging uses another port after every start and announces it. */
    private static int findPort(Context c) throws InterruptedException {
        if (Settings.Global.getInt(c.getContentResolver(), "adb_wifi_enabled", 0) != 1) return 0;
        BlockingQueue<Integer> found = new LinkedBlockingQueue<>();
        NsdManager m = c.getSystemService(NsdManager.class);
        NsdManager.DiscoveryListener l = new NsdManager.DiscoveryListener() {
            public void onServiceFound(NsdServiceInfo s) {
                m.resolveService(s, new NsdManager.ResolveListener() {
                    public void onServiceResolved(NsdServiceInfo r) {
                        try { if (NetworkInterface.getByInetAddress(r.getHost()) != null) found.add(r.getPort()); }       // this headset, not another device
                        catch (SocketException e) { Log.i(TAG, "starter: " + e); }
                    }
                    public void onResolveFailed(NsdServiceInfo r, int e) {}
                });
            }
            public void onServiceLost(NsdServiceInfo s) {}
            public void onDiscoveryStarted(String t) {}
            public void onDiscoveryStopped(String t) {}
            public void onStartDiscoveryFailed(String t, int e) {}
            public void onStopDiscoveryFailed(String t, int e) {}
        };
        m.discoverServices("_adb-tls-connect._tcp", NsdManager.PROTOCOL_DNS_SD, l);
        try { Integer p = found.poll(10, TimeUnit.SECONDS); return p == null ? 0 : p; } finally { m.stopServiceDiscovery(l); }
    }

    private static void pause(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }

    /** One connection to the headset's adb: the little of its language that is needed to run one command. */
    private static class Adb implements Closeable {
        private Socket s;
        private DataInputStream in;
        private OutputStream out;
        private record Message(int kind, int a, int b, byte[] data) {}

        Adb(Context c, int port) throws Exception {
            s = new Socket();
            s.connect(new InetSocketAddress("127.0.0.1", port), 3000);
            try { greet(c, port); } catch (Exception e) { s.close(); throw e; }
        }

        private void greet(Context c, int port) throws Exception {
            streams();
            KeyStore.PrivateKeyEntry key = key();
            s.setSoTimeout(10000);
            send(CNXN, 0x01000001, 256 * 1024, "host::\0".getBytes());
            boolean signed = false;
            while (true) {
                Message m = read();
                if (m.kind == CNXN) { s.setSoTimeout(0); return; }
                if (m.kind == STLS) { send(STLS, 0x01000000, 0, new byte[0]); secure(key, port); }
                else if (m.kind == AUTH && !signed) { signed = true; send(AUTH, 2, 0, sign(key.getPrivateKey(), m.data)); }
                else if (m.kind == AUTH) {                   // it does not know the key yet: the headset asks the user
                    SharedPreferences p = c.getSharedPreferences("starter", 0);
                    if (p.getBoolean("asked", false)) throw new IOException("the key is not allowed");
                    p.edit().putBoolean("asked", true).commit();
                    Log.i(TAG, "starter: asking the user");
                    s.setSoTimeout(180000);
                    send(AUTH, 3, 0, publicKey((RSAPublicKey) key.getCertificate().getPublicKey()));
                } else throw new IOException("unexpected answer " + Integer.toHexString(m.kind));
            }
        }

        /** Runs one command and gives its output, until it ends. */
        void run(String what, java.util.function.Consumer<String> then) throws IOException {
            send(OPEN, 1, 0, (what + "\0").getBytes(StandardCharsets.UTF_8));
            try {
                while (true) {
                    Message m = read();
                    if (m.kind == CLSE) return;
                    if (m.kind == WRTE) { send(OKAY, 1, m.a, new byte[0]); then.accept(new String(m.data, StandardCharsets.UTF_8)); }
                }
            } catch (EOFException | SocketException e) { /* the headset closed it, for example because its port changes */ }
        }

        private void streams() throws IOException { in = new DataInputStream(new BufferedInputStream(s.getInputStream())); out = s.getOutputStream(); }

        private void send(int kind, int a, int b, byte[] data) throws IOException {
            int sum = 0;
            for (byte x : data) sum += x & 255;
            out.write(ByteBuffer.allocate(24 + data.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(kind).putInt(a).putInt(b).putInt(data.length).putInt(sum).putInt(~kind).put(data).array());
            out.flush();
        }

        private Message read() throws IOException {
            byte[] h = new byte[24];
            in.readFully(h);
            ByteBuffer b = ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
            int kind = b.getInt(), x = b.getInt(), y = b.getInt(), n = b.getInt();
            if (n < 0 || n > 1 << 20) throw new IOException("not adb");
            byte[] data = new byte[n];
            in.readFully(data);
            return new Message(kind, x, y, data);
        }

        /** The port of wireless debugging speaks TLS and knows us by the same key. */
        private void secure(KeyStore.PrivateKeyEntry key, int port) throws Exception {
            X509ExtendedKeyManager me = new X509ExtendedKeyManager() {
                public String chooseClientAlias(String[] t, Principal[] i, Socket s) { return KEY; }
                public String chooseServerAlias(String t, Principal[] i, Socket s) { return null; }
                public String[] getClientAliases(String t, Principal[] i) { return new String[]{KEY}; }
                public String[] getServerAliases(String t, Principal[] i) { return null; }
                public X509Certificate[] getCertificateChain(String a) { return new X509Certificate[]{(X509Certificate) key.getCertificate()}; }
                public PrivateKey getPrivateKey(String a) { return key.getPrivateKey(); }
            };
            X509TrustManager itself = new X509TrustManager() {         // the other side is this headset, on 127.0.0.1; adb's certificate is not signed by anyone
                public void checkClientTrusted(X509Certificate[] c, String t) {}
                public void checkServerTrusted(X509Certificate[] c, String t) {}
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            };
            SSLContext c = SSLContext.getInstance("TLSv1.3");
            c.init(new KeyManager[]{me}, new TrustManager[]{itself}, null);
            SSLSocket t = (SSLSocket) c.getSocketFactory().createSocket(s, "127.0.0.1", port, true);
            t.startHandshake();
            s = t;
            streams();
        }

        @Override public void close() throws IOException { s.close(); }
    }

    private static KeyStore.PrivateKeyEntry key() throws Exception {
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        if (!k.containsAlias(KEY)) {
            KeyPairGenerator g = KeyPairGenerator.getInstance("RSA", "AndroidKeyStore");
            g.initialize(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_DECRYPT).setKeySize(2048)
                .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA1, KeyProperties.DIGEST_SHA256)
                .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1, KeyProperties.SIGNATURE_PADDING_RSA_PSS)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            g.generateKeyPair();
        }
        return (KeyStore.PrivateKeyEntry) k.getEntry(KEY, null);
    }

    /** adb sends 20 random bytes and wants them signed as if they were a SHA-1 sum. */
    private static byte[] sign(PrivateKey key, byte[] token) throws GeneralSecurityException {
        Signature s = Signature.getInstance("NONEwithRSA");
        s.initSign(key);
        s.update(new BigInteger("3021300906052b0e03021a05000414", 16).toByteArray());
        s.update(token);
        return s.sign();
    }

    /** The way adb writes a public key: length, a helper number, the key, another helper, the exponent; all with the small end first. */
    static byte[] publicKey(RSAPublicKey k) {
        BigInteger n = k.getModulus(), word = BigInteger.ONE.shiftLeft(32);
        ByteBuffer b = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(64).putInt(n.mod(word).modInverse(word).negate().intValue());
        little(b, n);
        little(b, BigInteger.ONE.shiftLeft(4096).mod(n));
        b.putInt(k.getPublicExponent().intValue());
        return (Base64.encodeToString(b.array(), Base64.NO_WRAP) + " longwire\0").getBytes(StandardCharsets.US_ASCII);
    }
    private static void little(ByteBuffer b, BigInteger v) {
        byte[] x = v.toByteArray();
        for (int i = 0; i < 256; i++) b.put(i < x.length ? x[x.length - 1 - i] : 0);
    }
}
