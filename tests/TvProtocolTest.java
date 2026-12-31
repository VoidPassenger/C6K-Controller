package io.github.voidpassenger.controllerc6k;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

/** Known wire fixtures. No TV or network needed. */
public final class TvProtocolTest {
    private static final HexFormat HEX = HexFormat.of();
    private static TvProtocol fixture(String packets, ByteArrayOutputStream capture) {
        return new TvProtocol(new ByteArrayInputStream(HEX.parseHex(packets.replace(" ", ""))), capture);
    }
    static void check(boolean result) {
        if (!result) throw new AssertionError("Unexpected Android TV packet");
    }

    private static class FakeTv implements TvSession.Transport {
        boolean closed, failWrite;
        int opens, presses;
        @Override public void open(String ip, String pin) { opens++; }
        @Override public void command(String link) throws IOException {
            presses++;
            if (failWrite) throw new java.net.SocketException("Write interrupted");
        }
        @Override public void listen() {}
        @Override public void cancel() { closed = true; }
        @Override public boolean closed() { return closed; }
    }

    static void moveTv() throws Exception {
        TvIdentity legacy = TvIdentity.saved("182233445566", "");
        TvIdentity actual = TvIdentity.handshake("159>>TV>>1:TC>>OS>>N>>18:22:33:44:55:66>>1>>>>>>>>>>>>SERIAL-1".split(">>", -1));
        check(actual.matches(legacy) && actual.serial().equals("SERIAL-1"));
        check(actual.matches(TvIdentity.saved("serial:SERIAL-1", "")));
        check(legacy.priority("TV", new String[]{"00", "18&#05822&#05833&#05844&#05855&#05866"}, "TCL") == 2);
        check(!actual.matches(new TvIdentity("182233445566", "SERIAL-2")));
        check(actual.matches(new TvIdentity("282233445566", "SERIAL-1")));
        check(!TvIdentity.saved("02:00:00:00:00:00","null").known());
        check(!legacy.matches(TvIdentity.UNKNOWN));
        check(!TvIdentity.UNKNOWN.matches(TvIdentity.UNKNOWN));
        check(!TvIdentity.saved("serial:null","").known());
        check(legacy.priority("TV", new String[]{"28:22:33:44:55:66"}, "TV") == 0);
        check(legacy.withPrevious(actual).serial().equals("SERIAL-1"));
        MagiConnect.Device tv = TvDiscovery.parse("192.168.1.2",
            "1:25:Living&#058room:TV:259:Living:1010:0:18&#05822&#05833&#05844&#05855&#05866:0:0\0");
        check(tv != null && tv.name().equals("Living:room") && tv.capabilities().equals("1010"));
        check(legacy.priority("TV", tv.hints(), tv.name()) == 2);
        check(TvDiscovery.parse("192.168.1.2", "1:25:phone:PHONE:1") == null);
        check(TvDiscovery.parse("192.168.1.2", "1:25:TV:TV:2") == null);
        check(TvDiscovery.parse("192.168.1.2", "1:25:TV:TV:BAD") == null);
        FakeTv before = new FakeTv(), after = new FakeTv();
        TvSession session = new TvSession(() -> before.opens == 0 ? before : after, 0);
        session.warmUp("192.168.1.3", "paired");
        session.send("192.168.1.4", "paired", null);
        check(before.closed && before.presses == 0 && after.opens == 1 && after.presses == 1);
        session.cancel();
        System.out.println("OK: DHCP, legacy MAC, serial, unexpected TV, discovery and Google TV endpoint changes");
    }

    static void session() throws Exception {
        moveTv();
        FakeTv tv = new FakeTv();
        TvSession session = new TvSession(() -> tv, 0);
        session.warmUp("192.168.0.3", "test");
        session.send("192.168.0.3", "test", null);
        check(tv.opens == 1 && tv.presses == 1);
        tv.failWrite = true;
        try {
            session.send("192.168.0.3", "test", null);
            throw new AssertionError("Write should fail");
        } catch (IOException expected) {}
        check(tv.presses == 2);
        session.cancel();
        try {
            session.send("192.168.0.3", "test", null);
            throw new AssertionError("Sent on cancelled session");
        } catch (IOException expected) {}
        FakeTv unavailable = new FakeTv();
        unavailable.closed = true;
        FakeTv replacement = new FakeTv();
        TvSession retry = new TvSession(() -> unavailable.opens == 0 ? unavailable : replacement, 0);
        retry.send("192.168.0.3", "test", null);
        check(unavailable.presses == 0 && replacement.opens == 1 && replacement.presses == 1);
        System.out.println("OK: warm-up, reconnect before first press, no duplicate SEARCH");
    }

    public static void main(String[] args) throws Exception {
        session();
        for (String ip : new String[]{"127.0.0.1", "8.8.8.8", "localhost", "192.168.1.256", "10.0.0.1:6466"})
            check(GoogleTvClient.address(ip) == null);
        check(GoogleTvClient.address("192.168.1.2") != null);
        var out = new ByteArrayOutputStream();
        TvProtocol pairing = fixture("07 080210c8015a00 08 080210c801a20100 08 080210c801fa0100", out);
        pairing.requestCode();
        String name = out.toString(StandardCharsets.ISO_8859_1);
        check(name.contains("C6K Controller") && name.contains("atvremote"));
        check(HEX.formatHex(out.toByteArray()).endsWith("080310061801 10 080210c801f201080a04080310061001".replace(" ","")));
        try {
            fixture("07 08021090035a00", out).requestCode();
            throw new AssertionError("Pairing rejection ignored");
        } catch (TvProtocol.Rejected expected) {}
        // Some TVs deliver RemoteStart before the active acknowledgement.
        var reordered = fixture("05 0a0308e704 05 c202020801 02 1200", out);
        reordered.start();
        check(HEX.formatHex(out.toByteArray()).endsWith("05120308e704"));
        String start = "05 0a0308e704 02 1200 04 4202080a 05 c202020801";
        var remote = fixture(start, out);
        remote.start();
        check(HEX.formatHex(out.toByteArray()).endsWith("044a02080a"));
        out.reset();
        remote.command(null);
        check(HEX.formatHex(out.toByteArray()).equals("06520408541003"));
        out.reset();
        remote.command(TvProtocol.link(Remote.APPS[0]));
        check(HEX.formatHex(out.toByteArray()).equals("0fd2050c0a0a6e6574666c69783a2f2f"));
        check(TvProtocol.link(Remote.APPS[1]).equals("https://www.youtube.com"));
        check(TvProtocol.link(Remote.APPS[2]).equals("https://app.primevideo.com"));
        check(TvProtocol.link(Remote.APPS[3]).equals("https://www.disneyplus.com"));
        check(TvProtocol.link(Remote.APPS[4]) == null && TvProtocol.link(Remote.APPS[5]) == null);
        var limited = fixture("04 0a020823 02 1200 03 c20200", out);
        limited.start();
        try {
            limited.command("netflix://");
            throw new AssertionError("Missing app link capability");
        } catch (TvProtocol.Unsupported expected) {}
        for (String bad : new String[]{"ffffffff7f", "8080808080", "010a", "02 0a0f", "05 0a03"}) {
            try {
                fixture(bad, out).start();
                throw new AssertionError("Malformed packet accepted");
            } catch (IOException expected) {}
        }
        System.out.println("OK: Google TV pairing, SEARCH 84, ping, app links and malformed frames");
    }
}
