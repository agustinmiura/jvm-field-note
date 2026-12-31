# JVM Field Notes

A work-in-progress set of notes on data structures and concurrency, kept next
to the code so the reasoning is easy to follow.

## Ordered forests

[`forest/`](forest) holds a forest represented by preorder node IDs and a
parallel depth array. The filter and its test coverage are not complete yet.

```bash
./gradlew :forest:test
```

## Concurrent TTL cache

[`cache-review/`](cache-review) holds a minimal `ConcurrentHashMap`-based cache
with a 60-second time-to-live and space for review notes.

