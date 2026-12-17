package animon.gui.panel;

import animon.gui.komponen.PixelButton;
import animon.gui.komponen.UIKit;
import animon.gui.tema.SpriteLoader;
import animon.gui.tema.Tema;
import animon.model.BattleStateSnapshot;
import animon.model.BattleStateSnapshot.CreatureSnapshot;
import animon.model.BattleStateSnapshot.TrainerSnapshot;
import animon.model.PlayerId;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.util.function.IntConsumer;

/**
 * Layar pemilihan Animon pembuka pada fase {@code SETUP_OPENER} di mode LAN Multiplayer.
 * Menampilkan seluruh tim milik pemain lokal beserta sprite 64x64, lalu mengunci tombol
 * ketika giliran memilih pembuka sedang berada di lawan.
 */
public final class LanOpenerPanel extends JPanel {

    private final JLabel lblHeader;
    private final JLabel lblInstruksi;
    private final JLabel lblInfoLawan;
    private final DefaultListModel<CreatureSnapshot> modelTim = new DefaultListModel<>();
    private final JList<CreatureSnapshot> listTim;
    private final JLabel lblPesan;
    private final PixelButton btnKonfirmasi;

    private IntConsumer onConfirm;
    private boolean giliranSaya;
    private boolean terkunci;

    public LanOpenerPanel() {
        super(new BorderLayout(0, 12));
        setBackground(Tema.TERANG);
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JPanel atas = UIKit.kotak(new BorderLayout(0, 6));
        lblHeader = UIKit.labelJudulInvers("PERSIAPAN LAN - PILIH ANIMON PEMBUKA");
        lblInstruksi = UIKit.label("", 22f);
        lblInfoLawan = UIKit.label("", 20f);
        atas.add(lblHeader, BorderLayout.NORTH);
        atas.add(lblInstruksi, BorderLayout.CENTER);
        atas.add(lblInfoLawan, BorderLayout.SOUTH);
        add(atas, BorderLayout.NORTH);

        listTim = new JList<>(modelTim);
        listTim.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listTim.setBackground(Tema.TERANG);
        listTim.setForeground(Tema.GELAP);
        listTim.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        listTim.getAccessibleContext().setAccessibleName("Daftar tim Animon milikmu");
        listTim.setCellRenderer(buatRenderer());

        JScrollPane sp = UIKit.scroll(listTim);
        sp.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 2));
        add(UIKit.kotakBerjudul("TIM ANIMON MILIKMU (KLIK BARIS UNTUK PEMBUKA)", sp), BorderLayout.CENTER);

        JPanel bawah = UIKit.panel(new BorderLayout(12, 0));
        lblPesan = UIKit.label("", 21f);
        bawah.add(lblPesan, BorderLayout.CENTER);

        JPanel tombolPanel = UIKit.panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnKonfirmasi = new PixelButton("KONFIRMASI PEMBUKA", "Lanjut ke Draft Item Awal", 12f);
        btnKonfirmasi.setMnemonic(KeyEvent.VK_K);
        btnKonfirmasi.addActionListener(e -> konfirmasi());
        tombolPanel.add(btnKonfirmasi);
        bawah.add(tombolPanel, BorderLayout.EAST);
        add(bawah, BorderLayout.SOUTH);
    }

    private ListCellRenderer<CreatureSnapshot> buatRenderer() {
        return (list, h, index, selected, focus) -> {
            JPanel p = new JPanel(new BorderLayout(12, 2));
            Color bg = selected ? Tema.GELAP : (index % 2 == 0 ? Tema.TERANG : new Color(0x94b40f));
            Color fg = selected ? Tema.TERANG : Tema.GELAP;
            Color subFg = selected ? Tema.MUDA : Tema.GELAP;
            p.setBackground(bg);
            p.setBorder(BorderFactory.createCompoundBorder(
                    focus ? BorderFactory.createLineBorder(selected ? Tema.MUDA : Tema.GELAP, 2)
                          : BorderFactory.createMatteBorder(0, 0, 2, 0, Tema.MUDA),
                    BorderFactory.createEmptyBorder(8, 10, 8, 10)));

            JLabel sprite = new JLabel(SpriteLoader.icon(h.getName(), true, 56));
            sprite.getAccessibleContext().setAccessibleName("Sprite " + h.getName());
            p.add(sprite, BorderLayout.WEST);

            JPanel teks = UIKit.panel(new GridLayout(3, 1, 0, 2));
            JLabel baris1 = new JLabel((index + 1) + ". " + h.getName() + " Lv" + h.getLevel()
                    + (selected ? "  [DIPILIH]" : ""));
            baris1.setFont(Tema.judul(10f));
            baris1.setForeground(fg);

            JLabel baris2 = new JLabel(String.format("[%s] %s/%s  |  HP %d  MP %d  ATK %d  DEF %d  SPD %d",
                    h.getRoleLabel(), h.getTipeLabel(), h.getElemenLabel(),
                    h.getMaxHp(), h.getMaxMana(), h.getAttack(), h.getDefense(), h.getSpeed()));
            baris2.setFont(Tema.teks(20f));
            baris2.setForeground(subFg);

            JLabel baris3 = new JLabel("Skill: " + h.getSkill().getName()
                    + " (" + h.getSkill().getManaCost() + " MP) - " + h.getSkill().getSummary());
            baris3.setFont(Tema.teks(19f));
            baris3.setForeground(subFg);

            teks.add(baris1);
            teks.add(baris2);
            teks.add(baris3);
            p.add(teks, BorderLayout.CENTER);
            return (Component) p;
        };
    }

    public void segarkan(BattleStateSnapshot snapshot, PlayerId viewerPlayerId, IntConsumer onConfirm) {
        this.onConfirm = onConfirm;
        this.terkunci = false;
        this.giliranSaya = snapshot.getActiveTurnPlayerId() == viewerPlayerId;

        TrainerSnapshot saya = snapshot.getTrainer(viewerPlayerId);
        TrainerSnapshot lawan = snapshot.getOpponentOf(viewerPlayerId);
        TrainerSnapshot aktif = snapshot.getTrainer(snapshot.getActiveTurnPlayerId());

        lblHeader.setText("PERSIAPAN LAN  -  " + saya.getName().toUpperCase()
                + " VS " + lawan.getName().toUpperCase());
        lblInfoLawan.setText("Tim lawan (" + lawan.getName() + "): " + lawan.getTeam().size() + " Animon siap bertarung.");

        int prevIdx = listTim.getSelectedIndex();
        modelTim.clear();
        for (CreatureSnapshot c : saya.getTeam()) modelTim.addElement(c);
        if (!modelTim.isEmpty()) {
            int idx = (prevIdx >= 0 && prevIdx < modelTim.size()) ? prevIdx : saya.getActiveCreatureIndex();
            listTim.setSelectedIndex(Math.max(0, Math.min(idx, modelTim.size() - 1)));
        }

        if (giliranSaya) {
            lblInstruksi.setText("Giliranmu! Pilih Animon pembuka dari daftar di bawah lalu klik KONFIRMASI.");
            lblPesan.setText("Animon dengan Speed tertinggi di ronde 1 akan jalan lebih dulu.");
            btnKonfirmasi.setEnabled(true);
            btnKonfirmasi.setText("KONFIRMASI PEMBUKA");
            btnKonfirmasi.setSubTeks("Kunci pilihan & lanjut");
            SwingUtilities.invokeLater(listTim::requestFocusInWindow);
        } else {
            lblInstruksi.setText("Menunggu " + aktif.getName() + " memilih Animon pembuka...");
            lblPesan.setText("Kamu sudah bisa meninjau tim milikmu sambil menunggu lawan.");
            btnKonfirmasi.setEnabled(false);
            btnKonfirmasi.setText("MENUNGGU LAWAN...");
            btnKonfirmasi.setSubTeks("Giliran " + aktif.getName());
        }
    }

    public void setPesan(String pesan) {
        lblPesan.setText(pesan == null ? "" : pesan);
        terkunci = false;
        if (giliranSaya) btnKonfirmasi.setEnabled(true);
    }

    private void konfirmasi() {
        if (!giliranSaya || terkunci || onConfirm == null) return;
        int idx = listTim.getSelectedIndex();
        if (idx < 0) {
            lblPesan.setText("Pilih salah satu Animon terlebih dahulu.");
            return;
        }
        terkunci = true;
        btnKonfirmasi.setEnabled(false);
        lblPesan.setText("Mengirim pilihan pembuka ke Host...");
        onConfirm.accept(idx);
    }
}
