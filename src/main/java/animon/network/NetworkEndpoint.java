package animon.network;

import animon.network.protocol.NetworkMessage;

/** Kontrak bersama untuk endpoint TCP ({@link HostServer} dan {@link GameClient}). */
public interface NetworkEndpoint {

    boolean send(NetworkMessage message);

    void disconnect();

    boolean isConnected();
}
