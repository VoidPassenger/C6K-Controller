package io.github.voidpassenger.controllerc6k;

import android.os.SystemClock;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import static io.github.voidpassenger.controllerc6k.MagiConnect.Device;

/** One UDP listener shared by the picker, MagiConnect and Google TV recovery. */
final class TvDiscovery {
    private static final int PORT = 6537;
    private final Executor scanner = Executors.newSingleThreadExecutor();
    private final String client;
    private CompletableFuture<List<Device>> active;

    TvDiscovery(String id) { client = id; }

    synchronized CompletableFuture<List<Device>> scan() {
        if (active == null || active.isDone()) {
            active = CompletableFuture.supplyAsync(() -> {
                try { return discover(); }
                catch (IOException | SecurityException unavailable) { return new ArrayList<>(); }
            }, scanner);
        }
        return active;
    }

    static Device parse(String ip, String packet) {
        String[] f = packet.replace("\0","").trim().split(":", -1);
        if (f.length < 5 || !"TV".equals(f[3])) return null;
        int kind;
        try { kind = Integer.parseInt(f[4]) & 255; }
        catch (NumberFormatException malformed) { return null; }
        if (kind != 1 && kind != 3 && kind != 4) return null;
        String name = f[2].replace("&#058;", ":").replace("&#058", ":").trim();
        String[] hints = new String[Math.max(0, Math.min(f.length, 11) - 8)];
        if (hints.length > 0) System.arraycopy(f, 8, hints, 0, hints.length);
        return new Device(ip, name.isEmpty() ? "TCL C6K" : name, TvIdentity.UNKNOWN,
            f.length > 6 ? f[6] : "", hints);
    }

    private byte[] announcement(int kind) {
        String msg = "1:" + System.currentTimeMillis() + ":" + MagiConnect.APP_NAME
            + ":PHONE:" + kind + ":" + MagiConnect.APP_NAME + ":" + client + ":0:0\0";
        return msg.getBytes(StandardCharsets.UTF_8);
    }

    private List<Device> discover() throws IOException {
        Map<String,Device> found = new LinkedHashMap<>();
        try (DatagramSocket socket = new DatagramSocket(null)) {
            socket.setReuseAddress(true);
            socket.setBroadcast(true);
            socket.bind(new InetSocketAddress(PORT));
            socket.setSoTimeout(170);
            List<InetAddress> targets = new ArrayList<>();
            targets.add(InetAddress.getByName("255.255.255.255"));
            Enumeration<NetworkInterface> networks = NetworkInterface.getNetworkInterfaces();
            while (networks != null && networks.hasMoreElements()) {
                NetworkInterface network = networks.nextElement();
                for (java.net.InterfaceAddress address : network.getInterfaceAddresses()) {
                    InetAddress broadcast = address.getBroadcast();
                    if (broadcast instanceof Inet4Address && !targets.contains(broadcast)) targets.add(broadcast);
                }
            }
            byte[] bytes = new byte[4096];
            long start = SystemClock.elapsedRealtime(), next = start;
            while (SystemClock.elapsedRealtime() < start + 1900 && found.size() < 24) {
                if (SystemClock.elapsedRealtime() >= next) {
                    byte[] request = announcement(1);
                    for (InetAddress target : targets) {
                        try { socket.send(new DatagramPacket(request, request.length, target, PORT)); }
                        catch (IOException ignored) {}
                    }
                    next += 750;
                }
                DatagramPacket packet = new DatagramPacket(bytes, bytes.length);
                try { socket.receive(packet); }
                catch (SocketTimeoutException ignored) { continue; }
                InetAddress source = packet.getAddress();
                if (!(source instanceof Inet4Address) || !MagiConnect.isLocal(source)) continue;
                String ip = source.getHostAddress();
                String body = new String(bytes, 0, packet.getLength(), StandardCharsets.UTF_8);
                Device d = parse(ip, body);
                if (d == null) continue;
                if (!found.containsKey(ip) && body.contains(":TV:1:") && packet.getPort() == PORT) {
                    byte[] ack = announcement(3);
                    try { socket.send(new DatagramPacket(ack, ack.length, source, PORT)); }
                    catch (IOException ignored) {}
                }
                found.put(ip, d);
            }
        }
        return new ArrayList<>(found.values());
    }
}
