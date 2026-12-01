package proyekir;

import java.util.*;

/**
 * Stemmer Bahasa Indonesia berbasis aturan + kamus dari koleksi (buatan sendiri).
 *
 * Ide (disederhanakan dari algoritma Nazief-Adriani):
 *  1. Buang imbuhan secara bertahap: partikel (-lah, -kah, -pun), kata ganti (-nya, -ku, -mu),
 *     akhiran turunan (-kan, -an, -i), lalu awalan (me-, pe-, ber-, ter-, di-, se-, ke-, per-).
 *  2. Awalan nasal bisa meluluhkan huruf pertama kata dasar (menampilkan -> tampil,
 *     menyapu -> sapu), sehingga setiap awalan dicoba dengan dan tanpa huruf pengganti.
 *  3. Hasil pemotongan HANYA dipakai kalau kata hasilnya ada di kamus. Kamus = semua kata unik
 *     yang muncul di koleksi dokumen (dibangun otomatis oleh InvertedIndex). Ini mencegah kata
 *     dasar rusak, misalnya "semarang" -> "marang" atau "kembang" -> "mbang".
 *  4. Kalau ada beberapa kandidat yang valid, dipilih yang terpendek.
 *
 * Kelemahan (siapkan untuk tanya jawab): kamus berasal dari koleksi, bukan kamus bahasa Indonesia
 * lengkap. Kata yang kata dasarnya tidak muncul di koleksi tidak akan distem, dan sesekali ada
 * kata dasar kebetulan yang cocok. Query dan dokumen memakai aturan dan kamus yang sama,
 * jadi hasil pencarian tetap konsisten.
 */
public class SimpleStemmer {

    private static final int MIN_AKAR = 4;   // panjang minimal kata dasar

    private Set<String> kamus = Collections.emptySet();

    public void setKamus(Set<String> kamus) {
        this.kamus = kamus;
    }

    public String stem(String w) {
        if (w.length() <= MIN_AKAR || mengandungAngka(w)) return w;

        String terbaik = null;
        for (String tanpaAkhiran : kandidatTanpaAkhiran(w)) {
            for (String c : kandidatTanpaAwalan(tanpaAkhiran)) {
                if (c.equals(w) || c.length() < MIN_AKAR || !kamus.contains(c)) continue;
                if (terbaik == null || c.length() < terbaik.length()) terbaik = c;
            }
        }
        return terbaik == null ? w : terbaik;
    }

    /** Semua kemungkinan kata setelah membuang partikel, kata ganti, dan akhiran turunan (masing-masing opsional). */
    private List<String> kandidatTanpaAkhiran(String w) {
        List<String> hasil = new ArrayList<>();
        for (String a : opsiAkhiran(w, "lah", "kah", "pun")) {
            for (String b : opsiAkhiran(a, "nya", "ku", "mu")) {
                for (String c : opsiAkhiran(b, "kan", "an", "i")) {
                    hasil.add(c);
                }
            }
        }
        return hasil;
    }

    /** Kata asli + versi tanpa salah satu akhiran yang cocok. */
    private List<String> opsiAkhiran(String w, String... akhiran) {
        List<String> r = new ArrayList<>();
        r.add(w);
        for (String a : akhiran) {
            if (w.endsWith(a) && w.length() - a.length() >= MIN_AKAR) {
                r.add(w.substring(0, w.length() - a.length()));
            }
        }
        return r;
    }

    /** Kata asli + semua kemungkinan setelah membuang satu awalan (termasuk varian huruf luluh). */
    private List<String> kandidatTanpaAwalan(String w) {
        // {awalan, huruf yang mungkin luluh}; "" berarti tidak ada huruf pengganti
        String[][] aturan = {
                {"meng", "", "k"}, {"meny", "s"}, {"men", "", "t"}, {"mem", "", "p"}, {"me", ""},
                {"peng", "", "k"}, {"peny", "s"}, {"pen", "", "t"}, {"pem", "", "p"}, {"per", ""}, {"pe", ""},
                {"ber", ""}, {"ter", ""}, {"di", ""}, {"se", ""}, {"ke", ""}
        };
        List<String> r = new ArrayList<>();
        r.add(w);
        for (String[] a : aturan) {
            if (!w.startsWith(a[0])) continue;
            String sisa = w.substring(a[0].length());
            for (int i = 1; i < a.length; i++) {
                r.add(a[i] + sisa);
            }
        }
        return r;
    }

    private boolean mengandungAngka(String w) {
        for (int i = 0; i < w.length(); i++) {
            if (Character.isDigit(w.charAt(i))) return true;
        }
        return false;
    }
}
