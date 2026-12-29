import java.io.IOException;
import java.lang.management.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Function;

public class Benchmark {
    static final Random random = new Random(42);

    // long chain, many branches waiting on it, some independent tasks
    static List<Scheduler.Task> generate(int n, int edges) {
        int chain = 500, count = 0;
        List<Set<String>> deps = new ArrayList<>();
        for (int i = 0; i < n; i++) deps.add(new LinkedHashSet<>());
        for (int i = 1; i < n; i++)
            if (i < chain || i % 10 != 0) { deps.get(i).add("T" + Math.min(i - 1, chain - 1)); count++; }
        while (count < edges) {
            int v = chain + random.nextInt(n - chain);
            if (v % 10 != 0 && deps.get(v).add("T" + random.nextInt(v))) count++;
        }
        List<Scheduler.Task> tasks = new ArrayList<>();
        for (int i = 0; i < n; i++)
            tasks.add(new Scheduler.Task("T" + i, "T" + i, 1 + random.nextInt(10), List.copyOf(deps.get(i))));
        Collections.shuffle(tasks, random);
        return tasks;
    }

    // random graph: each task waits for a few random earlier ones, no forced long chain
    static List<Scheduler.Task> scattered(int n, int edges) {
        List<Set<String>> deps = new ArrayList<>();
        for (int i = 0; i < n; i++) deps.add(new LinkedHashSet<>());
        for (int count = 0; count < edges; ) {
            int v = 1 + random.nextInt(n - 1);
            if (deps.get(v).add("T" + random.nextInt(v))) count++;
        }
        List<Scheduler.Task> tasks = new ArrayList<>();
        for (int i = 0; i < n; i++)
            tasks.add(new Scheduler.Task("T" + i, "T" + i, 1 + random.nextInt(10), List.copyOf(deps.get(i))));
        Collections.shuffle(tasks, random);
        return tasks;
    }

    record Run(double ms, double mb, Scheduler.Result result) {}

    static Run measure(Function<List<Scheduler.Task>, Scheduler.Result> method, List<Scheduler.Task> tasks) {
        double ms = 0, mb = 0;
        Scheduler.Result result = null;
        for (int i = 0; i < 5; i++) {
            result = null;
            System.gc();
            var pools = ManagementFactory.getMemoryPoolMXBeans().stream()
                    .filter(p -> p.getType() == MemoryType.HEAP).toList();
            pools.forEach(MemoryPoolMXBean::resetPeakUsage);
            long begin = System.nanoTime();
            result = method.apply(tasks);
            ms += (System.nanoTime() - begin) / 1e6 / 5;
            mb = Math.max(mb, pools.stream().mapToLong(p -> p.getPeakUsage().getUsed()).sum() / 1048576.0);
        }
        return new Run(ms, mb, result);
    }

    static String chart(int[][] sizes, List<double[]> times) {
        double max = times.stream().mapToDouble(t -> Math.max(t[0], t[1])).max().getAsDouble();
        double top = Math.max(100, Math.ceil(max / 100) * 100);
        var svg = new StringBuilder("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 760 420' width='760' height='420' font-family='Segoe UI, Arial, sans-serif' font-size='13' fill='#14213d'>"
                + "<rect width='760' height='420' fill='white'/>"
                + "<text x='24' y='32' font-size='20' font-weight='bold'>Scheduling time: Kahn vs Naive</text>"
                + "<text x='24' y='54' fill='#5b6478'>Long-chain graphs, in milliseconds (lower is better)</text>"
                + "<rect x='536' y='22' width='12' height='12' rx='3' fill='#1d7a5f'/><text x='554' y='33'>Kahn + DP</text>"
                + "<rect x='642' y='22' width='12' height='12' rx='3' fill='#c2452d'/><text x='660' y='33'>Naive</text>");
        for (int i = 0; i <= 4; i++) {
            int y = 340 - i * 60;
            svg.append(String.format(Locale.US, "<line x1='64' y1='%d' x2='736' y2='%d' stroke='#e3e6ee'/><text x='54' y='%d' text-anchor='end' fill='#5b6478'>%.0f</text>",
                    y, y, y + 4, top * i / 4));
        }
        for (int i = 0; i < sizes.length; i++) {
            int left = 64 + i * 134;
            for (int m = 0; m < 2; m++) {
                double h = times.get(i)[m] / top * 240;
                int x = left + 23 + m * 46;
                svg.append(String.format(Locale.US, "<rect x='%d' y='%.1f' width='42' height='%.1f' rx='3' fill='%s'/><text x='%d' y='%.1f' text-anchor='middle' font-weight='bold'>%.0f</text>",
                        x, 340 - h, h, m == 0 ? "#1d7a5f" : "#c2452d", x + 21, 333 - h, times.get(i)[m]));
            }
            svg.append(String.format(Locale.US, "<text x='%d' y='364' text-anchor='middle' font-weight='bold'>%,d tasks</text><text x='%d' y='383' text-anchor='middle' fill='#5b6478'>%,d links</text>",
                    left + 67, sizes[i][0], left + 67, sizes[i][1]));
        }
        return svg.append("</svg>").toString();
    }

    public static void main(String[] args) throws IOException {
        int[][] sizes = {{1000, 3000}, {5000, 15000}, {10000, 50000}, {50000, 200000}, {100000, 500000}};
        var table = new StringBuilder("| Tasks | Dependencies | Kahn ms | Naive ms | Kahn MB | Naive MB | Naive task checks | Naive edge checks | Total time | Same answer | Cycle found |\n|--|--|--|--|--|--|--|--|--|--|--|\n");
        List<double[]> times = new ArrayList<>();
        var paths = new StringBuilder();
        for (int[] s : sizes) {
            var tasks = generate(s[0], s[1]);
            var k = measure(Scheduler::kahn, tasks);
            var n = measure(Scheduler::naive, tasks);
            var cyclic = new ArrayList<>(tasks);
            for (int i = 0; i < cyclic.size(); i++)
                if (cyclic.get(i).id().equals("T0")) cyclic.set(i, new Scheduler.Task("T0", "T0", 1, List.of("T499")));
            boolean cycle = !Scheduler.kahn(cyclic).valid && !Scheduler.naive(cyclic).valid;
            String row = String.format("| %d | %d | %.1f | %.1f | %.0f | %.0f | %d | %d | %d | %b | %b |",
                    s[0], s[1], k.ms(), n.ms(), k.mb(), n.mb(), n.result().taskChecks, n.result().edgeChecks,
                    k.result().total, Arrays.equals(k.result().finish, n.result().finish), cycle);
            System.out.println(row);
            table.append(row).append('\n');
            times.add(new double[]{k.ms(), n.ms()});
            paths.append(s[0]).append(" tasks: ")
                 .append(String.join(" -> ", k.result().path.stream().map(i -> tasks.get(i).id()).toList())).append('\n');
        }
        String svg = chart(sizes, times);
        table.append("\n## Random graphs (no forced chain)\n\n| Tasks | Dependencies | Kahn ms | Naive ms | Same answer |\n|--|--|--|--|--|\n");
        for (int[] s : sizes) {
            var tasks = scattered(s[0], s[1]);
            var k = measure(Scheduler::kahn, tasks);
            var n = measure(Scheduler::naive, tasks);
            String row = String.format("| %d | %d | %.1f | %.1f | %b |", s[0], s[1], k.ms(), n.ms(),
                    Arrays.equals(k.result().finish, n.result().finish));
            System.out.println(row);
            table.append(row).append('\n');
        }
        Files.writeString(Path.of("chart.svg"), svg);
        Files.writeString(Path.of("RESULTS.md"), "# Benchmark results (average of 5 runs, peak heap memory)\n\n" + table);
        Files.writeString(Path.of("critical-paths.txt"), paths);
    }
}
