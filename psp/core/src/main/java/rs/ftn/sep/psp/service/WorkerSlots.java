package rs.ftn.sep.psp.service;

import java.util.concurrent.Semaphore;
import lombok.extern.slf4j.Slf4j;

@Slf4j
class WorkerSlots {

    private final Semaphore slots;

    WorkerSlots(int size) {
        this.slots = new Semaphore(size);
    }

    int free() {
        return slots.availablePermits();
    }

    void run(Runnable job) {
        slots.acquireUninterruptibly();
        Thread.startVirtualThread(() -> {
            try {
                job.run();
            } catch (RuntimeException e) {
                log.error("Posao u pozadini nije uspeo; ponoviće se u nekom od sledećih krugova", e);
            } finally {
                slots.release();
            }
        });
    }
}
