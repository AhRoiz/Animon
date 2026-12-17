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
import java.net.BindException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Server TCP milik Laptop 1 (Host). Membuka {@link ServerSocket} pada port yang ditentukan,
 * menerima tepat 1 koneksi Client di daemon thread, dan memproses pesan NDJSON UTF-8 per baris.
 */
public final class HostServer implements NetworkEndpoint {

    private final int port;
    private final NetworkListener listener;
    private final ExecutorService executor;
    private final Object writeLock = new Object();
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicBoolean disconnectNotified = new AtomicBoolean(false);

    private volatile ServerSocket serverSocket;
    private volatile Socket clientSocket;
    private volatile PrintWriter writer;
    private volatile BufferedReader reader;

    public HostServer(int port, NetworkListener listener) {
        if (!NetworkUtils.isValidPort(port)) {
            throw new IllegalArgumentException("Port harus berada di rentang 1..65535: " + port);
        }
        this.port = port;
        this.listener = Objects.requireNonNull(listener, "listener");
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "animon-host-io-" + port);
            t.setDaemon(true);
            return t;
        });
    }

    /**
     * Melakukan bind {@link ServerSocket} lalu menjalankan loop accept dan readLine di background thread.
     *
     * @throws IOException termasuk {@link BindException} bila port sudah dipakai aplikasi lain.
     */
    public void start() throws IOException {
        if (closed.get()) throw new IllegalStateException("HostServer sudah ditutup.");
        ServerSocket ss = new ServerSocket();
        ss.setReuseAddress(true);
        try {
            ss.bind(new InetSocketAddress(port), 1);
        } catch (IOException ex) {
            closeQuietly(ss);
            executor.shutdownNow();
            closed.set(true);
            throw ex;
        }
        this.serverSocket = ss;
        executor.submit(this::acceptAndReadLoop);
    }

    private void acceptAndReadLoop() {
        String disconnectReason = "Koneksi dengan Client terputus.";
        try {
            ServerSocket ss = this.serverSocket;
            if (ss == null || closed.get()) return;

            Socket client = ss.accept();
            // Tutup ServerSocket setelah 1 Client diterima agar ketat 1v1 dan port segera bersih.
            closeQuietly(ss);
            this.serverSocket = null;

            if (closed.get()) {
                closeQuietly(client);
                return;
            }

            client.setTcpNoDelay(true);
            this.clientSocket = client;
            this.reader = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
            this.writer = new PrintWriter(new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8), false);

            String remote = client.getRemoteSocketAddress() != null
                    ? client.getRemoteSocketAddress().toString()
                    : "client";
            listener.onConnected(remote);

            String line;
            while (!closed.get() && (line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                try {
                    NetworkMessage msg = NetworkMessage.fromNdjson(line);
                    if (msg.getType() == MessageType.DISCONNECT) {
                        StatusPayload sp = msg.payloadAs(StatusPayload.class);
                        disconnectReason = (sp != null && sp.getMessage() != null && !sp.getMessage().isBlank())
                                ? sp.getMessage()
                                : "Client keluar dari permainan.";
                        break;
                    }
                    listener.onMessageReceived(msg);
                } catch (JsonParseException ex) {
                    listener.onError("Pesan NDJSON dari Client tidak valid: " + ex.getMessage(), ex);
                }
            }
            if (closed.get()) return;
        } catch (IOException ex) {
            if (closed.get()) return;
            disconnectReason = "Koneksi dengan Client terputus secara tiba-tiba.";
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

    /** Mengirim sinyal DISCONNECT secara sopan sebelum menutup socket. */
    public void sendDisconnectAndClose(String reason) {
        if (!closed.get() && isConnected()) {
            send(NetworkMessage.of(MessageType.DISCONNECT, "HOST", new StatusPayload("DISCONNECT", reason)));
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
        Socket s = this.clientSocket;
        return !closed.get() && s != null && s.isConnected() && !s.isClosed();
    }

    public boolean isListening() {
        ServerSocket ss = this.serverSocket;
        return !closed.get() && ss != null && !ss.isClosed();
    }

    public int getPort() {
        return port;
    }

    private void cleanupResources() {
        synchronized (writeLock) {
            closeQuietly(writer);
            writer = null;
        }
        closeQuietly(reader);
        reader = null;
        closeQuietly(clientSocket);
        clientSocket = null;
        closeQuietly(serverSocket);
        serverSocket = null;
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
