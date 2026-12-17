package animon.network;

import animon.network.protocol.NetworkMessage;

import java.io.IOException;

/**
 * Fasade siklus hidup jaringan TCP agar hanya ada satu endpoint aktif ({@link HostServer}
 * atau {@link GameClient}) pada satu waktu dan pembersihan resource selalu menyeluruh.
 */
public final class NetworkManager {

    private volatile NetworkEndpoint activeEndpoint;

    public synchronized HostServer startHost(int port, NetworkListener listener) throws IOException {
        shutdown();
        HostServer server = new HostServer(port, listener);
        server.start();
        this.activeEndpoint = server;
        return server;
    }

    public synchronized GameClient connectClient(String hostIp, int port, NetworkListener listener) {
        shutdown();
        GameClient client = new GameClient(listener);
        this.activeEndpoint = client;
        client.connect(hostIp, port);
        return client;
    }

    public boolean send(NetworkMessage message) {
        NetworkEndpoint ep = this.activeEndpoint;
        return ep != null && ep.send(message);
    }

    public boolean isConnected() {
        NetworkEndpoint ep = this.activeEndpoint;
        return ep != null && ep.isConnected();
    }

    public synchronized void shutdown() {
        NetworkEndpoint ep = this.activeEndpoint;
        this.activeEndpoint = null;
        if (ep != null) {
            ep.disconnect();
        }
    }

    public synchronized void shutdownGracefully(String reason) {
        NetworkEndpoint ep = this.activeEndpoint;
        this.activeEndpoint = null;
        if (ep instanceof HostServer hs) {
            hs.sendDisconnectAndClose(reason);
        } else if (ep instanceof GameClient gc) {
            gc.sendDisconnectAndClose(reason);
        } else if (ep != null) {
            ep.disconnect();
        }
    }
}
