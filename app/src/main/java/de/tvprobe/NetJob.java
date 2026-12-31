package de.tvprobe;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.ThreadPoolExecutor;
import okhttp3.Call;
import okhttp3.Response;

/** One navigation action may involve several sequential HTTP calls. */
final class NetJob {
    private boolean cancelled;
    private Call current;

    private ThreadPoolExecutor executor;
    private Runnable queued;
    // Remove obsolete grid rows from the shared queue before they tie up a
    // worker. The worker rechecks after dequeue to cover a concurrent cancel.
    synchronized void enqueue(ThreadPoolExecutor pool,Runnable task){
        if(cancelled)return;
        executor=pool;
        queued=()->{
            synchronized(this){
                executor=null;queued=null;
                if(cancelled)return;
            }
            task.run();
        };
        pool.execute(queued);
    }
    synchronized boolean cancelled(){return cancelled;}
    void cancel(){
        Call inFlight;
        synchronized(this){
            cancelled=true;
            if(queued!=null)executor.remove(queued);
            executor=null;queued=null;
            inFlight=current;current=null;
        }
        if(inFlight!=null)inFlight.cancel();
    }
    synchronized void check() throws InterruptedIOException {
        if(cancelled || Thread.currentThread().isInterrupted())
            throw new InterruptedIOException("Abgebrochen");
    }
    Response execute(Call call) throws IOException {
        synchronized(this){check();current=call;}
        // Keep the call reachable until the caller closes the response body.
        return call.execute();
    }
}
