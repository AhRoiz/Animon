package animon.gui.tema;

import animon.model.Hewan;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Pemuat sprite hewan 64x64 dari classpath ({@code /animon/assets/}) dengan penskalaan nearest-neighbor.
 * Aman dijalankan dari dalam executable Fat JAR tanpa akses filesystem lokal.
 */
public final class SpriteLoader {

    public static final int UKURAN_ASLI = 64;
    public static final String RESOURCE_PREFIX = "/animon/assets/";

    /** Pemetaan eksplisit nama camelCase ke nama dasar berkas sprite di classpath. */
    private static final Map<String, String> ALIAS = Map.of(
            "lumbaLumbaPelangi", "lumbaPelangi",
            "nagaGletser", "nagaEs"
    );

    private static final Map<String, BufferedImage> CACHE_ASLI = new HashMap<>();
    private static final Map<String, ImageIcon> CACHE_ICON = new HashMap<>();

    private static boolean modeGameBoy;

    private SpriteLoader() {
    }

    /** Sprite depan (dipakai untuk hewan musuh di arena atas dan kartu pilihan). */
    public static ImageIcon depan(Hewan h, int ukuran) {
        return icon(h.getNama(), true, ukuran);
    }

    /** Sprite belakang (dipakai untuk hewan aktif pemain di arena bawah). */
    public static ImageIcon belakang(Hewan h, int ukuran) {
        return icon(h.getNama(), false, ukuran);
    }

    /** Sprite berdasarkan nama hewan (dipakai layar replay yang hanya menyimpan nama). */
    public static ImageIcon icon(String namaHewan, boolean depan, int ukuran) {
        String kunci = namaHewan + "|" + depan + "|" + ukuran + "|" + modeGameBoy;
        ImageIcon ic = CACHE_ICON.get(kunci);
        if (ic == null) {
            BufferedImage img = gambar(namaHewan, depan);
            if (modeGameBoy) img = filterGameBoy(img);
            // Nearest-neighbor: piksel diduplikasi, bukan diinterpolasi (tidak blur).
            Image skala = img.getScaledInstance(ukuran, ukuran, Image.SCALE_REPLICATE);
            ic = new ImageIcon(skala);
            CACHE_ICON.put(kunci, ic);
        }
        return ic;
    }

    /** Memeriksa apakah resource sprite tersedia di classpath untuk nama dan arah tertentu. */
    public static boolean adaResource(String namaHewan, boolean depan) {
        String path = pathResource(namaHewan, depan);
        return SpriteLoader.class.getResource(path) != null;
    }

    /** Mode warna sprite: false = warna asli aset, true = dipetakan ke 4 warna hijau Game Boy. */
    public static void setModeGameBoy(boolean gb) {
        if (modeGameBoy != gb) {
            modeGameBoy = gb;
            CACHE_ICON.clear();
        }
    }

    public static boolean isModeGameBoy() {
        return modeGameBoy;
    }

    /** Ubah nama hewan menjadi camelCase, mis. "Lumba-lumba Pelangi" -> "lumbaLumbaPelangi". */
    public static String camelCase(String nama) {
        String[] kata = nama.trim().split("[^A-Za-z0-9]+");
        StringBuilder sb = new StringBuilder();
        for (String k : kata) {
            if (k.isEmpty()) continue;
            String kecil = k.toLowerCase(Locale.ROOT);
            if (sb.length() == 0) sb.append(kecil);
            else sb.append(Character.toUpperCase(kecil.charAt(0))).append(kecil.substring(1));
        }
        return sb.toString();
    }

    private static String pathResource(String namaHewan, boolean depan) {
        String camel = camelCase(namaHewan);
        String dasar = ALIAS.getOrDefault(camel, camel);
        return RESOURCE_PREFIX + dasar + (depan ? "_depan.png" : "_belakang.png");
    }

    private static BufferedImage gambar(String namaHewan, boolean depan) {
        String kunci = namaHewan + "|" + depan;
        BufferedImage img = CACHE_ASLI.get(kunci);
        if (img == null) {
            img = bacaClasspath(pathResource(namaHewan, depan));
            if (img == null) img = spriteCadangan(depan);
            CACHE_ASLI.put(kunci, img);
        }
        return img;
    }

    private static BufferedImage bacaClasspath(String resourcePath) {
        try (InputStream in = SpriteLoader.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                System.err.println("[SpriteLoader] Resource sprite tidak ditemukan: " + resourcePath);
                return null;
            }
            BufferedImage img = ImageIO.read(in);
            if (img == null) {
                System.err.println("[SpriteLoader] Gagal mendekode gambar sprite: " + resourcePath);
            }
            return img;
        } catch (IOException e) {
            System.err.println("[SpriteLoader] Error membaca sprite " + resourcePath + ": " + e.getMessage());
            return null;
        }
    }

    /** Sprite "?" 64x64 cadangan bila berkas di classpath tidak ditemukan. */
    private static BufferedImage spriteCadangan(boolean depan) {
        BufferedImage img = new BufferedImage(UKURAN_ASLI, UKURAN_ASLI, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Tema.TUA);
        g.fillOval(12, 14, 40, 40);
        g.setColor(Tema.GELAP);
        g.fillRect(26, 22, 12, 4);
        g.fillRect(34, 26, 4, 8);
        g.fillRect(28, 34, 8, 4);
        g.fillRect(28, 38, 4, 4);
        g.fillRect(28, 44, 4, 4);
        if (!depan) {
            g.setColor(Tema.MUDA);
            g.fillRect(16, 50, 32, 4);
        }
        g.dispose();
        return img;
    }

    /** Memetakan tiap piksel ke salah satu dari 4 warna hijau berdasarkan luminansi (alpha dipertahankan). */
    private static BufferedImage filterGameBoy(BufferedImage src) {
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int argb = src.getRGB(x, y);
                int a = (argb >>> 24) & 0xff;
                if (a < 40) continue;
                int r = (argb >> 16) & 0xff;
                int gr = (argb >> 8) & 0xff;
                int b = argb & 0xff;
                double lum = 0.299 * r + 0.587 * gr + 0.114 * b;
                int idx = lum < 60 ? 0 : lum < 125 ? 1 : lum < 190 ? 2 : 3;
                // Warna paling terang = latar, jadi gunakan maksimal indeks 2 agar sprite tetap terlihat.
                idx = Math.min(idx, 2);
                out.setRGB(x, y, (0xff << 24) | (Tema.PALET[idx].getRGB() & 0xffffff));
            }
        }
        return out;
    }
}
