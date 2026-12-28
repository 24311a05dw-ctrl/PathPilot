import java.util.*;

public class Test {
    static Scheduler.Task t(String id, long days, String... deps) {
        return new Scheduler.Task(id, id, days, List.of(deps));
    }
    static boolean rejects(Runnable action) {
        try { action.run(); return false; } catch (IllegalArgumentException e) { return true; }
    }
    static java.net.http.HttpResponse<String> post(int port, String query, String body) throws Exception {
        var request = java.net.http.HttpRequest.newBuilder(java.net.URI.create("http://localhost:" + port + "/schedule" + query))
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body)).build();
        return java.net.http.HttpClient.newHttpClient().send(request, java.net.http.HttpResponse.BodyHandlers.ofString());
    }
    static void check(String what, boolean ok) {
        if (!ok) throw new AssertionError("FAIL: " + what);
        System.out.println("PASS: " + what);
    }
    public static void main(String[] args) throws Exception {
        var tasks = List.of(t("A",3), t("B",2,"A"), t("C",4,"A"), t("D",2,"B","C"), t("E",3,"C"));
        var k = Scheduler.kahn(tasks);
        check("total time is 10", k.total == 10);
        check("critical path is A C E", k.path.equals(List.of(0, 2, 4)));
        check("B has slack 3", k.slack[1] == 3);
        check("naive gives the same finish times", Arrays.equals(k.finish, Scheduler.naive(tasks).finish));
        var loop = List.of(t("A",2,"C"), t("B",3,"A"), t("C",4,"B"), t("D",1,"A"));
        var c = Scheduler.kahn(loop);
        check("cycle is found, D is not part of it", !c.valid && c.cycle.size() == 3 && !c.cycle.contains(3));
        check("naive finds the cycle", !Scheduler.naive(loop).valid);
        check("empty plan takes 0 days", Scheduler.kahn(List.of()).total == 0);
        check("empty text is rejected", rejects(() -> Server.parse("")));
        check("unknown prerequisite is rejected", rejects(() -> Scheduler.kahn(List.of(t("A",1,"Z")))));
        check("repeated id is rejected", rejects(() -> Scheduler.kahn(List.of(t("A",1), t("A",2)))));
        var tie = List.of(t("A",1), t("B",2,"A"), t("C",2,"A"), t("D",1,"B","C"));
        check("both tied paths are listed", Scheduler.criticalPaths(tie, Scheduler.kahn(tie), 10).size() == 2);
        var two = List.of(t("A",2), t("B",2));
        check("one person does tasks in turn", Arrays.equals(Scheduler.startsWithTeam(two, Scheduler.kahn(two), 1), new long[]{0, 2}));
        check("two people work together", Arrays.equals(Scheduler.startsWithTeam(two, Scheduler.kahn(two), 2), new long[]{0, 0}));
        var server = Server.start(0);
        try {
            var ok = post(server.getAddress().getPort(), "", "A,Design,3,");
            check("server returns a plan", ok.statusCode() == 200 && ok.body().contains("\"total\":3"));
            check("server rejects a bad line", post(server.getAddress().getPort(), "", "hello").statusCode() == 400);
            check("server rejects too much input", post(server.getAddress().getPort(), "", "A," + "x".repeat(100_000) + ",1,").statusCode() == 400);
            check("server rejects a bad people value", post(server.getAddress().getPort(), "?people=x", "A,a,1,").statusCode() == 400);
        } finally {
            server.stop(0);
        }
    }
}
