package io.github.voidpassenger.controllerc6k;

import java.util.Locale;

/** Discovery is a hint. Only information from the TCP handshake is saved. */
record TvIdentity(String mac, String serial) {
    static final TvIdentity UNKNOWN = new TvIdentity("", "");

    TvIdentity {
        mac = normalize(mac);
        serial = serial.trim();
        if (!serial.matches("[A-Za-z0-9_.-]{4,128}") || serial.matches("(?i)null|unknown|none|0+|f+|undefined"))
            serial = "";
    }

    static String normalize(String value) {
        String mac = value.trim().replace("&#058;", "").replace("&#058", "")
            .replace(":", "").replace("-", "").toLowerCase(Locale.ROOT);
        return mac.matches("[0-9a-f]{12}") && !mac.equals("000000000000")
            && !mac.equals("ffffffffffff") && !mac.equals("020000000000") ? mac : "";
    }

    static TvIdentity saved(String id, String serial) {
        return id.startsWith("serial:") ? new TvIdentity("", id.substring(7)) : new TvIdentity(id, serial);
    }

    static TvIdentity handshake(String[] fields) {
        return new TvIdentity(fields[5], fields.length > 12 ? fields[12] : "");
    }

    boolean known() { return !mac.isEmpty() || !serial.isEmpty(); }

    boolean matches(TvIdentity other) {
        if (!serial.isEmpty() && !other.serial.isEmpty()) return serial.equals(other.serial);
        return !mac.isEmpty() && mac.equals(other.mac);
    }

    TvIdentity withPrevious(TvIdentity previous) {
        if (!matches(previous)) return this;
        return new TvIdentity(mac.isEmpty() ? previous.mac : mac, serial.isEmpty() ? previous.serial : serial);
    }

    // A matching announcement gets priority. A missing MAC can only nominate a
    // candidate for a handshake; a name or IP never authorizes a new address.
    int priority(String name, String[] advertised, String candidateName) {
        if (!known()) return 0;
        boolean present = false;
        for (String entry : advertised) {
            String hint = normalize(entry);
            if (hint.isEmpty()) continue;
            if (hint.equals(mac)) return 2;
            present = true;
        }
        return (!present || !serial.isEmpty()) && candidateName.equalsIgnoreCase(name) ? 1 : 0;
    }
}
