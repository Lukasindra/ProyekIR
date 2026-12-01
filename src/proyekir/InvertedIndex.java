package proyekir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

/**
 * Inverted index sederhana.
 *
 * Struktur data:
 *  - dictionary : HashMap<String, ArrayList<Integer>>  (term -> posting list berisi doc ID, TERURUT)
 *  - tf         : HashMap<String, HashMap<Integer,Integer>> (term -> (doc ID -> frekuensi)), untuk ranking
 *  - docNames   : ArrayList<String>                    (index = doc ID, isi = nama file)
 *  - stopWords  : HashSet<String>                      (cek O(1))
 */
public class InvertedIndex {

    /** Hasil pencarian satu dokumen. */
    public static class Hasil {
        public final int docId;
        public final int cocok;      // jumlah keyword yang ada di dokumen
        public final int totalTf;    // total frekuensi semua keyword di dokumen
        Hasil(int docId, int cocok, int totalTf) {
            this.docId = docId; this.cocok = cocok; this.totalTf = totalTf;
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
    /** Membaca semua file .txt dalam folder (urut nama) lalu membangun index. */
    public void loadFolder(File folder) throws IOException {
        File[] files = folder.listFiles((d, n) -> n.toLowerCase().endsWith(".txt"));
        if (files == null || files.length == 0) {
            throw new IOException("Tidak ada file .txt di folder: " + folder.getAbsolutePath());
        }
        // urut alami: doc1, doc2, ..., doc10 (bukan doc1, doc10, doc11, doc2)
        Arrays.sort(files, (x, y) -> {
            String a = x.getName().replaceAll("\\D+", ""), b = y.getName().replaceAll("\\D+", "");
            if (!a.isEmpty() && !b.isEmpty() && a.length() < 10 && b.length() < 10
                    && Integer.parseInt(a) != Integer.parseInt(b)) {
                return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
            }
            return x.getName().compareTo(y.getName());
        });
        docNames.clear();
        docTexts.clear();
        for (File f : files) {
            docNames.add(f.getName());
            docTexts.add(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
        }
        rebuild();
    }

    /** Membangun ulang index dari teks dokumen (dipanggil juga saat stop word/stemming diubah). */
    private void rebuild() {
        dictionary.clear();
        tf.clear();
        // kamus kata dasar untuk stemmer = semua kata unik yang muncul di koleksi
        HashSet<String> kamus = new HashSet<>();
        for (String teks : docTexts) {
            for (String tok : teks.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
                if (!tok.isEmpty()) kamus.add(tok);
            }
        }
        stemmer.setKamus(kamus);
        for (int id = 0; id < docTexts.size(); id++) {
            for (String term : preprocess(docTexts.get(id))) {
                ArrayList<Integer> posting = dictionary.computeIfAbsent(term, k -> new ArrayList<>());
                // doc ID bertambah berurutan, jadi posting list otomatis terurut tanpa duplikat
                if (posting.isEmpty() || posting.get(posting.size() - 1) != id) {
                    posting.add(id);
                }
                tf.computeIfAbsent(term, k -> new HashMap<>()).merge(id, 1, Integer::sum);
            }
        }
    }

    /** Lowercase -> tokenisasi -> (stop word) -> (stemming). */
    public List<String> preprocess(String text) {
        List<String> out = new ArrayList<>();
        for (String tok : text.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
            if (tok.isEmpty()) continue;
            if (useStopWord && stopWords.contains(tok)) continue;
            if (useStemming) tok = stemmer.stem(tok);
            if (!tok.isEmpty()) out.add(tok);
        }
        return out;
    }

    // ------------------------------------------------------------------ searching
    /**
     * Pencarian 1 atau lebih keyword.
     * @param andMode true = semua keyword harus ada (AND), false = salah satu cukup (OR)
     */
    public List<Hasil> search(String query, boolean andMode) {
        // buang duplikat tetapi pertahankan urutan
        LinkedHashSet<String> terms = new LinkedHashSet<>(preprocess(query));
        lastQueryTerms = new ArrayList<>(terms);
        List<Hasil> hasil = new ArrayList<>();
        if (terms.isEmpty()) return hasil;

        ArrayList<Integer> kandidat = null;
        if (andMode) {
            // proses term dengan posting list terpendek dulu supaya hasil antara cepat mengecil
            List<String> urut = new ArrayList<>(terms);
            urut.sort(Comparator.comparingInt(t -> posting(t).size()));
            for (String t : urut) {
                kandidat = (kandidat == null) ? new ArrayList<>(posting(t))
                                              : intersect(kandidat, posting(t));
                if (kandidat.isEmpty()) break;   // sudah pasti tidak ada hasil
            }
        } else {
            for (String t : terms) {
                kandidat = (kandidat == null) ? new ArrayList<>(posting(t))
                                              : union(kandidat, posting(t));
            }
        }

        // hitung skor untuk ranking
        for (int id : kandidat) {
            int cocok = 0, total = 0;
            for (String t : terms) {
                if (Collections.binarySearch(posting(t), id) >= 0) {
                    cocok++;
                    total += tf.get(t).get(id);
                }
            }
            hasil.add(new Hasil(id, cocok, total));
        }
        hasil.sort((a, b) -> {
            if (a.cocok != b.cocok) return b.cocok - a.cocok;
            if (a.totalTf != b.totalTf) return b.totalTf - a.totalTf;
            return a.docId - b.docId;
        });
        return hasil;
    }

    private List<Integer> EMPTY = Collections.emptyList();

    private List<Integer> posting(String term) {
        ArrayList<Integer> p = dictionary.get(term);
        return p == null ? EMPTY : p;
    }

    /** AND: merge dua posting list terurut dengan dua pointer. Kompleksitas O(m+n). */
    static ArrayList<Integer> intersect(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> r = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            int x = a.get(i), y = b.get(j);
            if (x == y) { r.add(x); i++; j++; }
            else if (x < y) i++;
            else j++;
        }
        return r;
    }

    /** OR: merge dua posting list terurut tanpa duplikat. Kompleksitas O(m+n). */
    static ArrayList<Integer> union(List<Integer> a, List<Integer> b) {
        ArrayList<Integer> r = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            int x = a.get(i), y = b.get(j);
            if (x == y) { r.add(x); i++; j++; }
            else if (x < y) { r.add(x); i++; }
            else { r.add(y); j++; }
        }
        while (i < a.size()) r.add(a.get(i++));
        while (j < b.size()) r.add(b.get(j++));
        return r;
    }

    // ------------------------------------------------------------------ tampilan
    /** Mencetak seluruh isi inverted index (term urut abjad). Berguna untuk bukti saat presentasi. */
    public void printIndex() {
        System.out.println("TERM -> POSTING LIST (nama dokumen)");
        for (String term : new TreeMap<>(dictionary).keySet()) {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("%-20s -> ", term));
            for (int id : dictionary.get(term)) {
                sb.append(docNames.get(id)).append("(").append(tf.get(term).get(id)).append(") ");
            }
            System.out.println(sb.toString().trim());
        }
        System.out.println("Jumlah term: " + dictionary.size() + ", jumlah dokumen: " + docNames.size());
    }

    // ------------------------------------------------------------------ stop word
    private void loadStopWords() {
        String[] id = {"yang", "dan", "di", "ke", "dari", "ini", "itu", "untuk", "pada", "dengan", "adalah",
                "dalam", "juga", "atau", "ada", "oleh", "akan", "sebagai", "dapat", "para", "tidak", "saya",
                "kami", "kita", "anda", "mereka", "dia", "ia", "sudah", "telah", "bisa", "karena", "agar",
                "serta", "bahwa", "sebuah", "suatu", "lebih", "sangat", "saat", "jika", "namun", "tetapi",
                "hanya", "setiap", "antara", "setelah", "sebelum", "tersebut", "yaitu", "yakni", "pun"};
        String[] en = {"the", "a", "an", "and", "or", "of", "to", "in", "on", "at", "for", "with", "by", "from",
                "is", "are", "was", "were", "be", "been", "it", "its", "this", "that", "these", "those", "as",
                "not", "but", "if", "so", "than", "then", "there", "their", "they", "we", "you", "he", "she",
                "which", "who", "has", "have", "had", "can", "will", "would", "may", "also"};
        stopWords.addAll(Arrays.asList(id));
        stopWords.addAll(Arrays.asList(en));
    }
}
