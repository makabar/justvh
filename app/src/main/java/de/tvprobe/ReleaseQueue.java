package de.tvprobe;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/** One serial worker owns detached native players, including across Activity recreation. */
final class ReleaseQueue {
    private final Executor worker;
    private final LongSupplier clock;
    private final AtomicInteger jobs=new AtomicInteger();
    private volatile long resumeAfter;
    ReleaseQueue(Executor worker,LongSupplier clock){this.worker=worker;this.clock=clock;}
    void submit(Runnable job){
        jobs.incrementAndGet();
        worker.execute(()->{
            try{job.run();}
            finally{resumeAfter=clock.getAsLong()+100;jobs.decrementAndGet();}
        });
    }
    long remaining(long now){return jobs.get()>0?50:Math.max(0,resumeAfter-now);}
}
