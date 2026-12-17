package animon.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Penentu lokasi direktori penyimpanan eksternal yang selalu dapat ditulis,
 * baik saat dijalankan dari IDE maupun dari dalam executable Fat JAR.
 */
public final class AppPaths {

    public static final String NAMA_FOLDER = ".animon";

    private AppPaths() {
    }

    /**
     * Mengembalikan direktori data pengguna ({@code ~/.animon}, atau override via
     * system property {@code -Danimon.home}) dan membuatnya otomatis bila belum ada.
     */
    public static Path folderPenyimpanan() throws IOException {
        String override = System.getProperty("animon.home");
        Path dir = (override != null && !override.isBlank())
                ? Path.of(override.trim())
                : Path.of(System.getProperty("user.home"), NAMA_FOLDER);
        Files.createDirectories(dir);
        return dir;
    }
}
