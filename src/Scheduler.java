import java.util.*;

public class Scheduler {
    public record Task(String id, String name, long days, List<String> deps) {}

    public static class Result {
        boolean valid = true;
        List<Integer> order = new ArrayList<>(), path = new ArrayList<>();
        long[] start, finish, slack;
        long total, taskChecks, edgeChecks;
        List<Integer> cycle;
    }

    // Turns each prerequisite id into the task's position in the list
    static int[][] links(List<Task> tasks) {
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < tasks.size(); i++)
            if (index.put(tasks.get(i).id(), i) != null)
                throw new IllegalArgumentException("Repeated id: " + tasks.get(i).id());
        int[][] deps = new int[tasks.size()][];
        for (int i = 0; i < deps.length; i++) {
            List<String> d = tasks.get(i).deps();
            deps[i] = new int[d.size()];
            for (int k = 0; k < d.size(); k++) {
                Integer j = index.get(d.get(k));
                if (j == null) throw new IllegalArgumentException("Unknown prerequisite: " + d.get(k));
                deps[i][k] = j;
            }
        }
        return deps;
    }

    static Result empty(int n) {
        Result r = new Result();
        r.start = new long[n];
        r.finish = new long[n];
        r.slack = new long[n];
        return r;
    }

    // Kahn's topological sort + dynamic programming: O(V + E)
    public static Result kahn(List<Task> tasks) {
        int n = tasks.size();
        int[][] deps = links(tasks);
        Result r = empty(n);
        int[] waiting = new int[n], parent = new int[n];
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            parent[i] = -1;
            waiting[i] = deps[i].length;
            for (int d : deps[i]) next.get(d).add(i);
            if (waiting[i] == 0) r.order.add(i);
        }
        for (int head = 0; head < r.order.size(); head++) {   // the list works as a queue
            int u = r.order.get(head);
            r.finish[u] = r.start[u] + tasks.get(u).days();
            for (int v : next.get(u)) {
                if (r.finish[u] > r.start[v]) { r.start[v] = r.finish[u]; parent[v] = u; }
                if (--waiting[v] == 0) r.order.add(v);
            }
        }
        if (r.order.size() < n) {   // some tasks never became free: there is a cycle
            r.valid = false;
            int cur = 0;
            while (waiting[cur] == 0) cur++;
            Map<Integer, Integer> seen = new HashMap<>();
            List<Integer> walk = new ArrayList<>();
            while (!seen.containsKey(cur)) {
                seen.put(cur, walk.size());
                walk.add(cur);
                for (int d : deps[cur]) if (waiting[d] > 0) { cur = d; break; }
            }
            r.cycle = walk.subList(seen.get(cur), walk.size());
            return r;
        }
        int end = -1;
        for (int i = 0; i < n; i++) if (end < 0 || r.finish[i] > r.total) { r.total = r.finish[i]; end = i; }
        for (int c = end; c >= 0; c = parent[c]) r.path.add(c);
        Collections.reverse(r.path);

        // slack = how long a task can slip without delaying the project
        long[] latest = new long[n];
        Arrays.fill(latest, r.total);
        for (int k = n - 1; k >= 0; k--) {
            int u = r.order.get(k);
            for (int v : next.get(u)) latest[u] = Math.min(latest[u], latest[v] - tasks.get(v).days());
            r.slack[u] = latest[u] - r.finish[u];
        }
        return r;
    }

    // Every longest chain (ties included), at most "limit" of them
    public static List<List<Integer>> criticalPaths(List<Task> tasks, Result r, int limit) {
        int[][] deps = links(tasks);
        Deque<List<Integer>> open = new ArrayDeque<>();
        for (int i = tasks.size() - 1; i >= 0; i--)
            if (r.finish[i] == r.total && r.slack[i] == 0) {
                boolean last = true;
                for (int j : r.order)   // a zero-day task after it extends the chain
                    if (tasks.get(j).days() == 0 && r.finish[j] == r.total
                            && tasks.get(j).deps().contains(tasks.get(i).id())) { last = false; break; }
                if (last) open.push(List.of(i));
            }
        List<List<Integer>> found = new ArrayList<>();
        while (!open.isEmpty() && found.size() < limit) {
            List<Integer> chain = open.pop();
            int first = chain.get(0);
            boolean extended = false;
            for (int d : deps[first])
                if (r.finish[d] == r.start[first] && r.slack[d] == 0) {
                    List<Integer> longer = new ArrayList<>(List.of(d));
                    longer.addAll(chain);
                    open.push(longer);
                    extended = true;
                }
            if (!extended) found.add(chain);
        }
        return found;
    }

    // Plan for a limited team, one person per task. Free people take the most urgent
    // ready task first. This is a good rule of thumb, not always the shortest plan.
    public static long[] startsWithTeam(List<Task> tasks, Result r, int people) {
        if (people < 1) throw new IllegalArgumentException("People must be 1 or more");
        int n = tasks.size();
        int[][] deps = links(tasks);
        int[] waiting = new int[n];
        List<List<Integer>> next = new ArrayList<>();
        for (int i = 0; i < n; i++) next.add(new ArrayList<>());
        for (int i = 0; i < n; i++) {
            waiting[i] = deps[i].length;
            for (int d : deps[i]) next.get(d).add(i);
        }
        long[] start = new long[n];
        Comparator<Integer> urgent = Comparator.comparingLong(i -> r.finish[i] + r.slack[i] - tasks.get(i).days());
        var ready = new PriorityQueue<Integer>(urgent.thenComparingInt(i -> i));
        var running = new PriorityQueue<long[]>(Comparator.comparingLong(a -> a[0]));
        for (int i = 0; i < n; i++) if (waiting[i] == 0) ready.add(i);
        long now = 0;
        while (!ready.isEmpty() || !running.isEmpty()) {
            while (!ready.isEmpty() && running.size() < people) {
                int u = ready.poll();
                start[u] = now;
                running.add(new long[]{now + tasks.get(u).days(), u});
            }
            now = running.peek()[0];
            while (!running.isEmpty() && running.peek()[0] == now)
                for (int v : next.get((int) running.poll()[1]))
                    if (--waiting[v] == 0) ready.add(v);
        }
        return start;
    }

    // Slow method: keep scanning every unfinished task
    public static Result naive(List<Task> tasks) {
        int n = tasks.size();
        int[][] deps = links(tasks);
        Result r = empty(n);
        boolean[] done = new boolean[n];
        List<Integer> left = new ArrayList<>();
        for (int i = 0; i < n; i++) left.add(i);
        while (!left.isEmpty()) {
            List<Integer> later = new ArrayList<>();
            for (int i : left) {
                r.taskChecks++;
                boolean ready = true;
                long start = 0;
                for (int d : deps[i]) {
                    r.edgeChecks++;
                    if (!done[d]) { ready = false; break; }
                    start = Math.max(start, r.finish[d]);
                }
                if (!ready) { later.add(i); continue; }
                done[i] = true;
                r.start[i] = start;
                r.finish[i] = start + tasks.get(i).days();
                r.total = Math.max(r.total, r.finish[i]);
                r.order.add(i);
            }
            if (later.size() == left.size()) { r.valid = false; return r; }
            left = later;
        }
        return r;
    }
}
