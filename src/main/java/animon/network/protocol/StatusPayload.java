package animon.network.protocol;

/** Payload untuk pesan {@link MessageType#ERROR} dan {@link MessageType#DISCONNECT}. */
public final class StatusPayload {

    private String code;
    private String message;

    public StatusPayload() {
    }

    public StatusPayload(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode()    { return code; }
    public String getMessage() { return message; }
}
