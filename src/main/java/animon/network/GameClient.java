package animon.network;

import animon.network.protocol.MessageType;
import animon.network.protocol.NetworkMessage;
import animon.network.protocol.StatusPayload;
import com.google.gson.JsonParseException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Client TCP milik Laptop 2. Menghubungkan {@link Socket} ke {@code hostIp:port} dengan timeout
 * di background daemon thread dan membaca aliran pesan NDJSON UTF-8 per baris.
 */
public final class GameClient implements NetworkEndpoint {

    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 5000;

    private final NetworkListener listener;
    private final int connectTimeoutMs;
    private final ExecutorService executor;
    private final Object writeLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicBoolean connectedFlag = new AtomicBoolean(false);
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

    private volatile Socket socket;
    private volatile PrintWriter writer;
    private volatile BufferedReader reader;

    public GameClient(NetworkListener listener) {
        this(listener, DEFAULT_CONNECT_TIMEOUT_MS);
    }

    public GameClient(NetworkListener listener, int connectTimeoutMs) {
        this.listener = Objects.requireNonNull(listener, "listener");
        this.connectTimeoutMs = Math.max(500, connectTimeoutMs);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "animon-client-io");
            t.setDaemon(true);
            return t;
        });
    }

    /** Menghubungkan ke Host secara asinkron di daemon thread. */
    public void connect(String hostIp, int port) {
        if (closed.get()) throw new IllegalStateException("GameClient sudah ditutup.");
        if (hostIp == null || hostIp.isBlank()) {
            listener.onError("Alamat IP Host tidak boleh kosong.", null);
            return;
        }
        if (!NetworkUtils.isValidPort(port)) {
            listener.onError("Port tidak valid (gunakan 1 sampai 65535).", null);
            return;
        }
        String ipTrimmed = hostIp.trim();
        executor.submit(() -> connectAndReadLoop(ipTrimmed, port));
    }

    private void connectAndReadLoop(String hostIp, int port) {
        Socket s = new Socket();
        this.socket = s;
        try {
            s.connect(new InetSocketAddress(hostIp, port), connectTimeoutMs);
            if (closed.get()) {
                closeQuietly(s);
                return;
            }
            s.setTcpNoDelay(true);
            this.reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            this.writer = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), false);
            connectedFlag.set(true);
            listener.onConnected(hostIp + ":" + port);
        } catch (SocketTimeoutException ex) {
            cleanupResources();
            if (!closed.get()) {
                listener.onError("Koneksi timeout (" + (connectTimeoutMs / 1000) + " detik) ke "
                        + hostIp + ":" + port + ". Pastikan Host aktif dan firewall mengizinkan port " + port + ".", ex);
            }
            return;
        } catch (UnknownHostException ex) {
            cleanupResources();
            if (!closed.get()) {
                listener.onError("Alamat IP/Host tidak dikenali: " + hostIp, ex);
            }
            return;
        } catch (ConnectException ex) {
            cleanupResources();
            if (!closed.get()) {
                listener.onError("Tidak dapat terhubung ke " + hostIp + ":" + port
                        + ". Pastikan Host sudah membuka room pada port tersebut.", ex);
            }
            return;
        } catch (IOException ex) {
            cleanupResources();
            if (!closed.get()) {
                listener.onError("Gagal menghubungkan ke Host: " + ex.getMessage(), ex);
            }
            return;
        }

        String disconnectReason = "Koneksi ke Host terputus.";
        try {
            String line;
            while (!closed.get() && (line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                try {
                    NetworkMessage msg = NetworkMessage.fromNdjson(line);
                    if (msg.getType() == MessageType.DISCONNECT) {
                        StatusPayload sp = msg.payloadAs(StatusPayload.class);
                        disconnectReason = (sp != null && sp.getMessage() != null && !sp.getMessage().isBlank())
                                ? sp.getMessage()
                                : "Host menutup pertandingan.";
                        break;
                    }
                    listener.onMessageReceived(msg);
                } catch (JsonParseException ex) {
                    listener.onError("Pesan NDJSON dari Host tidak valid: " + ex.getMessage(), ex);
                }
            }
            if (closed.get()) return;
        } catch (IOException ex) {
            if (closed.get()) return;
            disconnectReason = "Koneksi ke Host terputus secara tiba-tiba.";
        } finally {
            boolean wasLocallyClosed = closed.get();
            cleanupResources();
            if (!wasLocallyClosed && disconnectNotified.compareAndSet(false, true)) {
                listener.onDisconnected(disconnectReason);
            }
        }
    }

    @Override
    public boolean send(NetworkMessage message) {
        if (message == null || closed.get()) return false;
        synchronized (writeLock) {
            PrintWriter w = this.writer;
            if (w == null || closed.get()) return false;
            String line = message.toNdjson();
            w.print(line);
            w.print('\n');
            w.flush();
            return !w.checkError();
        }
    }

    /** Mengirim sinyal DISCONNECT sopan sebelum menutup socket. */
    public void sendDisconnectAndClose(String reason) {
        if (!closed.get() && isConnected()) {
            send(NetworkMessage.of(MessageType.DISCONNECT, "CLIENT", new StatusPayload("DISCONNECT", reason)));
        }
        disconnect();
    }

    @Override
    public void disconnect() {
        if (!closed.compareAndSet(false, true)) return;
        cleanupResources();
    }

    @Override
    public boolean isConnected() {
        Socket s = this.socket;
        return !closed.get() && connectedFlag.get() && s != null && s.isConnected() && !s.isClosed();
    }

    private void cleanupResources() {
        connectedFlag.set(false);
        synchronized (writeLock) {
            closeQuietly(writer);
            writer = null;
        }
        closeQuietly(reader);
        reader = null;
        closeQuietly(socket);
        socket = null;
        executor.shutdownNow();
    }

    private static void closeQuietly(AutoCloseable c) {
        if (c == null) return;
        try {
            c.close();
        } catch (Exception ignored) {
        }
    }
}
