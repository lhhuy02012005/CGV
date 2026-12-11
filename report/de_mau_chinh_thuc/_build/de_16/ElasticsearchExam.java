import java.text.Normalizer;
import java.util.*;

public class ElasticsearchExam {
    // ----- giả lập chỉ mục "movies" của Elasticsearch (đã viết sẵn) -----
    record MovieDocument(String id, String title, String originalTitle, String synopsis, String director) { }
    record Hit(String title, int score) { @Override public String toString() { return title + "(" + score + ")"; } }
    static final List<MovieDocument> index = new ArrayList<>();

    // Khoảng cách Levenshtein: số phép thêm/xóa/thay ký tự để biến a thành b
    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1], cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++)
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[b.length()];
    }

    // TODO (Phần B) 1 : analyze(text) = "vietnamese_search_analyzer" trong movie-analyzer.json
    // - text null -> danh sách rỗng
    // - tokenizer standard: tách theo mọi ký tự KHÔNG phải chữ/số (regex "[^\\p{L}\\p{N}]+"), bỏ token rỗng
    // - filter lowercase (Locale.ROOT)
    // - filter asciifolding: NFD rồi xóa "\\p{M}+", và đ -> d (asciifolding của Elasticsearch có gấp đ -> d)
    // @STUB return List.of();
    static List<String> analyze(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        for (String tok : text.split("[^\\p{L}\\p{N}]+")) {
            if (tok.isEmpty()) continue;
            String t = Normalizer.normalize(tok.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('đ', 'd');
            out.add(t);
        }
        return out;
    }

    // TODO (Phần B) 2 : tokenMatches(queryToken, docToken, isTitle)
    // - fuzziness "AUTO": độ dài queryToken 1-2 -> 0 lỗi; 3-5 -> 1 lỗi; > 5 -> 2 lỗi; khớp nếu levenshtein <= số lỗi cho phép
    // - riêng trường title (analyzer có edge_ngram min_gram 2): queryToken dài >= 2 và docToken BẮT ĐẦU bằng queryToken cũng khớp
    // @STUB return false;
    static boolean tokenMatches(String q, String d, boolean isTitle) {
        int allowed = q.length() <= 2 ? 0 : q.length() <= 5 ? 1 : 2;
        if (levenshtein(q, d) <= allowed) return true;
        return isTitle && q.length() >= 2 && d.startsWith(q);
    }

    // multi_match kiểu best_fields (đã viết sẵn): điểm trường = số token truy vấn khớp × trọng số; điểm tài liệu = MAX các trường
    // fields: ["title^3", "originalTitle^2", "synopsis", "director"]
    static List<Hit> searchFuzzy(String keyword) {
        List<String> q = analyze(keyword);
        List<Hit> hits = new ArrayList<>();
        for (MovieDocument m : index) {
            String[] fields = {m.title(), m.originalTitle(), m.synopsis(), m.director()};
            int[] boost = {3, 2, 1, 1};
            int best = 0;
            for (int f = 0; f < fields.length; f++) {
                List<String> doc = analyze(fields[f]);
                int matched = 0;
                for (String qt : q) { final int ff = f; if (doc.stream().anyMatch(dt -> tokenMatches(qt, dt, ff == 0))) matched++; }
                best = Math.max(best, matched * boost[f]);
            }
            if (best > 0) hits.add(new Hit(m.title(), best));
        }
        hits.sort(Comparator.comparingInt(Hit::score).reversed().thenComparing(Hit::title));
        return hits;
    }

    public static void main(String[] args) {
        index.add(new MovieDocument("1", "Inception", "Inception", "Kẻ trộm giấc mơ", "Christopher Nolan"));
        index.add(new MovieDocument("2", "Interstellar", "Interstellar", "Hành trình xuyên không gian", "Christopher Nolan"));
        index.add(new MovieDocument("3", "Dune: Part Two", "Dune: Part Two", "Paul Atreides trên hành tinh cát", "Denis Villeneuve"));
        index.add(new MovieDocument("4", "Người Nhện: Không Còn Nhà", "Spider-Man: No Way Home", "Peter Parker bị lộ danh tính", "Jon Watts"));
        index.add(new MovieDocument("5", "Avengers: Doomsday", "Avengers: Doomsday", "Biệt đội đối đầu Doctor Doom", null));
        index.add(new MovieDocument("6", "Lawrence of Arabia", "Lawrence of Arabia", "Hành trình qua những đồi cát dune", "David Lean"));
        System.out.println("1 analyze('Người Nhện: Không-Còn Nhà!') -> " + analyze("Người Nhện: Không-Còn Nhà!"));
        System.out.println("2 tìm 'Incepton' (gõ sai 1 ký tự) -> " + searchFuzzy("Incepton"));
        System.out.println("3 tìm 'nguoi nhen' (không dấu) -> " + searchFuzzy("nguoi nhen"));
        System.out.println("4 tìm 'aven' (gõ dở, gợi ý) -> " + searchFuzzy("aven"));
        System.out.println("5 tìm 'dune' (tiêu đề nặng hơn tóm tắt) -> " + searchFuzzy("dune"));
        System.out.println("6 tìm 'nolan' (đạo diễn) -> " + searchFuzzy("nolan"));
        System.out.println("7 tìm 'hanh trinh' (fuzzy khớp cả 'hành tinh', 'danh tính') -> " + searchFuzzy("hanh trinh"));
        System.out.println("8 tìm 'xy' (2 ký tự: không cho sai) -> " + searchFuzzy("xy"));
    }
}
