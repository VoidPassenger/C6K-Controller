package io.github.voidpassenger.controllerc6k;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

final class MagiConnect {
    interface Result<T> { void complete(T value, String error); }
    record Device(String ip, String name, TvIdentity identity, String capabilities, String[] hints) {
        Device(String ip, String name) { this(ip, name, TvIdentity.UNKNOWN, "", new String[0]); }
        int priority(Device d) { return identity.priority(name, d.hints, d.name); }
    }
    private interface Job<T> { T run() throws Exception; }

    private static final int CONTROL = 6553;
    private static final int MAX_FRAME = 1024 * 1024;
    static final String APP_NAME = "C6K Controller";
    private static final byte[] IV = {
        0x12, 0x34, 0x56, 0x78, (byte) 0x90, (byte) 0xab, (byte) 0xcd, (byte) 0xef,
        0x12, 0x34, 0x56, 0x78, (byte) 0x90, (byte) 0xab, (byte) 0xcd, (byte) 0xef
    };
    private static MagiConnect instance;

    static synchronized MagiConnect get(Context context) {
        if (instance == null) instance = new MagiConnect(context.getApplicationContext());
        return instance;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService wire = Executors.newSingleThreadScheduledExecutor();
    private final Context app;
    private final SharedPreferences prefs;
    private final String id;
    private final TvDiscovery discovery;
    private volatile Device device;
    private volatile Session session;
    private volatile Socket opening;
    private volatile int generation;
    // Only the wire thread runs jobs. Changing the target invalidates queued jobs too.
    private int running;
    private long failedAt = -1;
    private int failedGeneration = -1;
    private volatile Runnable observer;

    private MagiConnect(Context context) {
        app = context;
        prefs = Remote.prefs(context);
        String saved = prefs.getString("client_id", "");
        id = saved.isEmpty() ? UUID.randomUUID().toString() : saved;
        if (saved.isEmpty()) prefs.edit().putString("client_id", id).apply();
        discovery = new TvDiscovery(id);
        String ip = prefs.getString("tv_ip", "");
        if (!ip.isEmpty()) {
            TvIdentity savedId = TvIdentity.saved(prefs.getString("tv_identity", ""), prefs.getString("tv_serial", ""));
            device = new Device(ip, prefs.getString("tv_name", "TCL C6K"), savedId,
                prefs.getString("tv_capabilities", ""), new String[0]);
        }
        watchNetwork();
        wire.scheduleWithFixedDelay(() -> {
            Session channel = session;
            if (channel == null) return;
            try { channel.check(6000, 2400); }
            catch (Exception failure) { closeSession(); }
        }, 6, 6, TimeUnit.SECONDS);
    }

    // A process can outlive the access point where it opened its TCP session.
    // The singleton owns one callback, without retaining a screen or requesting Wi-Fi.
    private void watchNetwork() {
        ConnectivityManager cm = app.getSystemService(ConnectivityManager.class);
        if (cm == null) return;
        try {
            cm.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                private Network current;
                @Override public void onAvailable(Network network) {
                    if (current != null && !current.equals(network)) invalidate();
                    current = network;
                    if (device != null && !live()) notifyState();
                }
                @Override public void onLost(Network network) {
                    if (network.equals(current)) {
                        current = null;
                        invalidate();
                    }
                }
            }, main);
        } catch (RuntimeException unavailable) {
            // TCP checks still handle changes on systems without network callbacks.
        }
    }

    Device device() { return device; }
    boolean live() { return session != null; }
    void observe(Runnable listener) { observer = listener; }
    void removeObserver(Runnable listener) { if (observer == listener) observer = null; }

    private void notifyState() {
        main.post(() -> {
            Runnable listener = observer;
            if (listener != null) listener.run();
        });
    }

    void reconnect(Result<Device> result) {
        run(() -> sessionForDevice().device, result);
    }

    CompletableFuture<List<Device>> find() { return discovery.scan(); }

    void scan(Result<List<Device>> result) {
        find().whenComplete((list, error) -> main.post(() ->
            result.complete(list, error == null ? null : message(R.string.same_wifi))));
    }

    private static void close(Socket socket) {
        if (socket != null) try { socket.close(); } catch (IOException ignored) {}
    }

    // Do not queue the cancellation behind a blocked read or a TV confirmation dialog.
    private synchronized void invalidate() {
        generation++;
        close(opening);
        closeSession();
    }

    void forget() {
        invalidate();
        device = null;
        prefs.edit().remove("tv_ip").remove("tv_name").remove("tv_identity").remove("tv_serial")
            .remove("tv_capabilities").remove("catalog_ip").apply();
        notifyState();
    }

    void cancelConnect() { invalidate(); }

    void connect(Device candidate, Result<Device> result) {
        invalidate();
        run(() -> open(candidate, candidate.identity, 28000, 2300).device, result);
    }

    private void current() throws IOException {
        if (running != generation) throw new InterruptedIOException();
    }

    private Session open(Device target, TvIdentity expected, int wait, int timeout) throws Exception {
        Socket socket = new Socket();
        opening = socket;
        try {
            current();
            Session connected = new Session(socket, target, expected, wait, timeout);
            synchronized (this) {
                current();
                Device old = device;
                Device actual = connected.device;
                boolean same = old != null && old.identity.matches(actual.identity);
                SharedPreferences.Editor change = prefs.edit();
                if (same && old.ip.equals(prefs.getString("catalog_ip", ""))) {
                    change.putString("catalog_ip", actual.ip);
                } else if (!same) change.remove("catalog_ip");
                change.putString("tv_ip", actual.ip).putString("tv_name", actual.name)
                    .putString("tv_identity", actual.identity.mac()).putString("tv_serial", actual.identity.serial())
                    .putString("tv_capabilities", actual.capabilities).apply();
                device = actual;
                session = connected;
                notifyState();
                return connected;
            }
        } catch (Exception failure) {
            close(socket);
            throw failure;
        } finally {
            opening = null;
        }
    }

    void send(String command, Result<Void> result) {
        run(() -> { sessionForDevice().send(command); return null; }, result);
    }

    void apps(Result<List<Remote.App>> result) {
        run(() -> {
            Session channel = sessionForDevice();
            channel.send("223>>GET");
            String[] response = channel.receive("223>>GET", 3000).split(">>", 3);
            Map<String, Remote.App> apps = new LinkedHashMap<>();
            if (response.length == 3) {
                for (String row : response[2].split(">")) {
                    String[] fields = row.split("::", 4);
                    if (fields.length < 2 || !AppLibrary.valid(fields[0]) || fields[1].trim().isEmpty()) continue;
                    String artwork = fields.length > 2 ? fields[2].trim() : "";
                    Remote.App app = AppLibrary.fromTv(fields[0], fields[1].trim(), artwork);
                    apps.put(app.id(), app);
                }
            }
            List<Remote.App> items = new ArrayList<>(apps.values());
            items.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
            AppLibrary.cache(prefs, items, channel.device.ip());
            return items;
        }, result);
    }

    void inputs(Result<List<Remote.Input>> result) {
        run(() -> readInputs(sessionForDevice()), result);
    }

    private List<Remote.Input> readInputs(Session channel) throws Exception {
        channel.send("269>>1");
        String[] parts = channel.receive("269>>1", 2200).split(">>", 3);
        if (parts.length < 3) throw new IOException(message(R.string.input_list_error));
        return parseInputs(new JSONObject(parts[2]).getJSONArray("data"));
    }

    private String lastShortcutInput;

    void nextInput(Result<Void> result) {
        run(() -> {
            Session channel = sessionForDevice();
            List<Remote.Input> ports;
            try {
                ports = readInputs(channel);
            } catch (SocketTimeoutException e) {
                channel.send(Remote.wifiCommand(Remote.Key.INPUT));
                return null;
            }
            if (ports.isEmpty()) {
                channel.send(Remote.wifiCommand(Remote.Key.INPUT));
                return null;
            }
            int current = -1;
            for (int i = 0; i < ports.size(); i++) {
                if (ports.get(i).selected()) current = i;
            }
            if (current == -1) {
                for (int i = 0; i < ports.size(); i++) {
                    if ((channel.device.ip + "|" + ports.get(i).id()).equals(lastShortcutInput)) current = i;
                }
            }
            Remote.Input next = ports.get((current + 1) % ports.size());
            channel.send("269>>2>>" + next.id());
            lastShortcutInput = channel.device.ip + "|" + next.id();
            return null;
        }, result);
    }

    private List<Remote.Input> parseInputs(JSONArray data) {
        Map<String, Remote.Input> ports = new LinkedHashMap<>();
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item == null || item.optBoolean("hidden")) continue;
            String id = inputValue(item, "inputId");
            if (id.contains(">>") || id.indexOf(0) >= 0) continue;
            String physicalId = id.replace("com.tcl.tvinput/com.tcl.tvinput.", "com.tcl.tvinput/.");
            for (Remote.Input port : Remote.INPUTS) {
                if (!port.id().equalsIgnoreCase(physicalId)) continue;
                Remote.Input previous = ports.get(port.id());
                boolean selected = item.optBoolean("isSelect") || (previous != null && previous.selected());
                String custom = inputValue(item, "customLabel");
                String label = port.defaultName(Languages.context(app));
                if (!custom.isEmpty() && !custom.replace(" ", "").equalsIgnoreCase(label.replace(" ", ""))) {
                    label += " · " + custom;
                } else if (previous != null) {
                    label = previous.name();
                }
                ports.put(port.id(), new Remote.Input(id, label, selected));
                break;
            }
        }
        List<Remote.Input> sorted = new ArrayList<>(ports.size());
        for (Remote.Input port : Remote.INPUTS) {
            Remote.Input available = ports.get(port.id());
            if (available != null) sorted.add(available);
        }
        return sorted;
    }

    private static String inputValue(JSONObject item, String field) {
        String value = item.optString(field, "").trim();
        return "null".equalsIgnoreCase(value) ? "" : value;
    }

    // Each edit is the current contents of the field, not a key code.
    final class Keyboard {
        private Session channel;
        private String lastText;

        void open(Result<Void> result) {
            run(() -> { prepare(); return null; }, result);
        }

        private void prepare() throws Exception {
            Session current = sessionForDevice();
            if (channel == current) return;
            current.send("249");
            channel = current;
            lastText = null;
        }

        private void write(String text) throws Exception {
            prepare();
            if (!text.equals(lastText)) channel.send("155>>" + text);
            lastText = text;
        }

        void update(String text, Result<Void> result) {
            run(() -> { write(text); return null; }, result);
        }

        void confirm(String text, Result<Void> result) {
            run(() -> {
                write(text);
                channel.send("149>>68");
                return null;
            }, result);
        }
    }

    private <T> void run(Job<T> job, Result<T> result) {
        int requested = generation;
        long submitted = SystemClock.elapsedRealtime();
        wire.execute(() -> {
            // Drop queued taps from a failed connection instead of sending a
            // burst of stale keys once a sleeping TV eventually comes online.
            if (requested != generation || (failedGeneration == requested && submitted < failedAt)) {
                main.post(() -> result.complete(null, message(R.string.wifi_error)));
                return;
            }
            running = requested;
            try {
                current();
                T value = job.run();
                main.post(() -> {
                    if (generation == requested) result.complete(value, null);
                    else result.complete(null, message(R.string.wifi_error));
                });
            } catch (Exception e) {
                if (generation == requested && (e instanceof IOException || e instanceof java.security.GeneralSecurityException)) {
                    failedGeneration = requested;
                    failedAt = SystemClock.elapsedRealtime();
                    closeSession();
                }
                main.post(() -> result.complete(null, describe(e)));
            }
        });
    }

    private String message(int id) {
        return Languages.context(app).getString(id);
    }

    private String describe(Exception e) {
        if (e instanceof SocketTimeoutException) return message(R.string.timeout);
        if (e instanceof IOException && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                && !(e instanceof java.net.SocketException)) return e.getMessage();
        return message(R.string.wifi_error);
    }

    private Session sessionForDevice() throws Exception {
        current();
        Session channel = session;
        if (channel != null) {
            try {
                channel.check(3500, 1400);
                current();
                return channel;
            } catch (Exception failedProbe) {
                closeSession();
                current();
            }
        }
        Device saved = device;
        if (saved == null || !saved.identity.known()) throw new IOException(message(R.string.choose_tv));
        // Only retry the handshake. A key, power toggle or text write is never replayed.
        try { return open(saved, saved.identity, 2700, 1400); }
        catch (Exception first) {
            current();
            CompletableFuture<List<Device>> search = find();
            List<Device> found;
            while (true) {
                current();
                try { found = search.get(100, TimeUnit.MILLISECONDS); break; }
                catch (TimeoutException pending) { /* Allow a manual IP to interrupt discovery. */ }
            }
            int attempts = 0;
            for (int priority = 2; priority > 0; priority--) {
                for (Device candidate : found) {
                    if (saved.priority(candidate) != priority) continue;
                    current();
                    if (++attempts > 2) throw first;
                    try { return open(candidate, saved.identity, 1750, 1000); }
                    catch (Exception unavailable) { current(); }
                }
            }
            throw first;
        }
    }

    private synchronized void closeSession() {
        Session channel = session;
        if (channel == null) return;
        session = null;
        close(channel.socket);
        notifyState();
    }

    static boolean isLocal(InetAddress address) {
        return address.isSiteLocalAddress() || address.isLinkLocalAddress()
            || (address instanceof Inet4Address && address.isLoopbackAddress());
    }

    private InetAddress localAddress(String ip) throws IOException {
        if (!ip.matches("\\d{1,3}(\\.\\d{1,3}){3}")) throw new IOException(message(R.string.enter_ipv4));
        String[] parts = ip.split("\\.");
        byte[] raw = new byte[4];
        for (int i = 0; i < 4; i++) {
            int part = Integer.parseInt(parts[i]);
            if (part > 255) throw new IOException(message(R.string.invalid_ip));
            raw[i] = (byte) part;
        }
        InetAddress address = InetAddress.getByAddress(raw);
        if (!isLocal(address)) throw new IOException(message(R.string.local_ip));
        return address;
    }

    private final class Session {
        final Socket socket;
        final DataInputStream input;
        final DataOutputStream output;
        final Device device;
        int algorithm = 0;
        long lastReply;

        Session(Socket socket, Device target, TvIdentity expected, int waitMillis, int timeout) throws Exception {
            this.socket = socket;
            socket.connect(new InetSocketAddress(localAddress(target.ip), CONTROL), timeout);
            socket.setKeepAlive(true);
            socket.setTcpNoDelay(true);
            input = new DataInputStream(new java.io.BufferedInputStream(socket.getInputStream()));
            output = new DataOutputStream(socket.getOutputStream());
            send("159>>" + APP_NAME + ">>1>>" + id + ">>1>>1");
            String[] fields = receive("159", waitMillis).split(">>", -1);
            if (fields.length < 6 || fields[1].trim().isEmpty()) throw new IOException(message(R.string.invalid_response));
            TvIdentity actual = TvIdentity.handshake(fields);
            if (expected.known() && !expected.matches(actual)) throw new IOException(message(R.string.different_tv));
            if (fields.length > 6 && !fields[6].trim().isEmpty()) algorithm = Integer.parseInt(fields[6]);
            if (algorithm < -1 || algorithm > 1) throw new IOException(message(R.string.unsupported_mode));
            Device previous = MagiConnect.this.device;
            boolean same = previous != null && previous.identity.matches(actual);
            if (same) actual = actual.withPrevious(previous.identity);
            String name = same && target.name.equals("TCL C6K") ? previous.name : target.name;
            String caps = same && target.capabilities.isEmpty() ? previous.capabilities : target.capabilities;
            device = new Device(socket.getInetAddress().getHostAddress(), name, actual, caps, new String[0]);
        }

        void send(String message) throws Exception {
            byte[] body = message.getBytes(StandardCharsets.UTF_8);
            if (algorithm == 1) body = cipher(Cipher.ENCRYPT_MODE).doFinal(body);
            byte[] packet = java.nio.ByteBuffer.allocate(4 + body.length).putInt(body.length).put(body).array();
            output.write(packet);
            output.flush();
        }

        String receive(String prefix, int maxWait) throws Exception {
            long deadline = SystemClock.elapsedRealtime() + maxWait;
            for (int count = 0; count < 48; count++) {
                long remaining = deadline - SystemClock.elapsedRealtime();
                if (remaining <= 0) throw new SocketTimeoutException();
                socket.setSoTimeout((int) remaining);
                String frame = readFrame();
                if (frame.equals(prefix) || frame.startsWith(prefix + ">>")) return frame;
            }
            throw new IOException(message(R.string.unexpected));
        }

        private String readFrame() throws Exception {
            int size = input.readInt();
            if (size <= 0 || size >= MAX_FRAME) throw new IOException(message(R.string.invalid_response));
            byte[] bytes = new byte[size];
            input.readFully(bytes);
            if (algorithm == 1) bytes = cipher(Cipher.DECRYPT_MODE).doFinal(bytes);
            lastReply = SystemClock.elapsedRealtime();
            return new String(bytes, StandardCharsets.UTF_8).replaceFirst("\\x00+$", "");
        }

        void check(int age, int wait) throws Exception {
            if (SystemClock.elapsedRealtime() - lastReply < age) return;
            socket.setSoTimeout(wait);
            // Discard queued notifications before asking for a fresh sign of life.
            for (int n = 0; n < 32 && input.available() >= 4; n++) readFrame();
            send("150>>");
            readFrame();
        }

        private Cipher cipher(int mode) throws Exception {
            Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
            SecretKeySpec key = new SecretKeySpec("tnscreentnscreen".getBytes(StandardCharsets.UTF_8), "AES");
            cipher.init(mode, key, new IvParameterSpec(IV));
            return cipher;
        }
    }
}
