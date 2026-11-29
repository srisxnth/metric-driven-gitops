package io.cloudcart.fault;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Bounded CPU and memory stress (Table 6.2, T-23). Thread count and allocation are capped in
 * {@link FaultLabProperties}; both are released immediately on reset.
 */
@Component
public class StressWorkers {
    private final FaultLabProperties props;
    private final AtomicBoolean cpuRunning = new AtomicBoolean(false);
    private final List<Thread> threads = new ArrayList<>();
    private volatile List<byte[]> ballast = new ArrayList<>();

    public StressWorkers(FaultLabProperties props) {
        this.props = props;
    }

    public synchronized void apply(FaultMode mode) {
        if (mode == FaultMode.CPU_STRESS) startCpu();
        if (mode == FaultMode.MEMORY_STRESS) allocate();
    }

    public synchronized void stop() {
        cpuRunning.set(false);
        threads.forEach(Thread::interrupt);
        threads.clear();
        ballast = new ArrayList<>();
    }

    public int allocatedMegabytes() { return ballast.size(); }

    public boolean cpuActive() { return cpuRunning.get(); }

    private void startCpu() {
        cpuRunning.set(true);
        for (int i = 0; i < props.cpuThreads(); i++) {
            Thread t = Thread.ofPlatform().daemon().name("fault-cpu-" + i).start(() -> {
                double x = 0;
                while (cpuRunning.get() && !Thread.currentThread().isInterrupted()) {
                    for (int k = 0; k < 100_000; k++) x += Math.sqrt(k) * Math.sin(x);
                }
            });
            threads.add(t);
        }
    }

    private void allocate() {
        List<byte[]> chunks = new ArrayList<>();
        for (int i = 0; i < props.memoryMegabytes(); i++) {
            byte[] chunk = new byte[1024 * 1024];
            for (int j = 0; j < chunk.length; j += 4096) chunk[j] = 1; // touch pages so RSS really grows
            chunks.add(chunk);
        }
        ballast = chunks;
    }
}
