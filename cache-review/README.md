Conditions :

* This cache will be used in a highly concurrent app.
* It will have thousands of reads per second.
* It will have hundreds of writes per second.
* It will have tens of concurrent threads.

Verdict :

This cache is not ready for production. The main blockers are:
* expired entries are never removed and there is no maximum size, so the map grows until the pod runs out of memory and restarts;
* there is no cache stampede protection, so many threads can load the same popular key at the same time.

Issues :

The code examples in this review are sketches. They use fields like `ttl`, `timeSource`, `writeOrder` and `maxEntries` that are not all shown in the class snippet. They are not complete classes.

Blockers :

* If the entry is expired it should be removed because it is taking space. There is no maximum size, so the map grows without limit. With hundreds of writes per second, we should have tens of thousands of live entries with a 60s TTL, but without removal the map can grow to millions per day. The heap grows, GC pauses increase, and the pod can die with OutOfMemoryError and restart. This is an outage risk in production.
* We need a maxSize and once the maxSize is reached we are going to evict the oldest element. The evict needs a lock because two threads can peek the same entry and poll different entries:
```
import java.util.concurrent.locks.ReentrantLock

private val evictionLock = ReentrantLock()

/*
Put and getOrLoad add each entry to a writeOrder queue then call evict()
*/
private fun evict() {
    evictionLock.lock()
    try {
        var oldest: Entry<K, V>? = writeOrder.peek() //

        while (oldest != null && (isExpired(oldest) || isOverLimit())) {
            writeOrder.poll()                // take it out of the queue
            cache.remove(oldest.key, oldest) // take it out of the map
            oldest = writeOrder.peek()       // look at the next one
        }
    } finally {
        evictionLock.unlock()
    }
}
private fun isOverLimit(): Boolean = cache.mappingCount() > maxEntries
```
* Cache stampede. When a popular key expires, tens of threads miss at the same time and all run the same database query. This can overload the database. The fix is getOrLoad: compute lets only one thread load the key, while the others wait and reuse the result. The loader runs while holding the compute lock, so a slow database call can block other operations for that key; we should measure it or use Caffeine.
```
fun getOrLoad(key: K, loader: (K) -> V): V {
//returns the key
val cached: V? = get(key)
if (cached != null) {
return cached
}

    //with cache.compute only one thread is going to access it
     val entry: CacheEntry<V>? = cache.compute(key, fun(k: K, current: CacheEntry<V>?): CacheEntry<V> {
        // Another thread may have loaded it while we waited
        if (current != null) {
            val age: Duration = current.writtenAt.elapsedNow()
            if (age < ttl) {
                return current
            }
        }
        val newValue: V = loader(key) //loads the key from the source
        return CacheEntry(newValue, timeSource.markNow())
    })

    if (entry == null) {
        throw IllegalStateException("compute never returns null here")
    }
    return entry.value
}

And how the caller uses it:

val item = cache.getOrLoad(42) { id -> db.load(id) }
```
* The eviction only runs when `put` or `getOrLoad` is called. If there are no writes, expired entries stay forever. We need a periodic cleanup or an on-read removal path.

Important :

* We should not call `System.currentTimeMillis()` directly. The system clock can jump backwards or forwards when the OS corrects the time.
  If it jumps back, expired entries live longer. If it jumps forward, many entries expire at the same time and we can get a cache stampede.
  The fix is to inject a monotonic clock:
```
private val timeSource: TimeSource = TimeSource.Monotonic
```
`TimeSource.Monotonic` works like a stopwatch and never goes back.
Then `CacheEntry` should store a `TimeMark`, not a `Long` timestamp:
```
private data class CacheEntry<V>(val value: V, val writtenAt: TimeMark)
```
`put` and `getOrLoad` should write with `timeSource.markNow()`. `get` should check `writtenAt.elapsedNow() < ttl`, and the check in `getOrLoad` should use the same comparison.
This is also easier to test because the test can inject a fake `TimeSource`.

* We need to do load testing in a staging environment to get the approximation of
  max writes it will get to estimate the max size it will get. We need this because
  we need to understand how big the map will grow and how it could affect the memory consumption of the
  service/app that is using it. Until we do that I propose a starting max size of `maxEntries = 100_000`.
  The current eviction is FIFO (oldest write first), so a hot key can be dropped when the cache is full;
  LRU or Caffeine would be better.

* We need metrics to monitor and have observability in this cache, so we can understand the behaviour under load. The metrics should be relevant to the cache: hits, misses, evictions, load time and size. A generic "requests" counter is not enough.
```
private val cacheRequests = Counter.builder("cache.requests")
.description("Cache requests")
.tag("result", "hit") // "hit" or "miss"
.register(registry)
```

Minor :

* The code
```
fun size(): Int {
  return cache.size
}
```
Is returning an estimate of entries of the concurrent structure and not the exact number and in the current state
is counting the expired entries too. A better option is to use `cache.mappingCount()` and document that it is an estimate and includes expired entries that were not removed yet.

* Do we want to add a clear operation or to remove a key
```
cache.clear()       //clear the map
cache.remove(key)  //remove only a key
```

* We need a constructor like this:
```
class SimpleCache<K, V>(
    private val ttl: Duration = 60.seconds,
    private val timeSource: TimeSource = TimeSource.Monotonic,
)
```
In this way we can create the cache with a different ttl if we need it, and tests can inject a fake time source.
