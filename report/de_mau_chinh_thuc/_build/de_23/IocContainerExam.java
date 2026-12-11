import java.util.*;

public class IocContainerExam {
    // ----- mô hình rút gọn của Spring IoC container (đã viết sẵn) -----
    // BeanDefinition: tên bean, kiểu bean cung cấp được (class + interface), có @Primary không, kiểu tham số constructor
    record BeanDefinition(String name, List<String> provides, boolean primary, List<String> constructorParams) { }
    static class NoSuchBeanDefinitionException extends RuntimeException { NoSuchBeanDefinitionException(String m) { super(m); } }
    static class NoUniqueBeanDefinitionException extends RuntimeException { NoUniqueBeanDefinitionException(String m) { super(m); } }
    static class BeanCurrentlyInCreationException extends RuntimeException { BeanCurrentlyInCreationException(String m) { super(m); } }
    static class Bean { final String name; final List<String> deps; Bean(String n, List<String> d) { name = n; deps = d; } public String toString() { return name + deps; } }

    static class Context {
        final List<BeanDefinition> definitions = new ArrayList<>();
        final Map<String, Bean> singletons = new LinkedHashMap<>();     // bean đã tạo (singleton)
        final Deque<String> inCreation = new ArrayDeque<>();            // bean đang tạo dở (theo thứ tự)
        final List<String> creationOrder = new ArrayList<>();
        Context register(String name, String provides, boolean primary, String... params) {
            definitions.add(new BeanDefinition(name, List.of(provides.split(",")), primary, List.of(params))); return this;
        }

        // TODO 1 : resolveCandidate(type) – chọn ĐÚNG MỘT BeanDefinition cho một kiểu phụ thuộc
        // - ứng viên = các definition có provides chứa type (giữ thứ tự đăng ký)
        // - 0 ứng viên -> NoSuchBeanDefinitionException("No qualifying bean of type '" + type + "' available")
        // - 1 ứng viên -> trả nó
        // - nhiều ứng viên: đúng 1 cái primary -> trả nó; ngược lại ->
        //   NoUniqueBeanDefinitionException("No qualifying bean of type '" + type + "' available: expected single matching bean but found "
        //   + số lượng + ": " + tên các ứng viên nối bằng ",")
        // @STUB return null;
        BeanDefinition resolveCandidate(String type) {
            List<BeanDefinition> c = definitions.stream().filter(d -> d.provides().contains(type)).toList();
            if (c.isEmpty()) throw new NoSuchBeanDefinitionException("No qualifying bean of type '" + type + "' available");
            if (c.size() == 1) return c.get(0);
            List<BeanDefinition> p = c.stream().filter(BeanDefinition::primary).toList();
            if (p.size() == 1) return p.get(0);
            throw new NoUniqueBeanDefinitionException("No qualifying bean of type '" + type + "' available: expected single matching bean but found "
                    + c.size() + ": " + String.join(",", c.stream().map(BeanDefinition::name).toList()));
        }

        // TODO 2 : getBean(definition) – constructor injection + singleton + phát hiện vòng phụ thuộc
        // - đã có trong singletons -> trả bean đó (KHÔNG tạo lại)
        // - tên đang nằm trong inCreation -> BeanCurrentlyInCreationException("Requested bean is currently in creation: "
        //       + "Is there an unresolvable circular reference? " + chuỗi inCreation (theo thứ tự) + tên này, nối bằng " -> ")
        // - đưa tên vào cuối inCreation; với MỖI kiểu tham số constructor: dep = getBean(resolveCandidate(kiểu)) và lấy tên dep;
        //   bỏ tên khỏi inCreation; tạo new Bean(name, danh sách tên dep); creationOrder.add(name); lưu singletons; trả bean
        //   (nếu lỗi giữa chừng, lỗi được ném ra ngoài – không cần dọn inCreation)
        // @STUB return null;
        Bean getBean(BeanDefinition d) {
            Bean existing = singletons.get(d.name());
            if (existing != null) return existing;
            if (inCreation.contains(d.name())) {
                List<String> chain = new ArrayList<>(inCreation); chain.add(d.name());
                throw new BeanCurrentlyInCreationException("Requested bean is currently in creation: Is there an unresolvable circular reference? " + String.join(" -> ", chain));
            }
            inCreation.addLast(d.name());
            List<String> deps = new ArrayList<>();
            for (String type : d.constructorParams()) deps.add(getBean(resolveCandidate(type)).name);
            inCreation.removeLast();
            Bean b = new Bean(d.name(), deps);
            creationOrder.add(d.name());
            singletons.put(d.name(), b);
            return b;
        }

        // refresh(): ApplicationContext khởi động – tạo SẴN mọi singleton theo thứ tự đăng ký (đã viết sẵn)
        List<String> refresh() { for (BeanDefinition d : definitions) getBean(d); return creationOrder; }
        Bean getBean(String type) { return getBean(resolveCandidate(type)); }
    }

    // TODO 3 : failureAnalysis(Throwable) – báo cáo "APPLICATION FAILED TO START" như Spring Boot
    // - NoSuchBeanDefinitionException     -> "APPLICATION FAILED TO START: thiếu bean – " + message
    // - NoUniqueBeanDefinitionException   -> "APPLICATION FAILED TO START: nhiều bean cùng kiểu, cần @Primary hoặc @Qualifier – " + message
    // - BeanCurrentlyInCreationException  -> "APPLICATION FAILED TO START: vòng phụ thuộc – " + message
    // - còn lại -> "APPLICATION FAILED TO START: lỗi không xác định"
    // @STUB return null;
    static String failureAnalysis(Throwable t) {
        if (t instanceof NoSuchBeanDefinitionException) return "APPLICATION FAILED TO START: thiếu bean – " + t.getMessage();
        if (t instanceof NoUniqueBeanDefinitionException) return "APPLICATION FAILED TO START: nhiều bean cùng kiểu, cần @Primary hoặc @Qualifier – " + t.getMessage();
        if (t instanceof BeanCurrentlyInCreationException) return "APPLICATION FAILED TO START: vòng phụ thuộc – " + t.getMessage();
        return "APPLICATION FAILED TO START: lỗi không xác định";
    }

    interface Action { Object run(); }
    static void show(String label, Action a) {
        try { System.out.println(label + " -> " + a.run()); } catch (Throwable t) { System.out.println(label + " -> " + failureAnalysis(t)); }
    }
    // Ngữ cảnh giống BookingService: AppConfig.objectMapper() có @Primary (Listing 1), Spring Boot auto-config cũng tạo jacksonObjectMapper
    static Context bookingContext(boolean primaryOnAppConfig) {
        return new Context()
                .register("bookingController", "BookingController", false, "BookingService")
                .register("bookingServiceImpl", "BookingServiceImpl,BookingService", false, "BookingRepository", "ObjectMapper", "SeatLockService")
                .register("seatLockServiceImpl", "SeatLockServiceImpl,SeatLockService", false, "StringRedisTemplate")
                .register("bookingRepository", "BookingRepository", false)
                .register("stringRedisTemplate", "StringRedisTemplate", false)
                .register("objectMapper", "ObjectMapper", primaryOnAppConfig)
                .register("jacksonObjectMapper", "ObjectMapper", false);
    }
    public static void main(String[] args) {
        Context ok = bookingContext(true);
        show("1 khởi động BookingService (có @Primary)", ok::refresh);
        show("2 bookingController nhận gì qua constructor", () -> ok.singletons.get("bookingController") + " ; " + ok.singletons.get("bookingServiceImpl"));
        show("3 getBean(BookingService) 2 lần có cùng 1 đối tượng?", () -> (ok.getBean("BookingService") == ok.getBean("BookingService")) + ", số bean=" + ok.singletons.size());
        show("4 bỏ @Primary ở AppConfig", () -> bookingContext(false).refresh());
        show("5 quên đăng ký StringRedisTemplate", () -> new Context()
                .register("seatLockServiceImpl", "SeatLockServiceImpl,SeatLockService", false, "StringRedisTemplate").refresh());
        show("6 BookingService <-> PaymentClient phụ thuộc vòng", () -> new Context()
                .register("bookingServiceImpl", "BookingService", false, "PaymentClient")
                .register("paymentClient", "PaymentClient", false, "BookingService").refresh());
        show("7 vòng 3 bước A -> B -> C -> A", () -> new Context()
                .register("a", "A", false, "B").register("b", "B", false, "C").register("c", "C", false, "A").refresh());
        show("8 lỗi khác (NullPointerException)", () -> { throw new NullPointerException("x"); });
    }
}
