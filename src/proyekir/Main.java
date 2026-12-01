package proyekir;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Scanner;

/** Program utama (antarmuka konsol) Sistem Pemerolehan Informasi Sederhana. */
public class Main {

    public static void main(String[] args) {
        // folder berisi 12 file .txt; bisa diberikan sebagai argumen, default "Koleksi"
        String folder = args.length > 0 ? args[0] : "Koleksi";
        InvertedIndex index = new InvertedIndex();
        try {
            index.loadFolder(new File(folder));
        } catch (IOException e) {
            System.out.println("Gagal membaca dokumen: " + e.getMessage());
            return;
        }

        Scanner sc = new Scanner(System.in);
        System.out.println("=== SISTEM PEMEROLEHAN INFORMASI SEDERHANA ===");
        System.out.println("Dokumen dimuat: " + index.jumlahDokumen() + ", term unik: " + index.jumlahTerm());

        while (true) {
            System.out.println();
            System.out.println("MENU");
            System.out.println("1. Cari (1 atau lebih keyword)");
            System.out.println("2. Stop word    : " + (index.isUseStopWord() ? "AKTIF" : "NONAKTIF") + " (ketik 2 untuk ubah)");
            System.out.println("3. Stemming     : " + (index.isUseStemming() ? "AKTIF" : "NONAKTIF") + " (ketik 3 untuk ubah)");
            System.out.println("4. Tampilkan isi inverted index");
            System.out.println("0. Keluar");
            System.out.print("Pilihan: ");
            String pilih = sc.nextLine().trim();

            switch (pilih) {
                case "1":
                    cari(sc, index);
                    break;
                case "2":
                    index.setUseStopWord(!index.isUseStopWord());
                    System.out.println("Index dibangun ulang. Term unik: " + index.jumlahTerm());
                    break;
                case "3":
                    index.setUseStemming(!index.isUseStemming());
                    System.out.println("Index dibangun ulang. Term unik: " + index.jumlahTerm());
                    break;
                case "4":
                    index.printIndex();
                    break;
                case "0":
                    System.out.println("Selesai.");
                    return;
                default:
                    System.out.println("Pilihan tidak dikenal.");
            }
        }
    }

    private static void cari(Scanner sc, InvertedIndex index) {
        System.out.print("Masukkan keyword (pisahkan dengan spasi): ");
        String query = sc.nextLine().trim();
        if (query.isEmpty()) {
            System.out.println("Keyword tidak boleh kosong.");
            return;
        }

        boolean andMode = true;
        if (query.split("\\s+").length > 1) {
            System.out.print("Mode: 1) AND (semua keyword harus ada)  2) OR (salah satu cukup) [1/2]: ");
            andMode = !sc.nextLine().trim().equals("2");
        }

        List<InvertedIndex.Hasil> hasil = index.search(query, andMode);
        System.out.println("Keyword setelah diproses : " + index.getLastQueryTerms());
        if (index.getLastQueryTerms().isEmpty()) {
            System.out.println("Semua kata termasuk stop word, tidak ada yang dicari.");
            return;
        }
        System.out.println("Mode                     : " + (andMode ? "AND" : "OR"));
        if (hasil.isEmpty()) {
            System.out.println("Tidak ditemukan dokumen yang sesuai.");
            return;
        }
        System.out.println("Ditemukan " + hasil.size() + " dokumen (urut peringkat):");
        int no = 1;
        for (InvertedIndex.Hasil h : hasil) {
            System.out.printf("%2d. %-25s keyword cocok: %d/%d, total kemunculan: %d%n",
                    no++, index.getDocName(h.docId), h.cocok,
                    index.getLastQueryTerms().size(), h.totalTf);
        }
    }
}
