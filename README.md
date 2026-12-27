# PathPilot

Built for the TaskFlow problem statement, in Java.

Plans a software release: given tasks, durations and prerequisites, it finds the execution order, start and finish times, critical path, slack and total time, and detects circular dependencies.

## Algorithm
Kahn's topological sort with dynamic programming: `ES = max(EF of prerequisites)`, `EF = ES + duration`. Chosen because it visits each task and dependency a fixed number of times and finds cycles in the same run.

| Method | Time | Extra space |
|--|--|--|
| Naive repeated scanning | O(V × (V + E)) worst case | O(V + E) |
| Kahn + DP | O(V + E) | O(V + E) |

Trade-off: Kahn stores extra lists of dependents.

## Run
```
javac -encoding UTF-8 -d out src/*.java
java -cp out Test
java -cp out Benchmark
java -cp out Server
```

## Benchmark
See [RESULTS.md](RESULTS.md). Two graph shapes are tested: a long chain (hard for the naive method, shown in the chart) and random graphs.

## Team size and dates
With a team limit, free people take the most urgent ready task first. This heuristic may not give the shortest possible plan. Dates are worked out in the page and can skip weekends (not holidays).

![chart](chart.svg)

## Screenshot
![PathPilot](screenshot.png)
