package animon.gui.panel;

import animon.gui.komponen.InventoryPenuhDialog;
import animon.gui.komponen.PixelCard;
import animon.gui.komponen.UIKit;
import animon.gui.tema.Tema;
import animon.kontrak.PenanganInventoryPenuh.Keputusan;
import animon.model.BattleStateSnapshot;
import animon.model.BattleStateSnapshot.ItemSnapshot;
import animon.model.BattleStateSnapshot.TrainerSnapshot;
import animon.model.PlayerId;
import animon.model.Trainer;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Layar Pilihan Item (Wireframe L.5) berbasis {@link BattleStateSnapshot}.
 * Dipakai untuk Draft Item Awal (4 opsi pilih 2) dan Kill Reward (4 opsi pilih 1),
 * baik di mode offline hotseat maupun LAN Multiplayer (dengan status tunggu saat giliran lawan).
 */
public final class DraftPanel extends JPanel {

    @FunctionalInterface
    public interface PickHandler {
        void onPick(int optionIndex, String fullInventoryDecision, int inventorySlot);
    }

    private static final String KARTU_OPSI = "OPSI";
    private static final String KARTU_TUNGGU = "TUNGGU";

    private final JLabel lblHeader;
    private final JLabel lblInstruksi;
    private final JLabel lblStatusInventory;
    private final JLabel lblPesan;
    private final JLabel lblTunggu;

    private final CardLayout cardKiri = new CardLayout();
    private final JPanel wadahKiri;
    private final JPanel gridKartu;

    private final CardLayout cardInventory = new CardLayout();
    private final JPanel wadahInventory;
    private final DefaultListModel<ItemSnapshot> modelInventory = new DefaultListModel<>();

    private final List<PixelCard> daftarKartu = new ArrayList<>();
    private boolean inputTerkunci;

    public DraftPanel() {
        super(new BorderLayout(16, 12));
        setBackground(Tema.TERANG);
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JPanel atas = UIKit.kotak(new BorderLayout(12, 6));
        lblHeader = UIKit.labelJudulInvers("DRAFT ITEM");
        lblInstruksi = UIKit.label("", 23f);
        atas.add(lblHeader, BorderLayout.NORTH);
        atas.add(lblInstruksi, BorderLayout.CENTER);
        add(atas, BorderLayout.NORTH);

        JPanel tengah = UIKit.panel(new BorderLayout(16, 0));

        wadahKiri = UIKit.panel(cardKiri);
        gridKartu = UIKit.panel(new GridLayout(2, 2, 14, 14));
        wadahKiri.add(gridKartu, KARTU_OPSI);

        lblTunggu = UIKit.label("", 24f);
        lblTunggu.setHorizontalAlignment(SwingConstants.CENTER);
        lblTunggu.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));
        wadahKiri.add(lblTunggu, KARTU_TUNGGU);

        JPanel kiriBox = UIKit.kotakBerjudul("PILIH OPSI ITEM GACHA", wadahKiri);
        tengah.add(kiriBox, BorderLayout.CENTER);

        JPanel kananIsi = UIKit.panel(new BorderLayout(0, 8));
        lblStatusInventory = UIKit.judul("TAS 0/6  |  GOLD 0G", 10f);
        kananIsi.add(lblStatusInventory, BorderLayout.NORTH);

        wadahInventory = UIKit.panel(cardInventory);
        JList<ItemSnapshot> listInv = UIKit.list(it -> new String[] {
                it.getName(),
                it.getJenisLabel() + " (" + it.getRarityLabel() + ") - " + it.getSummary(),
                "Jual " + it.getSellPrice() + "G"
        });
        listInv.setModel(modelInventory);
        listInv.getAccessibleContext().setAccessibleName("Isi tas Trainer aktif");
        JScrollPane spInv = UIKit.scroll(listInv);
        spInv.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));

        JLabel kosong = UIKit.label(
                "<html><center>Tas masih kosong (0/6).<br>Klik salah satu kartu item di kiri saat giliranmu.</center></html>",
                21f);
        kosong.setHorizontalAlignment(SwingConstants.CENTER);
        kosong.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));

        wadahInventory.add(kosong, "KOSONG");
        wadahInventory.add(spInv, "ISI");
        kananIsi.add(wadahInventory, BorderLayout.CENTER);

        JPanel kananBox = UIKit.kotakBerjudul("TAS TRAINER", kananIsi);
        kananBox.setPreferredSize(new Dimension(350, 380));
        tengah.add(kananBox, BorderLayout.EAST);

        add(tengah, BorderLayout.CENTER);

        lblPesan = UIKit.label("", 22f);
        add(lblPesan, BorderLayout.SOUTH);
    }

    public void segarkan(BattleStateSnapshot snapshot, PlayerId viewerPlayerId,
                         boolean multiplayer, PickHandler handler) {
        this.inputTerkunci = false;
        TrainerSnapshot saya = snapshot.getTrainer(viewerPlayerId);
        TrainerSnapshot aktif = snapshot.getTrainer(snapshot.getActiveTurnPlayerId());
        boolean giliranSaya = snapshot.getActiveTurnPlayerId() == viewerPlayerId;
        String judulMode = (snapshot.getDraftTitle() == null || snapshot.getDraftTitle().isBlank())
                ? "DRAFT ITEM" : snapshot.getDraftTitle().toUpperCase();

        lblHeader.setText(judulMode + "  -  " + aktif.getName().toUpperCase());
        lblStatusInventory.setText("TAS " + saya.getInventory().size() + "/" + Trainer.MAKS_INVENTORY
                + "  |  GOLD " + saya.getGold() + "G");

        modelInventory.clear();
        for (ItemSnapshot it : saya.getInventory()) {
            modelInventory.addElement(it);
        }
        cardInventory.show(wadahInventory, modelInventory.isEmpty() ? "KOSONG" : "ISI");

        if (!giliranSaya) {
            lblInstruksi.setText("Menunggu " + aktif.getName() + " memilih item ("
                    + snapshot.getRemainingDraftPicks() + " tersisa)...");
            lblTunggu.setText("<html><center><b>MENUNGGU LAWAN</b><br><br>"
                    + aktif.getName() + " sedang memilih item pada fase " + judulMode + ".<br>"
                    + "Layar akan lanjut otomatis setelah lawan selesai.</center></html>");
            lblPesan.setText(snapshot.getStatusMessage() == null ? "" : snapshot.getStatusMessage());
            cardKiri.show(wadahKiri, KARTU_TUNGGU);
            return;
        }

        lblInstruksi.setText("Pilih " + snapshot.getRemainingDraftPicks() + " item lagi dari opsi yang tersedia.");
        lblPesan.setText(snapshot.getStatusMessage() == null || snapshot.getStatusMessage().isBlank()
                ? "Klik kartu atau tekan Enter pada item yang ingin dibawa."
                : snapshot.getStatusMessage());

        gridKartu.removeAll();
        daftarKartu.clear();
        List<ItemSnapshot> opsi = snapshot.getDraftOptions();
        for (int i = 0; i < opsi.size(); i++) {
            final int idx = i;
            ItemSnapshot item = opsi.get(i);
            PixelCard kartu = new PixelCard((i + 1) + ". " + item.getName())
                    .badge(item.getRarityLabel().toUpperCase())
                    .baris("[" + item.getJenisLabel() + "] " + item.getSummary())
                    .baris(item.getDescription())
                    .baris("Nilai jual: +" + item.getSellPrice() + "G")
                    .ukuran(250, 165);
            kartu.aksi(() -> pilihItem(saya, idx, item, multiplayer, handler));
            daftarKartu.add(kartu);
            gridKartu.add(kartu);
        }
        cardKiri.show(wadahKiri, KARTU_OPSI);
        gridKartu.revalidate();
        gridKartu.repaint();

        SwingUtilities.invokeLater(() -> {
            if (!daftarKartu.isEmpty()) {
                daftarKartu.get(0).requestFocusInWindow();
            }
        });
    }

    public void setPesan(String pesan) {
        lblPesan.setText(pesan == null ? "" : pesan);
        inputTerkunci = false;
    }

    private void pilihItem(TrainerSnapshot saya, int idx, ItemSnapshot item,
                           boolean multiplayer, PickHandler handler) {
        if (inputTerkunci || handler == null) return;
        String decision = null;
        int slot = -1;
        if (saya.getInventory().size() >= Trainer.MAKS_INVENTORY) {
            Keputusan k = InventoryPenuhDialog.putuskanSnapshot(this, saya.getName(), saya.getInventory(), item);
            if (k.getAksi() == Keputusan.Aksi.JUAL) {
                decision = "SELL";
                slot = k.getSlot();
            } else if (k.getAksi() == Keputusan.Aksi.BUANG) {
                decision = "DISCARD";
                slot = k.getSlot();
            } else {
                decision = "REJECT";
            }
        }
        if (multiplayer) {
            inputTerkunci = true;
            for (PixelCard c : daftarKartu) c.nonaktif("MENGIRIM...");
            lblPesan.setText("Mengirim pilihan ke Host...");
        }
        handler.onPick(idx, decision, slot);
    }
}
