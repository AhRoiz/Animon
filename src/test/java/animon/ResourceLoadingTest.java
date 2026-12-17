package animon;

import animon.data.GameSeeder;
import animon.gui.GameManager;
import animon.gui.MainFrame;
import animon.gui.tema.SpriteLoader;
import animon.gui.tema.Tema;
import animon.model.Hewan;
import animon.util.AppPaths;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceLoadingTest {

    @Test
    void loadsCatalogFromClasspath() throws Exception {
        GameSeeder seeder = GameSeeder.dariClasspath();
        List<Hewan> semua = seeder.buatSemuaHewan();
        assertEquals(13, semua.size(), "Harus memuat 13 Animon dari classpath");
        assertFalse(seeder.getSemuaItem().isEmpty(), "Katalog item tidak boleh kosong");
    }

    @Test
    void loadsAllSpritesFromClasspathWithoutFallback() throws Exception {
        GameSeeder seeder = GameSeeder.dariClasspath();
        for (Hewan h : seeder.buatSemuaHewan()) {
            assertTrue(SpriteLoader.adaResource(h.getNama(), true),
                    "Sprite depan harus ada di classpath untuk " + h.getNama());
            assertTrue(SpriteLoader.adaResource(h.getNama(), false),
                    "Sprite belakang harus ada di classpath untuk " + h.getNama());

            ImageIcon depan = SpriteLoader.depan(h, 64);
            ImageIcon belakang = SpriteLoader.belakang(h, 64);
            assertNotNull(depan);
            assertNotNull(belakang);
            assertEquals(64, depan.getIconWidth());
            assertEquals(64, belakang.getIconHeight());
        }
    }

    @Test
    void loadsPixelFontsFromClasspath() {
        Tema.pasang();
        assertTrue(Tema.isFontPixelTersedia(), "Font TTF pixel harus termuat dari classpath");
    }

    @Test
    void createsWritableStorageDirectory(@TempDir Path tempDir) throws Exception {
        String prev = System.getProperty("animon.home");
        Path custom = tempDir.resolve(".animon-test");
        try {
            System.setProperty("animon.home", custom.toString());
            Path resolved = AppPaths.folderPenyimpanan();
            assertEquals(custom, resolved);
            assertTrue(Files.isDirectory(resolved));
            Path probe = resolved.resolve("probe.txt");
            Files.writeString(probe, "ok");
            assertEquals("ok", Files.readString(probe));
        } finally {
            if (prev == null) System.clearProperty("animon.home");
            else System.setProperty("animon.home", prev);
        }
    }

    @Test
    void bootsOfflineGuiAndStartsBattleCleanly(@TempDir Path tempDir) throws Exception {
        if (GraphicsEnvironment.isHeadless()) return;
        GameSeeder seeder = GameSeeder.dariClasspath();
        SwingUtilities.invokeAndWait(() -> {
            Tema.pasang();
            Tema.setAnimasiAktif(false);
            GameManager gm = new GameManager(seeder, tempDir);
            MainFrame mf = new MainFrame(gm);
            gm.pasangFrame(mf);
            try {
                gm.prosesAksi("NEW_GAME");
                List<List<Hewan>> tim = gm.buatPasanganTimAcak(2);
                gm.mulaiDraftAwal("Trainer A", "Trainer B", tim.get(0), 0, tim.get(1), 0);
                assertEquals(13, gm.getJumlahKatalogHewan());
                assertFalse(gm.getJumlahKatalogItem() == 0);
            } finally {
                mf.dispose();
            }
        });
    }
}
