# Benchmark results (average of 5 runs, peak heap memory)

| Tasks | Dependencies | Kahn ms | Naive ms | Kahn MB | Naive MB | Naive task checks | Naive edge checks | Total time | Same answer | Cycle found |
|--|--|--|--|--|--|--|--|--|--|--|
| 1000 | 3000 | 5.0 | 12.4 | 3 | 7 | 179355 | 182363 | 2774 | true | true |
| 5000 | 15000 | 7.0 | 104.6 | 5 | 21 | 1137359 | 1161970 | 2866 | true | true |
| 10000 | 50000 | 15.9 | 62.5 | 12 | 24 | 2412907 | 2585795 | 3022 | true | true |
| 50000 | 200000 | 83.3 | 171.4 | 36 | 45 | 11668400 | 12483600 | 2940 | true | true |
| 100000 | 500000 | 132.5 | 399.0 | 80 | 99 | 24609745 | 27607554 | 3154 | true | true |

## Random graphs (no forced chain)

| Tasks | Dependencies | Kahn ms | Naive ms | Same answer |
|--|--|--|--|--|
| 1000 | 3000 | 0.3 | 0.4 | true |
| 5000 | 15000 | 1.9 | 2.5 | true |
| 10000 | 50000 | 7.0 | 9.4 | true |
| 50000 | 200000 | 35.8 | 52.8 | true |
| 100000 | 500000 | 146.9 | 157.0 | true |
