import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

public class Server {
    // one task per line: id,name,days,prerequisites separated by spaces
    static List<Scheduler.Task> parse(String text) {
        List<Scheduler.Task> tasks = new ArrayList<>();
        for (String line : text.strip().split("\\R")) {
            String[] p = line.split(",", -1);
            if (p.length < 3 || p[0].isBlank() || !p[2].strip().matches("\\d{1,6}"))
                throw new IllegalArgumentException("Write each line as id,name,days,prerequisites. Problem: " + line);
            String deps = p.length > 3 ? p[3].strip() : "";
            tasks.add(new Scheduler.Task(p[0].strip(), p[1].strip(), Long.parseLong(p[2].strip()),
                    deps.isEmpty() ? List.of() : List.of(deps.split("\\s+"))));
        }
        return tasks;
    }

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray())
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < ' ') b.append(' ');
            else b.append(c);
        return b.append('"').toString();
    }

    static String answer(String body, int people) {
        var tasks = parse(body);
        var r = Scheduler.kahn(tasks);
        if (!r.valid)
            return "{\"error\":" + quote("Circular dependency between: " + r.cycle.stream()
                    .map(i -> tasks.get(i).id()).sorted().collect(Collectors.joining(", "))) + "}";
        long[] begin = people > 0 ? Scheduler.startsWithTeam(tasks, r, people) : r.start;
        long planTotal = 0;
        for (int i = 0; i < begin.length; i++) planTotal = Math.max(planTotal, begin[i] + tasks.get(i).days());
        String rows = r.order.stream().map(i -> "{\"id\":" + quote(tasks.get(i).id())
                + ",\"name\":" + quote(tasks.get(i).name()) + ",\"start\":" + r.start[i]
                + ",\"finish\":" + r.finish[i] + ",\"slack\":" + r.slack[i]
                + ",\"planStart\":" + begin[i] + ",\"planFinish\":" + (begin[i] + tasks.get(i).days())
                + "}").collect(Collectors.joining(","));
        String paths = Scheduler.criticalPaths(tasks, r, 10).stream().map(p -> p.stream()
                .map(i -> quote(tasks.get(i).name())).collect(Collectors.joining(",", "[", "]")))
                .collect(Collectors.joining(","));
        return "{\"total\":" + r.total + ",\"planTotal\":" + planTotal + ",\"paths\":[" + paths + "],\"tasks\":[" + rows + "]}";
    }

    static void send(HttpExchange x, int code, String type, byte[] data) throws IOException {
        x.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        x.sendResponseHeaders(code, data.length);
        try (var out = x.getResponseBody()) { out.write(data); }
    }

    static HttpServer start(int port) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", x -> send(x, 200, "text/html", Files.readAllBytes(Path.of("web/index.html"))));
        server.createContext("/schedule", x -> {
            int code = 200;
            String json;
            try {
                byte[] body = x.getRequestBody().readNBytes(100_001);
                if (body.length > 100_000) throw new IllegalArgumentException("Your plan is too large. Please use fewer tasks.");
                if (!x.getRequestMethod().equals("POST")) throw new IllegalArgumentException("Use POST");
                String query = String.valueOf(x.getRequestURI().getQuery());
                if (!query.equals("null") && !query.matches("people=\\d{1,4}"))
                    throw new IllegalArgumentException("People must be a whole number");
                int people = query.equals("null") ? 0 : Integer.parseInt(query.substring(7));
                json = answer(new String(body, StandardCharsets.UTF_8), people);
            } catch (IllegalArgumentException e) {
                code = 400;
                json = "{\"error\":" + quote(e.getMessage()) + "}";
            }
            send(x, code, "application/json", json.getBytes(StandardCharsets.UTF_8));
        });
        server.start();
        return server;
    }

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        start(port);
        System.out.println("Open http://localhost:" + port);
    }
}
