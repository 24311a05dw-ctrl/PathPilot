# PathPilot

**Know your finish date before you start.**

PathPilot is a project planner built in Java for the TaskFlow problem statement. Give it tasks, durations and prerequisites, and it works out what to do first, how long the project takes and which tasks must not be late.

## Screenshots

### Summary
![Summary](summary.png)

### Route Map
![Route Map](route-map.png)

### Calendar
![Calendar](calendar.png)

### Delay Check
![Delay Check](delay-check.png)

## Features
- Execution order, start and finish times, slack and total duration
- Critical paths, including ties (up to 10)
- Circular dependency detection, naming the tasks in the loop
- Optional team size limit
- Start date and weekend skipping (holidays are not handled)
- Summary, Route Map, Calendar and Delay Check ("what if this task takes longer?") views
- Example plans, your own plans saved in the browser, and dark mode

## Tech stack
- Java, using the JDK's built-in HTTP server
- A single HTML page with plain CSS and JavaScript
- No external libraries

## Getting started
You need JDK 17 or later. Run these from the project root:

```
javac -encoding UTF-8 -d out src/*.java
java -cp out Server
```

Then open http://localhost:8080. Set the `PORT` environment variable to use another port.

### With Docker
```
docker build -t pathpilot .
docker run -p 8080:8080 pathpilot
```

## API
`POST /schedule` with one task per line: `id,name,days,prerequisites`. Separate prerequisite ids with spaces. Days must be a whole number.

```
printf 'A,Design,3,\nB,Backend,4,A\nC,Testing,2,B' | curl -X POST http://localhost:8080/schedule --data-binary @-
```

Add `?people=2` to limit the team size. The request body can be at most 100,000 bytes.

## Algorithm
Kahn's topological sort with dynamic programming:

- `ES = max(EF of prerequisites)`
- `EF = ES + duration`

It visits each task and dependency a fixed number of times and finds cycles in the same run.

| Method | Time | Extra space |
|--|--|--|
| Naive repeated scanning | O(V × (V + E)) worst case | O(V + E) |
| Kahn + DP | O(V + E) | O(V + E) |

The trade-off is that Kahn's method stores an extra list of dependents for each task.

With a team limit, free people take the most urgent ready task first, one person per task. This is a heuristic, so it may not give the shortest possible plan.

## Tests and benchmark
After compiling:

```
java -cp out Test
java -cp out Benchmark
```

`Benchmark` rewrites `RESULTS.md`, `chart.svg` and `critical-paths.txt`. It compares both methods on long-chain graphs (shown below) and random graphs. Full numbers are in [RESULTS.md](RESULTS.md).

![Benchmark chart](chart.svg)

## Project structure
```
src/Scheduler.java   scheduling algorithms
src/Server.java      web server and API
src/Test.java        tests
src/Benchmark.java   performance comparison
web/index.html       user interface
Dockerfile           container setup
```
