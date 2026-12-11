import java.text.Normalizer;
import java.util.*;
import java.util.function.Supplier;

public class GenreServiceTestExam {
    // ----- giả lập Mockito + các bản cài đặt GenreService (đã viết sẵn) -----
    static class EntityNotFoundException extends RuntimeException { EntityNotFoundException(String m) { super(m); } }
    static class ResourceConflictException extends RuntimeException { ResourceConflictException(String m) { super(m); } }
    record Genre(int id, String name, String slug) { }

    // "mock(GenreRepository.class)": trả dữ liệu đã stub và GHI LẠI mọi lời gọi
    static class MockGenreRepository {
        final Map<String, Genre> bySlug = new HashMap<>(); final Set<String> namesTaken = new HashSet<>();
        final List<String> calls = new ArrayList<>();
        Optional<Genre> findBySlug(String slug) { calls.add("findBySlug(" + slug + ")"); return Optional.ofNullable(bySlug.get(slug)); }
        boolean existsByNameIgnoreCase(String n) { calls.add("existsByNameIgnoreCase(" + n + ")"); return namesTaken.stream().anyMatch(x -> x.equalsIgnoreCase(n)); }
        boolean existsBySlug(String s) { calls.add("existsBySlug(" + s + ")"); return bySlug.containsKey(s); }
        Genre save(Genre g) { calls.add("save(" + g.name() + ")"); return g; }
    }
    // tiện ích kiểm thử (giống JUnit/Mockito)
    static void assertEquals(Object expected, Object actual) { if (!Objects.equals(expected, actual)) throw new AssertionError("expected " + expected + " but was " + actual); }
    static void assertThrows(Class<? extends Throwable> type, Runnable r) {
        try { r.run(); } catch (Throwable t) { if (type.isInstance(t)) return; throw new AssertionError("expected " + type.getSimpleName() + " but got " + t.getClass().getSimpleName()); }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
    static void verifyCalled(MockGenreRepository repo, String call) { if (!repo.calls.contains(call)) throw new AssertionError("missing call " + call + ", calls=" + repo.calls); }
    static void verifyNoInteractions(MockGenreRepository repo) { if (!repo.calls.isEmpty()) throw new AssertionError("unexpected calls " + repo.calls); }
    static void verifyNeverSave(MockGenreRepository repo) { if (repo.calls.stream().anyMatch(c -> c.startsWith("save("))) throw new AssertionError("save was called"); }

    static String toSlug(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
        String s = Normalizer.normalize(value.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (s.isBlank()) throw new IllegalArgumentException("Không thể tạo slug hợp lệ");
        return s;
    }
    interface GenreService { Genre resolveByName(String name); Genre createGenre(String name); }
    // Bản ĐÚNG – giống GenreServiceImpl + lab Phụ lục F
    static GenreService correct(MockGenreRepository repo) {
        return new GenreService() {
            public Genre resolveByName(String name) { String slug = toSlug(name); return repo.findBySlug(slug).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug)); }
            public Genre createGenre(String name) {
                if (repo.existsByNameIgnoreCase(name)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
                String slug = toSlug(name);
                if (repo.existsBySlug(slug)) throw new ResourceConflictException("Slug '" + slug + "' đã tồn tại");
                return repo.save(new Genre(99, name, slug));
            }
        };
    }
    // BUG 1: "chuẩn hóa" kiểu tự chế – không bỏ dấu
    static GenreService bugNoAccentRemoval(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) {
                if (name == null || name.isBlank()) throw new IllegalArgumentException("Không thể tạo slug từ chuỗi rỗng");
                String slug = name.trim().toLowerCase().replace(' ', '-');
                return repo.findBySlug(slug).orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thể loại với slug: " + slug));
            }
            public Genre createGenre(String name) { return ok.createGenre(name); }
        };
    }
    // BUG 2: chạm repository TRƯỚC khi kiểm tra đầu vào
    static GenreService bugRepositoryBeforeValidation(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) { repo.existsByNameIgnoreCase(name); return ok.resolveByName(name); }
            public Genre createGenre(String name) { return ok.createGenre(name); }
        };
    }
    // BUG 3: lưu TRƯỚC rồi mới kiểm tra trùng
    static GenreService bugSaveBeforeCheck(MockGenreRepository repo) {
        GenreService ok = correct(repo);
        return new GenreService() {
            public Genre resolveByName(String name) { return ok.resolveByName(name); }
            public Genre createGenre(String name) {
                repo.save(new Genre(99, name, toSlug(name)));
                if (repo.existsByNameIgnoreCase(name)) throw new ResourceConflictException("Thể loại với tên '" + name + "' đã tồn tại");
                return new Genre(99, name, toSlug(name));
            }
        };
    }

    // TODO 1 : test resolvesVietnameseNameToSlug (Bước 5 của lab)
    // - stub: repo.bySlug.put("hanh-dong", new Genre(7, "Hành Động", "hanh-dong"))
    // - gọi svc.resolveByName(" Hành Động "); assertEquals("hanh-dong", kết quả.slug())
    // - verifyCalled(repo, "findBySlug(hanh-dong)")
    // @STUB
    static void resolvesVietnameseNameToSlug(GenreService svc, MockGenreRepository repo) {
        repo.bySlug.put("hanh-dong", new Genre(7, "Hành Động", "hanh-dong"));
        Genre g = svc.resolveByName(" Hành Động ");
        assertEquals("hanh-dong", g.slug());
        verifyCalled(repo, "findBySlug(hanh-dong)");
    }

    // TODO 2 : test blankNameStopsBeforeRepository (Bước 5 của lab)
    // - assertThrows(IllegalArgumentException.class, () -> svc.resolveByName("   ")); verifyNoInteractions(repo)
    // @STUB
    static void blankNameStopsBeforeRepository(GenreService svc, MockGenreRepository repo) {
        assertThrows(IllegalArgumentException.class, () -> svc.resolveByName("   "));
        verifyNoInteractions(repo);
    }

    // TODO 3 : test duplicateNameIsBusinessConflict (Thử thách 3 của lab)
    // - stub: repo.namesTaken.add("Hành Động")
    // - assertThrows(ResourceConflictException.class, () -> svc.createGenre("Hành Động")); verifyNeverSave(repo)
    // @STUB
    static void duplicateNameIsBusinessConflict(GenreService svc, MockGenreRepository repo) {
        repo.namesTaken.add("Hành Động");
        assertThrows(ResourceConflictException.class, () -> svc.createGenre("Hành Động"));
        verifyNeverSave(repo);
    }

    // ----- "JUnit runner" (đã viết sẵn): chạy 3 test trên từng bản cài đặt, mỗi test có repository mới -----
    interface Factory { GenreService create(MockGenreRepository r); }
    interface Test { void run(GenreService s, MockGenreRepository r); }
    static String runAll(Factory f) {
        List<Test> tests = List.of(GenreServiceTestExam::resolvesVietnameseNameToSlug, GenreServiceTestExam::blankNameStopsBeforeRepository,
                GenreServiceTestExam::duplicateNameIsBusinessConflict);
        List<String> out = new ArrayList<>();
        for (Test t : tests) {
            MockGenreRepository repo = new MockGenreRepository();
            try { t.run(f.create(repo), repo); out.add("PASS"); } catch (Throwable e) { out.add("FAIL"); }
        }
        return out.toString();
    }
    public static void main(String[] args) {
        System.out.println("1 bản ĐÚNG                     -> " + runAll(GenreServiceTestExam::correct));
        System.out.println("2 BUG không bỏ dấu              -> " + runAll(GenreServiceTestExam::bugNoAccentRemoval));
        System.out.println("3 BUG chạm repo trước kiểm tra  -> " + runAll(GenreServiceTestExam::bugRepositoryBeforeValidation));
        System.out.println("4 BUG lưu trước kiểm trùng      -> " + runAll(GenreServiceTestExam::bugSaveBeforeCheck));
    }
}
