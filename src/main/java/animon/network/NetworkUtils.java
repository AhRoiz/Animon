package animon.network;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Utilitas jaringan untuk mendeteksi alamat IPv4 LAN aktif pada perangkat Host
 * sambil mengabaikan antarmuka loopback ({@code 127.0.0.1}) dan antarmuka nonaktif.
 */
public final class NetworkUtils {

    public static final int DEFAULT_PORT = 5000;

    private NetworkUtils() {
    }

    /** Mengembalikan alamat IPv4 LAN utama (atau {@code 127.0.0.1} jika tidak ada jaringan aktif). */
    public static String detectLanIpv4() {
        List<String> candidates = listLanIpv4Addresses();
        return candidates.isEmpty() ? "127.0.0.1" : candidates.get(0);
    }

    /** Daftar seluruh alamat IPv4 aktif non-loopback yang diurutkan berdasarkan prioritas LAN. */
    public static List<String> listLanIpv4Addresses() {
        List<ScoredAddress> found = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) return List.of();
            for (NetworkInterface nif : Collections.list(interfaces)) {
                if (!nif.isUp() || nif.isLoopback() || nif.isPointToPoint()) continue;
                String name = (nif.getName() + " " + nif.getDisplayName()).toLowerCase(Locale.ROOT);
                boolean virtualHint = name.contains("virtual") || name.contains("vmware")
                        || name.contains("vbox") || name.contains("hyper-v")
                        || name.contains("wsl") || name.contains("docker")
                        || name.contains("vethernet") || name.contains("loopback");

                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (!(addr instanceof Inet4Address)) continue;
                    if (addr.isLoopbackAddress() || addr.isAnyLocalAddress() || addr.isMulticastAddress()) continue;
                    String ip = addr.getHostAddress();
                    int score = scoreAddress(addr, ip, virtualHint);
                    found.add(new ScoredAddress(ip, score));
                }
            }
        } catch (SocketException ignored) {
        }
        found.sort(Comparator.comparingInt((ScoredAddress s) -> s.score).reversed());
        List<String> result = new ArrayList<>();
        for (ScoredAddress s : found) {
            if (!result.contains(s.ip)) result.add(s.ip);
        }
        return result;
    }

    private static int scoreAddress(InetAddress addr, String ip, boolean virtualHint) {
        int score = 0;
        if (addr.isSiteLocalAddress()) score += 100;
        if (ip.startsWith("192.168.")) score += 40;
        else if (ip.startsWith("10.")) score += 30;
        else if (ip.startsWith("172.")) score += 20;
        if (addr.isLinkLocalAddress()) score -= 80;
        if (virtualHint) score -= 50;
        return score;
    }

    public static boolean isValidPort(int port) {
        return port >= 1 && port <= 65535;
    }

    private static final class ScoredAddress {
        final String ip;
        final int score;

        ScoredAddress(String ip, int score) {
            this.ip = ip;
            this.score = score;
        }
    }
}
