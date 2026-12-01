package proyekir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Inverted index sederhana (algoritma pencarian, pengurutan, dan binary search ditulis manual).
 *
 * Struktur data:
 *  - dictionary : HashMap<String, ArrayList<Integer>>      (term -> posting list berisi doc ID, TERURUT)
 *  - tf         : HashMap<String, HashMap<Integer,Integer>> (term -> (doc ID -> frekuensi)), untuk ranking
 *  - docNames   : ArrayList<String>                        (index = doc ID, isi = nama file)
 *  - stopWords  : HashSet<String>                          (cek O(1))
 */
public class InvertedIndex {

    /** Hasil pencarian satu dokumen. */
    public static class Hasil {
        public final int docId;
        public final int cocok;      // jumlah keyword yang ada di dokumen
        public final int totalTf;    // total frekuensi semua keyword di dokumen

        Hasil(int docId, int cocok, int totalTf) {
            this.docId = docId;
            this.cocok = cocok;
            this.totalTf = totalTf;
        }
    }

    private final HashMap<String, ArrayList<Integer>> dictionary = new HashMap<>();
    private final HashMap<String, HashMap<Integer, Integer>> tf = new HashMap<>();
    private final ArrayList<String> docNames = new ArrayList<>();
    private final ArrayList<String> docTexts = new ArrayList<>();
    private final HashSet<String> stopWords = new HashSet<>();

    private boolean useStopWord = true;
    private boolean useStemming = true;
    private final SimpleStemmer stemmer = new SimpleStemmer();

    private List<String> lastQueryTerms = new ArrayList<>();
    private final ArrayList<Integer> EMPTY = new ArrayList<>();

    public InvertedIndex() {
        loadStopWords();
    }

    // ------------------------------------------------------------------ pengaturan
    public boolean isUseStopWord() { return useStopWord; }
    public boolean isUseStemming() { return useStemming; }
    public void setUseStopWord(boolean v) { useStopWord = v; rebuild(); }
    public void setUseStemming(boolean v) { useStemming = v; rebuild(); }
    public List<String> getLastQueryTerms() { return lastQueryTerms; }
    public String getDocName(int id) { return docNames.get(id); }
    public int jumlahDokumen() { return docNames.size(); }
    public int jumlahTerm() { return dictionary.size(); }

    // ------------------------------------------------------------------ indexing
    /** Membaca semua file .txt dalam folder (urut nama alami secara manual) lalu membangun index. */
    public void loadFolder(File folder) throws IOException {
        File[] semuaFile = folder.listFiles();
        if (semuaFile == null) {
            throw new IOException("Folder tidak ditemukan: " + folder.getAbsolutePath());
        }

        // Ambil hanya file .txt secara manual
        ArrayList<File> daftarTxt = new ArrayList<>();
        for (int i = 0; i < semuaFile.length; i++) {
            if (semuaFile[i].isFile() && semuaFile[i].getName().toLowerCase().endsWith(".txt")) {
                daftarTxt.add(semuaFile[i]);
            }
        }
        if (daftarTxt.isEmpty()) {
            throw new IOException("Tidak ada file .txt di folder: " + folder.getAbsolutePath());
        }

        // Urutkan file secara alami (doc1, doc2, ..., doc12) dengan Insertion Sort manual
        urutkanFileAlami(daftarTxt);

        docNames.clear();
        docTexts.clear();
        for (int i = 0; i < daftarTxt.size(); i++) {
            File f = daftarTxt.get(i);
            docNames.add(f.getName());
            docTexts.add(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        }
        rebuild();
    }

    /** Membangun ulang index dari teks dokumen (dipanggil juga saat stop word/stemming diubah). */
    private void rebuild() {
        dictionary.clear();
        tf.clear();

        // Kamus kata dasar untuk stemmer = semua kata unik yang muncul di koleksi
        HashSet<String> kamus = new HashSet<>();
        for (int i = 0; i < docTexts.size(); i++) {
            ArrayList<String> rawTokens = tokenize(docTexts.get(i));
            for (int j = 0; j < rawTokens.size(); j++) {
                kamus.add(rawTokens.get(j));
            }
        }
        stemmer.setKamus(kamus);

        // Bangun inverted index dan tabel frekuensi (tf) secara manual
        for (int id = 0; id < docTexts.size(); id++) {
            List<String> terms = preprocess(docTexts.get(id));
            for (int j = 0; j < terms.size(); j++) {
                String term = terms.get(j);

                // 1. Masukkan docId ke posting list pada dictionary (terurut tanpa duplikat)
                ArrayList<Integer> posting = dictionary.get(term);
                if (posting == null) {
                    posting = new ArrayList<>();
                    dictionary.put(term, posting);
                }
                if (posting.isEmpty() || posting.get(posting.size() - 1) != id) {
                    posting.add(id);
                }

                // 2. Hitung frekuensi kemunculan term pada docId (tf)
                HashMap<Integer, Integer> docFreqMap = tf.get(term);
                if (docFreqMap == null) {
                    docFreqMap = new HashMap<>();
                    tf.put(term, docFreqMap);
                }
                Integer count = docFreqMap.get(id);
                if (count == null) {
                    docFreqMap.put(id, 1);
                } else {
                    docFreqMap.put(id, count + 1);
                }
            }
        }
    }

    /** Tokenisasi manual: ubah ke huruf kecil lalu pisahkan token huruf/angka tanpa regex split. */
    private ArrayList<String> tokenize(String text) {
        ArrayList<String> tokens = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        String lower = text.toLowerCase();

        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(c);
            } else if (sb.length() > 0) {
                tokens.add(sb.toString());
                sb.setLength(0);
            }
        }
        if (sb.length() > 0) {
            tokens.add(sb.toString());
        }
        return tokens;
    }

    /** Lowercase -> tokenisasi manual -> (stop word) -> (stemming). */
    public List<String> preprocess(String text) {
        ArrayList<String> out = new ArrayList<>();
        ArrayList<String> tokens = tokenize(text);
        for (int i = 0; i < tokens.size(); i++) {
            String tok = tokens.get(i);
            if (useStopWord && stopWords.contains(tok)) {
                continue;
            }
            if (useStemming) {
                tok = stemmer.stem(tok);
            }
            if (!tok.isEmpty()) {
                out.add(tok);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ searching
    /**
     * Pencarian 1 atau lebih keyword.
     * @param andMode true = semua keyword harus ada (AND), false = salah satu cukup (OR)
     */
    public List<Hasil> search(String query, boolean andMode) {
        // Buang duplikat tetapi pertahankan urutan
        LinkedHashSet<String> termSet = new LinkedHashSet<>(preprocess(query));
        ArrayList<String> terms = new ArrayList<>(termSet);
        lastQueryTerms = new ArrayList<>(terms);

        ArrayList<Hasil> hasil = new ArrayList<>();
        if (terms.isEmpty()) {
            return hasil;
        }

        ArrayList<Integer> kandidat = null;
        if (andMode) {
            // Optimasi: urutkan term dari posting list terpendek dulu secara manual
            ArrayList<String> urut = new ArrayList<>(terms);
            urutkanTermBerdasarkanPanjangPosting(urut);

            for (int i = 0; i < urut.size(); i++) {
                String t = urut.get(i);
                if (kandidat == null) {
                    kandidat = new ArrayList<>(posting(t));
                } else {
                    kandidat = intersect(kandidat, posting(t));
                }
                if (kandidat.isEmpty()) {
                    break; // sudah pasti tidak ada hasil
                }
            }
        } else {
            for (int i = 0; i < terms.size(); i++) {
                String t = terms.get(i);
                if (kandidat == null) {
                    kandidat = new ArrayList<>(posting(t));
                } else {
                    kandidat = union(kandidat, posting(t));
                }
            }
        }

        // Hitung skor untuk ranking menggunakan binarySearch manual
        for (int i = 0; i < kandidat.size(); i++) {
            int id = kandidat.get(i);
            int cocok = 0;
            int total = 0;
            for (int j = 0; j < terms.size(); j++) {
                String t = terms.get(j);
                if (binarySearch(posting(t), id) >= 0) {
                    cocok++;
                    total += tf.get(t).get(id);
                }
            }
            hasil.add(new Hasil(id, cocok, total));
        }

        // Urutkan hasil peringkat secara manual (Insertion Sort)
        urutkanHasil(hasil);
        return hasil;
    }

    private List<Integer> posting(String term) {
        ArrayList<Integer> p = dictionary.get(term);
        return p == null ? EMPTY : p;
    }

    // ------------------------------------------------------------------ algoritma manual

    /** Binary Search manual pada posting list yang sudah terurut menaik. Kompleksitas O(log n). */
    static int binarySearch(List<Integer> list, int target) {
        int low = 0;
        int high = list.size() - 1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            int val = list.get(mid);
            if (val == target) {
                return mid;
            } else if (val < target) {
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return -1;
    }

    /** AND: merge dua posting list terurut dengan dua pointer. Kompleksitas O(m + n). */
    static ArrayList<Integer> intersect(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> r = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            int x = a.get(i);
            int y = b.get(j);
            if (x == y) {
                r.add(x);
                i++;
                j++;
            } else if (x < y) {
                i++;
            } else {
                j++;
            }
        }
        return r;
    }

    /** OR: merge dua posting list terurut tanpa duplikat. Kompleksitas O(m + n). */
    static ArrayList<Integer> union(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> r = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            int x = a.get(i);
            int y = b.get(j);
            if (x == y) {
                r.add(x);
                i++;
                j++;
            } else if (x < y) {
                r.add(x);
                i++;
            } else {
                r.add(y);
                j++;
            }
        }
        while (i < a.size()) {
            r.add(a.get(i++));
        }
        while (j < b.size()) {
            r.add(b.get(j++));
        }
        return r;
    }

    /** Insertion Sort manual untuk mengurutkan term berdasarkan panjang posting list terkecil. */
    private void urutkanTermBerdasarkanPanjangPosting(ArrayList<String> terms) {
        for (int i = 1; i < terms.size(); i++) {
            String key = terms.get(i);
            int keySize = posting(key).size();
            int j = i - 1;
            while (j >= 0 && posting(terms.get(j)).size() > keySize) {
                terms.set(j + 1, terms.get(j));
                j--;
            }
            terms.set(j + 1, key);
        }
    }

    /** Insertion Sort manual untuk mengurutkan hasil pencarian (cocok desc, totalTf desc, docId asc). */
    private void urutkanHasil(ArrayList<Hasil> hasil) {
        for (int i = 1; i < hasil.size(); i++) {
            Hasil key = hasil.get(i);
            int j = i - 1;
            while (j >= 0 && harusDiDepan(key, hasil.get(j))) {
                hasil.set(j + 1, hasil.get(j));
                j--;
            }
            hasil.set(j + 1, key);
        }
    }

    private boolean harusDiDepan(Hasil a, Hasil b) {
        if (a.cocok != b.cocok) {
            return a.cocok > b.cocok;
        }
        if (a.totalTf != b.totalTf) {
            return a.totalTf > b.totalTf;
        }
        return a.docId < b.docId;
    }

    /** Insertion Sort manual untuk mengurutkan daftar file secara alami (doc1, doc2, ..., doc12). */
    private void urutkanFileAlami(ArrayList<File> files) {
        for (int i = 1; i < files.size(); i++) {
            File key = files.get(i);
            int keyNum = ambilAngkaNamaFile(key.getName());
            int j = i - 1;
            while (j >= 0 && bandingkanFileAlami(files.get(j), key, keyNum) > 0) {
                files.set(j + 1, files.get(j));
                j--;
            }
            files.set(j + 1, key);
        }
    }

    private int ambilAngkaNamaFile(String nama) {
        int angka = 0;
        boolean adaAngka = false;
        for (int i = 0; i < nama.length(); i++) {
            char c = nama.charAt(i);
            if (c >= '0' && c <= '9') {
                angka = angka * 10 + (c - '0');
                adaAngka = true;
            }
        }
        return adaAngka ? angka : -1;
    }

    private int bandingkanFileAlami(File a, File b, int bNum) {
        int aNum = ambilAngkaNamaFile(a.getName());
        if (aNum >= 0 && bNum >= 0 && aNum != bNum) {
            return aNum - bNum;
        }
        return a.getName().compareTo(b.getName());
    }

    /** Insertion Sort manual untuk mengurutkan daftar String secara alfabetis. */
    private void urutkanStringAlfabetis(ArrayList<String> list) {
        for (int i = 1; i < list.size(); i++) {
            String key = list.get(i);
            int j = i - 1;
            while (j >= 0 && list.get(j).compareTo(key) > 0) {
                list.set(j + 1, list.get(j));
                j--;
            }
            list.set(j + 1, key);
        }
    }

    // ------------------------------------------------------------------ tampilan
    /** Mencetak seluruh isi inverted index (term urut abjad secara manual). */
    public void printIndex() {
        ArrayList<String> semuaTerm = new ArrayList<>(dictionary.keySet());
        urutkanStringAlfabetis(semuaTerm);

        System.out.println("TERM -> POSTING LIST (nama dokumen)");
        for (int i = 0; i < semuaTerm.size(); i++) {
            String term = semuaTerm.get(i);
            ArrayList<Integer> listDoc = dictionary.get(term);
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%-20s -> ", term));
            for (int j = 0; j < listDoc.size(); j++) {
                int id = listDoc.get(j);
                sb.append(docNames.get(id)).append("(").append(tf.get(term).get(id)).append(") ");
            }
            System.out.println(sb.toString().trim());
        }
        System.out.println("Jumlah term: " + dictionary.size() + ", jumlah dokumen: " + docNames.size());
    }

    // ------------------------------------------------------------------ stop word
    private void loadStopWords() {
        String[] id = {
            "yang", "dan", "di", "ke", "dari", "ini", "itu", "untuk", "pada", "dengan", "adalah",
            "dalam", "juga", "atau", "ada", "oleh", "akan", "sebagai", "dapat", "para", "tidak", "saya",
            "kami", "kita", "anda", "mereka", "dia", "ia", "sudah", "telah", "bisa", "karena", "agar",
            "serta", "bahwa", "sebuah", "suatu", "lebih", "sangat", "saat", "jika", "namun", "tetapi",
            "hanya", "setiap", "antara", "setelah", "sebelum", "tersebut", "yaitu", "yakni", "pun"
        };
        String[] en = {
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "at", "for", "with", "by", "from",
            "is", "are", "was", "were", "be", "been", "it", "its", "this", "that", "these", "those", "as",
            "not", "but", "if", "so", "than", "then", "there", "their", "they", "we", "you", "he", "she",
            "which", "who", "has", "have", "had", "can", "will", "would", "may", "also"
        };
        for (int i = 0; i < id.length; i++) {
            stopWords.add(id[i]);
        }
        for (int i = 0; i < en.length; i++) {
            stopWords.add(en[i]);
        }
    }
}
