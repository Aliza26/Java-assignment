import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

class BankStatementBatchProcessor {

    // FIX: was 'private int processedCount = 0;'
    //
    // ROOT CAUSE. 'processedCount++' reads as one statement but compiles to
    // three bytecode operations: read the field, add one, write it back
    // (getfield / iadd / putfield). The sequence is not atomic, so with a pool
    // of 10 threads two of them can interleave:
    //
    //     thread A reads 41
    //     thread B reads 41          <- before A has written
    //     thread A writes 42
    //     thread B writes 42         <- A's increment is lost
    //
    // This is a lost update. It can only ever undercount, never overcount,
    // which matches the reported symptom of "fewer records than were actually
    // processed" precisely.
    //
    // WHY NOT volatile. Marking the field volatile would fix visibility (each
    // thread would see the latest written value) but NOT atomicity - the
    // read-modify-write remains interruptible, so increments would still be
    // lost. volatile is not a substitute for atomicity on a compound
    // operation.
    //
    // WHY AtomicInteger. incrementAndGet() performs the whole read-modify-
    // write as a single compare-and-swap, retrying on contention. It is
    // lock-free and cheaper under contention than wrapping the increment in a
    // synchronized block, which is the other correct option. It also carries
    // volatile read/write semantics, so getProcessedCount() sees the final
    // value from the worker threads without further synchronisation.
  
    private final AtomicInteger processedCount = new AtomicInteger(0);

    public void process(List<StatementRecord> records) {
        ExecutorService executor = Executors.newFixedThreadPool(10);
        for (StatementRecord record : records) {
            executor.submit(() -> {
                processRecord(record);
                // FIX: was 'processedCount++' - a non-atomic read-modify-write
                // that silently lost increments under concurrency. A single
                // atomic compare and swap operation replaces it.
                processedCount.incrementAndGet();
            });
        }
        executor.shutdown();
        try {
            executor.awaitTermination(5, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            // Treat interruption as a failed batch and stop waiting.
        }
    }

    public int getProcessedCount() {
        return processedCount.get();
    }


    private void processRecord(StatementRecord record) {

    }
}


class StatementRecord {

    private final String id;

    StatementRecord(String id) {
        this.id = id;
    }

    String getId() {
        return id;
    }
}
