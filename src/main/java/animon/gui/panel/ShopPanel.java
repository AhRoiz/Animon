package animon.gui.panel;

import animon.gui.komponen.PixelButton;
import animon.gui.komponen.UIKit;
import animon.gui.tema.Tema;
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
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;

/**
 * Layar Toko Item (Wireframe L.6) berbasis {@link BattleStateSnapshot}.
 * Mendukung mode offline hotseat maupun LAN (mengunci tombol saat lawan sedang berbelanja).
 */
public final class ShopPanel extends JPanel {

    public interface ShopHandler {
        void onBuy(int stockIndex);
        void onSell(int inventorySlot);
        void onDone();
    }

    private final JLabel lblHeader;
    private final JLabel lblGoldDanTas;
    private final JLabel lblDetail;
    private final JLabel lblPesan;
    private final DefaultListModel<ItemSnapshot> modelBeli = new DefaultListModel<>();
    private final DefaultListModel<ItemSnapshot> modelJual = new DefaultListModel<>();
    private final JList<ItemSnapshot> listBeli;
    private final JList<ItemSnapshot> listJual;
    private final CardLayout cardJual = new CardLayout();
    private final JPanel wadahJual;
    private final PixelButton btnBeli;
    private final PixelButton btnJual;
    private final PixelButton btnKeluar;

    private ShopHandler handler;
    private boolean giliranSaya;
    private boolean multiplayer;
    private boolean inputTerkunci;

    public ShopPanel() {
        super(new BorderLayout(0, 12));
        setBackground(Tema.TERANG);
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JPanel atas = UIKit.kotak(new BorderLayout(12, 6));
        lblHeader = UIKit.labelJudulInvers("TOKO ANIMON");
        lblGoldDanTas = UIKit.judul("GOLD: 0G  |  INVENTORY: 0/6", 12f);
        atas.add(lblHeader, BorderLayout.NORTH);
        atas.add(lblGoldDanTas, BorderLayout.CENTER);
        add(atas, BorderLayout.NORTH);

        JPanel tengah = UIKit.panel(new GridLayout(1, 2, 16, 0));

        listBeli = UIKit.list(it -> new String[] {
                it.getName(),
                "[" + it.getJenisLabel() + " · " + it.getRarityLabel() + "] " + it.getSummary(),
                it.getBuyPrice() + "G"
        });
        listBeli.setModel(modelBeli);
        listBeli.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listBeli.getAccessibleContext().setAccessibleName("Daftar beli stok toko");
        listBeli.addListSelectionListener(e -> perbaruiDetail(listBeli.getSelectedValue(), true));

        JScrollPane spBeli = UIKit.scroll(listBeli);
        spBeli.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));
        tengah.add(UIKit.kotakBerjudul("DAFTAR BELI (STOK TOKO)", spBeli));

        listJual = UIKit.list(it -> new String[] {
                it.getName(),
                "[" + it.getJenisLabel() + "] " + it.getSummary(),
                "+" + it.getSellPrice() + "G"
        });
        listJual.setModel(modelJual);
        listJual.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listJual.getAccessibleContext().setAccessibleName("Daftar jual inventory");
        listJual.addListSelectionListener(e -> perbaruiDetail(listJual.getSelectedValue(), false));

        JScrollPane spJual = UIKit.scroll(listJual);
        spJual.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));

        JLabel kosongJual = UIKit.label(
                "<html><center>Inventory kosong (0/6).<br>Pilih item di Stok Toko lalu klik BELI.</center></html>",
                21f);
        kosongJual.setHorizontalAlignment(SwingConstants.CENTER);
        kosongJual.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));

        wadahJual = UIKit.panel(cardJual);
        wadahJual.add(kosongJual, "KOSONG");
        wadahJual.add(spJual, "ISI");
        tengah.add(UIKit.kotakBerjudul("DAFTAR JUAL (INVENTORY - HARGA 50%)", wadahJual));

        add(tengah, BorderLayout.CENTER);

        JPanel bawah = UIKit.kotak(new BorderLayout(12, 8));
        JPanel infoPanel = UIKit.panel(new GridLayout(2, 1, 0, 2));
        lblDetail = UIKit.label("Pilih item pada salah satu daftar untuk melihat keterangan lengkap.", 21f);
        lblPesan = UIKit.judul("", 10f);
        infoPanel.add(lblDetail);
        infoPanel.add(lblPesan);
        bawah.add(infoPanel, BorderLayout.CENTER);

        JPanel tombolPanel = UIKit.panel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnBeli = new PixelButton("BELI", null, 12f);
        btnBeli.setMnemonic(KeyEvent.VK_B);
        btnBeli.addActionListener(e -> aksiBeli());

        btnJual = new PixelButton("JUAL", null, 12f);
        btnJual.setMnemonic(KeyEvent.VK_J);
        btnJual.addActionListener(e -> aksiJual());

        btnKeluar = new PixelButton("KELUAR", null, 12f);
        btnKeluar.setMnemonic(KeyEvent.VK_K);
        btnKeluar.addActionListener(e -> aksiKeluar());

        tombolPanel.add(btnBeli);
        tombolPanel.add(btnJual);
        tombolPanel.add(btnKeluar);
        bawah.add(tombolPanel, BorderLayout.EAST);

        add(bawah, BorderLayout.SOUTH);
    }

    public void segarkan(BattleStateSnapshot snapshot, PlayerId viewerPlayerId,
                         boolean multiplayer, ShopHandler handler) {
        this.handler = handler;
        this.multiplayer = multiplayer;
        this.inputTerkunci = false;
        this.giliranSaya = snapshot.getActiveTurnPlayerId() == viewerPlayerId;

        TrainerSnapshot saya = snapshot.getTrainer(viewerPlayerId);
        TrainerSnapshot aktif = snapshot.getTrainer(snapshot.getActiveTurnPlayerId());

        lblHeader.setText(giliranSaya
                ? ("TOKO ANIMON  -  " + saya.getName().toUpperCase())
                : ("TOKO ANIMON  -  MENUNGGU " + aktif.getName().toUpperCase() + " BERBELANJA..."));
        lblGoldDanTas.setText("TRAINER: " + saya.getName()
                + "   |   GOLD: " + saya.getGold() + "G"
                + "   |   TAS: " + saya.getInventory().size() + "/" + Trainer.MAKS_INVENTORY);

        int idxBeliLama = listBeli.getSelectedIndex();
        modelBeli.clear();
        for (ItemSnapshot it : snapshot.getShopStock()) modelBeli.addElement(it);
        if (!modelBeli.isEmpty()) {
            listBeli.setSelectedIndex(Math.max(0, Math.min(idxBeliLama < 0 ? 0 : idxBeliLama, modelBeli.size() - 1)));
        }

        int idxJualLama = listJual.getSelectedIndex();
        modelJual.clear();
        for (ItemSnapshot it : saya.getInventory()) modelJual.addElement(it);
        boolean kosong = modelJual.isEmpty();
        cardJual.show(wadahJual, kosong ? "KOSONG" : "ISI");
        if (!kosong) {
            listJual.setSelectedIndex(Math.max(0, Math.min(idxJualLama < 0 ? 0 : idxJualLama, modelJual.size() - 1)));
        }

        if (!giliranSaya) {
            lblPesan.setText("Menunggu " + aktif.getName() + " selesai berbelanja di Fase Toko...");
            setTombolAktif(false, false, false);
        } else {
            lblPesan.setText(snapshot.getShopMessage() == null ? "" : snapshot.getShopMessage());
            setTombolAktif(!modelBeli.isEmpty(), !kosong, true);
            SwingUtilities.invokeLater(listBeli::requestFocusInWindow);
        }
    }

    public void setPesan(String pesan) {
        lblPesan.setText(pesan == null ? "" : pesan);
        inputTerkunci = false;
        if (giliranSaya) {
            setTombolAktif(!modelBeli.isEmpty(), !modelJual.isEmpty(), true);
        }
    }

    private void setTombolAktif(boolean beli, boolean jual, boolean keluar) {
        btnBeli.setEnabled(beli);
        btnJual.setEnabled(jual);
        btnKeluar.setEnabled(keluar);
    }

    private void perbaruiDetail(ItemSnapshot item, boolean modeBeli) {
        if (item == null) return;
        String harga = modeBeli ? ("Harga beli " + item.getBuyPrice() + "G")
                : ("Harga jual +" + item.getSellPrice() + "G");
        lblDetail.setText(item.getName() + " (" + harga + "): " + item.getDescription());
    }

    private void aksiBeli() {
        if (!giliranSaya || inputTerkunci || handler == null) return;
        int idx = listBeli.getSelectedIndex();
        if (idx < 0) {
            lblPesan.setText("Pilih item pada Daftar Beli terlebih dahulu.");
            return;
        }
        kunciJikaLan();
        handler.onBuy(idx);
    }

    private void aksiJual() {
        if (!giliranSaya || inputTerkunci || handler == null) return;
        int slot = listJual.getSelectedIndex();
        if (slot < 0) {
            lblPesan.setText("Pilih item pada Daftar Jual terlebih dahulu.");
            return;
        }
        kunciJikaLan();
        handler.onSell(slot);
    }

    private void aksiKeluar() {
        if (!giliranSaya || inputTerkunci || handler == null) return;
        kunciJikaLan();
        handler.onDone();
    }

    private void kunciJikaLan() {
        if (multiplayer) {
            inputTerkunci = true;
            setTombolAktif(false, false, false);
            lblPesan.setText("Mengirim transaksi ke Host...");
        }
    }
}
