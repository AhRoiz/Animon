package animon.gui.panel;

import animon.gui.GameManager;
import animon.gui.komponen.PixelButton;
import animon.gui.komponen.UIKit;
import animon.gui.tema.Tema;
import animon.model.Trainer;
import animon.network.NetworkUtils;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Layar Lobby LAN Multiplayer (Host Game / Join Game) bergaya DMG-01.
 * Menampilkan IP LAN otomatis untuk Host, input IP + Port dengan validasi untuk Client,
 * status koneksi langsung, dan tombol Batal yang menutup socket secara bersih.
 */
public final class LanLobbyPanel extends JPanel {

    private static final Pattern HOST_VALID = Pattern.compile("^[A-Za-z0-9._-]+$");

    private final GameManager gameManager;

    private final JLabel lblIpLan;
    private final JTextField txtNamaHost;
    private final JComboBox<Integer> cmbUkuranTim;
    private final JTextField txtPortHost;
    private final PixelButton btnBukaHost;
    private final PixelButton btnBatalHost;
    private final PixelButton btnSegarkanIp;

    private final JTextField txtNamaClient;
    private final JTextField txtIpHost;
    private final JTextField txtPortClient;
    private final PixelButton btnHubungkan;
    private final PixelButton btnBatalJoin;

    private final JLabel lblStatus;
    private final PixelButton btnKembali;

    private boolean sibuk;

    public LanLobbyPanel(GameManager gameManager) {
        super(new BorderLayout(0, 14));
        this.gameManager = gameManager;
        setBackground(Tema.TERANG);
        setBorder(BorderFactory.createEmptyBorder(16, 22, 16, 22));

        JPanel atas = UIKit.kotak(new BorderLayout(0, 6));
        atas.add(UIKit.labelJudulInvers("MULTIPLAYER LAN (2 PERANGKAT - TCP)"), BorderLayout.NORTH);
        JLabel sub = UIKit.label(
                "Laptop 1 pilih HOST GAME lalu bagikan alamat IP LAN. Laptop 2 masukkan IP tersebut di JOIN GAME.",
                21f);
        atas.add(sub, BorderLayout.CENTER);
        add(atas, BorderLayout.NORTH);

        JPanel tengah = UIKit.panel(new GridLayout(1, 2, 16, 0));

        // ============================================================ Panel Kiri: HOST GAME
        JPanel hostForm = UIKit.panel(new GridBagLayout());
        GridBagConstraints gh = new GridBagConstraints();
        gh.insets = new Insets(6, 6, 6, 6);
        gh.fill = GridBagConstraints.HORIZONTAL;
        gh.anchor = GridBagConstraints.WEST;

        lblIpLan = UIKit.judul("IP LAN: -", 11f);
        lblIpLan.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Tema.GELAP, 2),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
        lblIpLan.setOpaque(true);
        lblIpLan.setBackground(Tema.MUDA);

        btnSegarkanIp = new PixelButton("CEK IP", null, 9f);
        btnSegarkanIp.setMargin(new Insets(6, 10, 6, 10));
        btnSegarkanIp.addActionListener(e -> segarkanIpLan());

        JPanel barisIp = UIKit.panel(new BorderLayout(8, 0));
        barisIp.add(lblIpLan, BorderLayout.CENTER);
        barisIp.add(btnSegarkanIp, BorderLayout.EAST);

        JLabel lNamaH = UIKit.judul("NAMA HOST:", 10f);
        txtNamaHost = UIKit.textField("Player 1");
        lNamaH.setLabelFor(txtNamaHost);

        JLabel lUkuran = UIKit.judul("UKURAN TIM:", 10f);
        cmbUkuranTim = new JComboBox<>();
        cmbUkuranTim.setFont(Tema.judul(11f));
        cmbUkuranTim.setBackground(Tema.TERANG);
        cmbUkuranTim.setForeground(Tema.GELAP);
        cmbUkuranTim.setPreferredSize(new Dimension(100, 42));
        cmbUkuranTim.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        cmbUkuranTim.setBorder(BorderFactory.createLineBorder(Tema.GELAP, 3));
        cmbUkuranTim.getAccessibleContext().setAccessibleName("Ukuran tim per pemain LAN");
        lUkuran.setLabelFor(cmbUkuranTim);

        JLabel lPortH = UIKit.judul("PORT TCP:", 10f);
        txtPortHost = UIKit.textField(String.valueOf(NetworkUtils.DEFAULT_PORT));
        lPortH.setLabelFor(txtPortHost);

        gh.gridx = 0; gh.gridy = 0; gh.gridwidth = 2; gh.weightx = 1.0;
        hostForm.add(barisIp, gh);

        gh.gridwidth = 1;
        gh.gridx = 0; gh.gridy = 1; gh.weightx = 0;
        hostForm.add(lNamaH, gh);
        gh.gridx = 1; gh.weightx = 1.0;
        hostForm.add(txtNamaHost, gh);

        gh.gridx = 0; gh.gridy = 2; gh.weightx = 0;
        hostForm.add(lUkuran, gh);
        gh.gridx = 1; gh.weightx = 1.0;
        hostForm.add(cmbUkuranTim, gh);

        gh.gridx = 0; gh.gridy = 3; gh.weightx = 0;
        hostForm.add(lPortH, gh);
        gh.gridx = 1; gh.weightx = 1.0;
        hostForm.add(txtPortHost, gh);

        btnBukaHost = new PixelButton("BUKA ROOM (HOST)", "Tunggu lawan bergabung di LAN", 11f);
        btnBukaHost.setMnemonic(KeyEvent.VK_H);
        btnBukaHost.addActionListener(e -> mulaiHost());

        btnBatalHost = new PixelButton("BATAL HOST", null, 10f);
        btnBatalHost.setEnabled(false);
        btnBatalHost.addActionListener(e -> batalkanSesi());

        JPanel hostTombol = UIKit.panel(new GridLayout(2, 1, 0, 8));
        hostTombol.add(btnBukaHost);
        hostTombol.add(btnBatalHost);

        JPanel hostIsi = UIKit.panel(new BorderLayout(0, 12));
        hostIsi.add(hostForm, BorderLayout.CENTER);
        hostIsi.add(hostTombol, BorderLayout.SOUTH);
        tengah.add(UIKit.kotakBerjudul("HOST GAME (LAPTOP 1)", hostIsi));

        // ============================================================ Panel Kanan: JOIN GAME
        JPanel joinForm = UIKit.panel(new GridBagLayout());
        GridBagConstraints gj = new GridBagConstraints();
        gj.insets = new Insets(6, 6, 6, 6);
        gj.fill = GridBagConstraints.HORIZONTAL;
        gj.anchor = GridBagConstraints.WEST;

        JLabel infoJoin = UIKit.label("Masukkan IP Host (gunakan 127.0.0.1 untuk uji 2 jendela di 1 laptop).", 20f);

        JLabel lNamaC = UIKit.judul("NAMA CLIENT:", 10f);
        txtNamaClient = UIKit.textField("Player 2");
        lNamaC.setLabelFor(txtNamaClient);

        JLabel lIp = UIKit.judul("IP HOST:", 10f);
        txtIpHost = UIKit.textField("127.0.0.1");
        lIp.setLabelFor(txtIpHost);

        JLabel lPortC = UIKit.judul("PORT TCP:", 10f);
        txtPortClient = UIKit.textField(String.valueOf(NetworkUtils.DEFAULT_PORT));
        lPortC.setLabelFor(txtPortClient);

        gj.gridx = 0; gj.gridy = 0; gj.gridwidth = 2; gj.weightx = 1.0;
        joinForm.add(infoJoin, gj);

        gj.gridwidth = 1;
        gj.gridx = 0; gj.gridy = 1; gj.weightx = 0;
        joinForm.add(lNamaC, gj);
        gj.gridx = 1; gj.weightx = 1.0;
        joinForm.add(txtNamaClient, gj);

        gj.gridx = 0; gj.gridy = 2; gj.weightx = 0;
        joinForm.add(lIp, gj);
        gj.gridx = 1; gj.weightx = 1.0;
        joinForm.add(txtIpHost, gj);

        gj.gridx = 0; gj.gridy = 3; gj.weightx = 0;
        joinForm.add(lPortC, gj);
        gj.gridx = 1; gj.weightx = 1.0;
        joinForm.add(txtPortClient, gj);

        btnHubungkan = new PixelButton("HUBUNGKAN (JOIN)", "Sambungkan ke room Host", 11f);
        btnHubungkan.setMnemonic(KeyEvent.VK_J);
        btnHubungkan.addActionListener(e -> mulaiJoin());

        btnBatalJoin = new PixelButton("BATAL KONEKSI", null, 10f);
        btnBatalJoin.setEnabled(false);
        btnBatalJoin.addActionListener(e -> batalkanSesi());

        JPanel joinTombol = UIKit.panel(new GridLayout(2, 1, 0, 8));
        joinTombol.add(btnHubungkan);
        joinTombol.add(btnBatalJoin);

        JPanel joinIsi = UIKit.panel(new BorderLayout(0, 12));
        joinIsi.add(joinForm, BorderLayout.CENTER);
        joinIsi.add(joinTombol, BorderLayout.SOUTH);
        tengah.add(UIKit.kotakBerjudul("JOIN GAME (LAPTOP 2)", joinIsi));

        add(tengah, BorderLayout.CENTER);

        // ============================================================ Status & Kembali
        JPanel bawah = UIKit.kotak(new BorderLayout(12, 0));
        lblStatus = UIKit.label("Siap membuka room Host atau bergabung ke Host LAN.", 22f);
        lblStatus.setHorizontalAlignment(SwingConstants.LEFT);
        bawah.add(lblStatus, BorderLayout.CENTER);

        JPanel kananBawah = UIKit.panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnKembali = new PixelButton("KEMBALI", null, 11f);
        btnKembali.setMnemonic(KeyEvent.VK_K);
        btnKembali.addActionListener(e -> {
            gameManager.batalkanLanLobby();
            gameManager.prosesAksi("KEMBALI_MENU");
        });
        kananBawah.add(btnKembali);
        bawah.add(kananBawah, BorderLayout.EAST);
        add(bawah, BorderLayout.SOUTH);
    }

    public void siapkanBaru() {
        int maks = Math.min(Trainer.MAKS_TIM, gameManager.getJumlahKatalogHewan() / 2);
        cmbUkuranTim.removeAllItems();
        for (int i = 1; i <= maks; i++) cmbUkuranTim.addItem(i);
        cmbUkuranTim.setSelectedItem(Math.min(3, maks));

        if (txtNamaHost.getText().isBlank()) txtNamaHost.setText("Player 1");
        if (txtNamaClient.getText().isBlank()) txtNamaClient.setText("Player 2");
        if (txtIpHost.getText().isBlank()) txtIpHost.setText("127.0.0.1");
        if (txtPortHost.getText().isBlank()) txtPortHost.setText(String.valueOf(NetworkUtils.DEFAULT_PORT));
        if (txtPortClient.getText().isBlank()) txtPortClient.setText(String.valueOf(NetworkUtils.DEFAULT_PORT));

        segarkanIpLan();
        setModeIdle("Siap membuka room Host atau bergabung ke Host LAN.");
        SwingUtilities.invokeLater(btnBukaHost::requestFocusInWindow);
    }

    private void segarkanIpLan() {
        String ip = NetworkUtils.detectLanIpv4();
        List<String> semua = NetworkUtils.listLanIpv4Addresses();
        lblIpLan.setText("IP LAN: " + ip);
        if (semua.size() > 1) {
            lblIpLan.setToolTipText("Semua IPv4 aktif: " + String.join(", ", semua));
        } else {
            lblIpLan.setToolTipText("Bagikan IP ini ke Laptop 2 pada jaringan Wi-Fi/LAN yang sama.");
        }
    }

    public void setModeMenungguHost(String ip, int port) {
        sibuk = true;
        setInputAktif(false);
        btnBatalHost.setEnabled(true);
        btnBatalJoin.setEnabled(false);
        lblIpLan.setText("IP LAN: " + ip);
        lblStatus.setText("Menunggu lawan bergabung di " + ip + ":" + port + " ...");
    }

    public void setModeMenghubungkanClient(String ip, int port) {
        sibuk = true;
        setInputAktif(false);
        btnBatalHost.setEnabled(false);
        btnBatalJoin.setEnabled(true);
        lblStatus.setText("Menghubungkan ke Host " + ip + ":" + port + " ...");
    }

    public void setStatus(String pesan) {
        lblStatus.setText(pesan == null ? "" : pesan);
    }

    public void setModeIdle(String pesan) {
        sibuk = false;
        setInputAktif(true);
        btnBatalHost.setEnabled(false);
        btnBatalJoin.setEnabled(false);
        lblStatus.setText(pesan == null ? "" : pesan);
    }

    private void setInputAktif(boolean aktif) {
        txtNamaHost.setEnabled(aktif);
        cmbUkuranTim.setEnabled(aktif);
        txtPortHost.setEnabled(aktif);
        btnBukaHost.setEnabled(aktif);
        btnSegarkanIp.setEnabled(aktif);

        txtNamaClient.setEnabled(aktif);
        txtIpHost.setEnabled(aktif);
        txtPortClient.setEnabled(aktif);
        btnHubungkan.setEnabled(aktif);
    }

    private void mulaiHost() {
        if (sibuk) return;
        String nama = txtNamaHost.getText().trim();
        if (nama.isEmpty()) {
            setStatus("PERINGATAN: Nama Host wajib diisi.");
            txtNamaHost.requestFocusInWindow();
            return;
        }
        int port = parsePort(txtPortHost.getText().trim());
        if (port < 0) {
            setStatus("PERINGATAN: Port Host harus angka 1 sampai 65535.");
            txtPortHost.requestFocusInWindow();
            return;
        }
        Integer u = (Integer) cmbUkuranTim.getSelectedItem();
        int ukuran = u == null ? 3 : u;
        gameManager.mulaiHostLan(nama, ukuran, port);
    }

    private void mulaiJoin() {
        if (sibuk) return;
        String nama = txtNamaClient.getText().trim();
        if (nama.isEmpty()) {
            setStatus("PERINGATAN: Nama Client wajib diisi.");
            txtNamaClient.requestFocusInWindow();
            return;
        }
        String ip = txtIpHost.getText().trim();
        if (ip.isEmpty() || !HOST_VALID.matcher(ip).matches()) {
            setStatus("PERINGATAN: Alamat IP Host tidak valid (contoh: 192.168.1.10 atau 127.0.0.1).");
            txtIpHost.requestFocusInWindow();
            return;
        }
        int port = parsePort(txtPortClient.getText().trim());
        if (port < 0) {
            setStatus("PERINGATAN: Port Host harus angka 1 sampai 65535.");
            txtPortClient.requestFocusInWindow();
            return;
        }
        gameManager.mulaiJoinLan(nama, ip, port);
    }

    private void batalkanSesi() {
        gameManager.batalkanLanLobby();
        setModeIdle("Koneksi dibatalkan. Socket ditutup dengan bersih.");
    }

    private static int parsePort(String teks) {
        try {
            int p = Integer.parseInt(teks);
            return NetworkUtils.isValidPort(p) ? p : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
