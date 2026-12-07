package park.demo;
import park.model.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.*;

/**
 * Standalone demonstrations for the course modules:
 * collections (M4), IO & exceptions (M5) and concurrency (M6).
 */
public class CourseDemo {
    /** Runs all three module demonstrations. */
    public static void runAll() {
        System.out.println("\n===== COURSE DEMO: Module 4/5/6 + Extra =====");
        m4();
        m5();
        m6();
    }

    /** M4: sorting, maps, a deque used as a stack, TreeSet and streams. */
    private static void m4() {
        System.out.println("\n-- M4 Collections --");
        List<String> list = new ArrayList<>(List.of("b", "a", "c"));
        Collections.sort(list);
        Map<String, Integer> map = new HashMap<>(); map.put("x", 1);
        System.out.println("sort: " + list + ", map: " + map + ", stack: " + new ArrayDeque<>(List.of(1, 2)).pop());
        TreeSet<Integer> ts = new TreeSet<>(List.of(3, 1, 2));
        System.out.println("TreeSet first: " + ts.first() + ", streams: " + list.stream().filter(s -> s.startsWith("a")).collect(Collectors.toList()));
    }

    /** M5: file IO, checked exceptions and String.split behaviour. */
    private static void m5() {
        System.out.println("\n-- M5 IO & Exceptions --");
        try { new Demo(3); } catch (InsufficientStockException e) { System.out.println("Checked ex: " + e.getMessage()); }
        // Real file IO demo: write two lines to a temp file and read them back
        try {
            java.io.File tmp = java.io.File.createTempFile("park-demo-", ".csv");
            try (java.io.PrintWriter w = new java.io.PrintWriter(tmp)) { w.println("a"); w.println("b"); }
            List<String> lines = java.nio.file.Files.readAllLines(tmp.toPath());
            System.out.println("Temp file read: " + lines.size() + " line(s): " + lines);
            tmp.delete();
        } catch (java.io.IOException e) { System.out.println("IO demo failed: " + e.getMessage()); }
        System.out.println("split: " + "a,b,".split(",", -1).length);
    }

    /** M6: thread pool, atomic counter and CountDownLatch. */
    private static void m6() {
        System.out.println("\n-- M6 Concurrency --");
        try {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            pool.submit(() -> { try { Thread.sleep(10); System.out.println("Thread ran"); } catch (Exception ignored) { /* Sleep interruption is harmless in the demo */ } });
            pool.shutdown(); pool.awaitTermination(1, TimeUnit.SECONDS);
            java.util.concurrent.atomic.AtomicInteger ai = new java.util.concurrent.atomic.AtomicInteger(0);
            ai.incrementAndGet(); System.out.println("Atomic: " + ai.get());

            CountDownLatch latch = new CountDownLatch(1);
            new Thread(latch::countDown).start(); latch.await(); System.out.println("Latch passed");
        } catch (Exception e) { System.out.println("Concurrency demo interrupted: " + e.getMessage()); }
    }

    /** Custom checked exception thrown when the demo runs out of stock. */
    static class InsufficientStockException extends Exception {
        public InsufficientStockException(String m) { super(m); }
    }
    /** Demo helper whose constructor throws when demand exceeds stock. */
    static class Demo {
        Demo(int want) throws InsufficientStockException { if (want > 2) throw new InsufficientStockException("out of stock"); }
    }
}
