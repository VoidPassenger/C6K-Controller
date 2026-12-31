package io.github.voidpassenger.controllerc6k;

import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.io.EOFException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** All control work is serialized by TvSync. The UI can cancel a pending connection. */
final class TvSession {
    interface Transport {
        void open(String ip, String expected) throws Exception;
        void command(String link) throws IOException;
        void listen();
        boolean closed();
        void cancel();
    }

    private final Supplier<Transport> factory;
    private final long settleNanos;
    private volatile boolean cancelled;
    private volatile Transport socket;
    private long readyAt;
    private String address, serverKey;

    TvSession() {
        // Some TCL receivers report RemoteStart before their input handler is listening.
        this(GoogleTvClient::new, 900);
    }

    TvSession(Supplier<Transport> factory, int settleMs) {
        this.factory = factory;
        settleNanos = TimeUnit.MILLISECONDS.toNanos(settleMs);
    }

    void warmUp(String ip, String pin) throws Exception {
        if (cancelled) throw new IOException();
        if (socket != null && !socket.closed()) {
            if (ip.equals(address) && pin.equals(serverKey)) return;
            socket.cancel();
        }
        Transport candidate = factory.get();
        socket = candidate;
        try {
            if (cancelled) throw new IOException();
            candidate.open(ip, pin);
            if (cancelled) throw new IOException();
            address = ip;
            serverKey = pin;
            readyAt = System.nanoTime() + settleNanos;
            // Service pings and TV events even while the first command is waiting.
            new Thread(candidate::listen, "C6K TV events").start();
        } catch (Exception failed) {
            candidate.cancel();
            throw failed;
        }
    }

    void send(String ip, String pin, String link) throws Exception {
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                warmUp(ip, pin);
                long remaining = readyAt - System.nanoTime();
                if (remaining > 0) TimeUnit.NANOSECONDS.sleep(remaining);
                if (cancelled) throw new IOException();
                if (!socket.closed()) break;
            } catch (SocketException | SocketTimeoutException | EOFException failure) {
                if (cancelled || attempt != 0) throw failure;
            }
        }
        if (cancelled || socket == null || socket.closed()) throw new IOException();
        // SEARCH toggles the Assistant on some TVs. Never replay a write that may
        // have reached the TV. Only the connection phase above can be retried.
        socket.command(link);
    }

    boolean cancelled() { return cancelled; }

    void cancel() {
        cancelled = true;
        Transport current = socket;
        if (current != null) current.cancel();
    }
}
