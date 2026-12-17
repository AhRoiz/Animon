package animon.network.protocol;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

import java.util.Objects;

/**
 * Amplop pesan seragam untuk transfer NDJSON (1 objek JSON utuh per baris, UTF-8).
 * Tidak memakai pretty-printing agar framing per baris ({@code readLine()}) selalu aman.
 */
public final class NetworkMessage {

    private static final Gson GSON = new GsonBuilder().create();

    private MessageType type;
    private String senderId;
    private long timestamp;
    private JsonElement payload;

    public NetworkMessage() {
    }

    public NetworkMessage(MessageType type, String senderId, long timestamp, JsonElement payload) {
        this.type = Objects.requireNonNull(type, "type");
        this.senderId = senderId == null ? "" : senderId;
        this.timestamp = timestamp;
        this.payload = payload;
    }

    public static NetworkMessage of(MessageType type, String senderId, Object payloadObj) {
        JsonElement elem = payloadObj == null ? null : GSON.toJsonTree(payloadObj);
        return new NetworkMessage(type, senderId, System.currentTimeMillis(), elem);
    }

    /** Serialisasi ke satu baris JSON tanpa karakter newline. */
    public String toNdjson() {
        return GSON.toJson(this);
    }

    /** Deserialisasi satu baris NDJSON menjadi {@link NetworkMessage}. */
    public static NetworkMessage fromNdjson(String line) {
        if (line == null || line.isBlank()) {
            throw new JsonParseException("Baris NDJSON kosong");
        }
        NetworkMessage msg = GSON.fromJson(line, NetworkMessage.class);
        if (msg == null || msg.type == null) {
            throw new JsonParseException("Field 'type' pada NetworkMessage tidak ditemukan");
        }
        return msg;
    }

    public <T> T payloadAs(Class<T> clazz) {
        if (payload == null || payload.isJsonNull()) return null;
        return GSON.fromJson(payload, clazz);
    }

    public MessageType getType()      { return type; }
    public String getSenderId()       { return senderId; }
    public long getTimestamp()        { return timestamp; }
    public JsonElement getPayload()   { return payload; }
}
