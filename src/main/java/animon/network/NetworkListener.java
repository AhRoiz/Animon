package animon.network;

import animon.network.protocol.NetworkMessage;

/**
 * Callback kejadian jaringan TCP dari {@link HostServer} atau {@link GameClient}.
 * Semua callback dipanggil dari background thread I/O; UI wajib membungkus update
 * ke UI Thread (mis. {@code SwingUtilities.invokeLater}).
 */
public interface NetworkListener {

    void onConnected(String remoteAddress);

    void onMessageReceived(NetworkMessage message);

    void onDisconnected(String reason);

    void onError(String message, Throwable cause);
}
