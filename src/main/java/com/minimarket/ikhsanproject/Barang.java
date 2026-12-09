/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

package com.minimarket.ikhsanproject;
import java.sql.*;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Scanner;

public class Barang {
    private String idBarang;
    private String namaBarang;
    private double harga;
    private int stok;

    public Barang(String idBarang, String namaBarang, double harga, int stok) {
        this.idBarang = idBarang;
        this.namaBarang = namaBarang;
        this.harga = harga;
        this.stok = stok;
    }

    public String getIdBarang() { return idBarang; }
    public void setIdBarang(String idBarang) { this.idBarang = idBarang; }
    public String getNamaBarang() { return namaBarang; }
    public void setNamaBarang(String namaBarang) { this.namaBarang = namaBarang; }
    public double getHarga() { return harga; }
    public void setHarga(double harga) { this.harga = harga; }
    public int getStok() { return stok; }
    public void setStok(int stok) { this.stok = stok; }

    public void kurangiStok(int jumlah) {
        if (stok >= jumlah) {
            stok -= jumlah;
        } else {
            throw new IllegalArgumentException("Stok tidak mencukupi!");
        }
    }

    public void tambahStok(int jumlah) {
        stok += jumlah;
    }


    static final double DISKON_MEMBER = 0.10;
    static final double HARGA_PAKET = 8000;
    static final NumberFormat NF = NumberFormat.getNumberInstance(new Locale("id", "ID"));

    static String rp(double x) {
        NF.setMaximumFractionDigits(0);
        return "Rp " + NF.format(x);
    }

    public static void main(String[] args) {
        Scanner input = new Scanner(System.in);

        // ===== 1. INPUT DATA BARANG (STOK AWAL) =====
        System.out.println("=== INPUT DATA BARANG ===");
        System.out.print("ID Barang   : ");
        String id = input.nextLine();
        System.out.print("Nama Barang : ");
        String nama = input.nextLine();
        System.out.print("Harga       : ");
        double harga = Double.parseDouble(input.nextLine());
        System.out.print("Stok        : ");
        int stok = Integer.parseInt(input.nextLine());

        Barang barang = new Barang(id, nama, harga, stok);
        if (simpanBarang(barang)) {
            System.out.println("Data barang berhasil disimpan!");
        } else {
            return;
        }

        // ===== 2. TRANSAKSI PENJUALAN =====
        System.out.println("\n=== TRANSAKSI PENJUALAN ===");
        System.out.print("Kode Member (kosong jika non-member): ");
        String kodeMember = input.nextLine().trim();
        boolean member = !kodeMember.isEmpty();

        // Polymorphism: variabel bertipe interface
        Transaksi transaksi = member ? new PenjualanMember() : new PenjualanReguler();

        System.out.print("Pilih Paket Bundling? (Y/T): ");
        boolean bundling = input.nextLine().trim().equalsIgnoreCase("Y");

        int jumlah;
        double totalBelanja;
        if (bundling) {
            System.out.println("Pilih Paket: 1. Hemat Sehat (Aqua + Roti) - " + rp(HARGA_PAKET));
            System.out.print("Pilihan Paket: ");
            input.nextLine();
            jumlah = 1;
            totalBelanja = HARGA_PAKET;
        } else {
            jumlah = 1;
            totalBelanja = barang.getHarga() * jumlah;
        }

        double diskon = member ? totalBelanja * DISKON_MEMBER : 0;
        double totalBayar = totalBelanja - diskon;

        transaksi.prosesTransaksi();
        System.out.println("Total Belanja : " + rp(totalBelanja));
        System.out.println("Diskon Member : " + rp(diskon));
        System.out.println("Total Bayar   : " + rp(totalBayar));
        System.out.print("Metode Bayar  : ");
        String metode = input.nextLine().trim();

        // Kurangi stok (di objek & di database)
        try {
            barang.kurangiStok(jumlah);
        } catch (IllegalArgumentException e) {
            System.out.println(e.getMessage());
            return;
        }

        String kode = simpanTransaksi(barang, jumlah, totalBelanja, diskon, totalBayar,
                metode, member ? "MEMBER" : "NON-MEMBER");
        if (kode == null) return;

        // ===== STRUK =====
        String tgl = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"));
        System.out.println("\n=== STRUK TRANSAKSI ===");
        System.out.println("No. Transaksi : " + kode);
        System.out.println("Tanggal       : " + tgl);
        System.out.println("Item          : " + barang.getNamaBarang() + " x " + jumlah);
        System.out.println("Total         : " + rp(totalBelanja));
        System.out.println("Diskon        : " + rp(diskon));
        System.out.println("Bayar         : " + rp(totalBayar));
        System.out.println("Terima Kasih...:)");

        input.close();
    }

    // ---------- Method bantu database ----------

    static boolean simpanBarang(Barang b) {
        String sql = "INSERT INTO barang (id_barang, nama_barang, harga, stok) VALUES (?,?,?,?) "
                   + "ON DUPLICATE KEY UPDATE nama_barang=VALUES(nama_barang), "
                   + "harga=VALUES(harga), stok=VALUES(stok)";
        try (Connection c = KoneksiDB.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, b.getIdBarang());
            ps.setString(2, b.getNamaBarang());
            ps.setDouble(3, b.getHarga());
            ps.setInt(4, b.getStok());
            ps.executeUpdate();
            return true;
        } catch (Exception e) {
            System.out.println("Gagal menyimpan barang: " + e.getMessage());
            return false;
        }
    }

    static String simpanTransaksi(Barang b, int jumlah, double total, double diskon,
                                  double totalBayar, String metode, String statusMember) {
        try (Connection c = KoneksiDB.getConnection()) {
            c.setAutoCommit(false);
            try {
                int urut = 1;
                try (Statement st = c.createStatement();
                     ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM transaksi")) {
                    if (rs.next()) urut = rs.getInt(1) + 1;
                }
                String kode = String.format("TRS%03d", urut);

                int idTransaksi;
                String sqlT = "INSERT INTO transaksi (kode_transaksi, total, diskon, total_bayar, "
                            + "metode_pembayaran, status_member) VALUES (?,?,?,?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(sqlT, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, kode);
                    ps.setDouble(2, total);
                    ps.setDouble(3, diskon);
                    ps.setDouble(4, totalBayar);
                    ps.setString(5, metode);
                    ps.setString(6, statusMember);
                    ps.executeUpdate();
                    ResultSet keys = ps.getGeneratedKeys();
                    keys.next();
                    idTransaksi = keys.getInt(1);
                }

                String sqlD = "INSERT INTO detail_transaksi (id_transaksi, id_barang, jumlah, harga, subtotal) "
                            + "VALUES (?,?,?,?,?)";
                try (PreparedStatement ps = c.prepareStatement(sqlD)) {
                    ps.setInt(1, idTransaksi);
                    ps.setString(2, b.getIdBarang());
                    ps.setInt(3, jumlah);
                    ps.setDouble(4, b.getHarga());
                    ps.setDouble(5, total);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE barang SET stok = ? WHERE id_barang = ?")) {
                    ps.setInt(1, b.getStok());
                    ps.setString(2, b.getIdBarang());
                    ps.executeUpdate();
                }

                c.commit();
                return kode;
            } catch (Exception e) {
                c.rollback();
                System.out.println("Gagal menyimpan transaksi: " + e.getMessage());
                return null;
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
            return null;
        }
    }
}