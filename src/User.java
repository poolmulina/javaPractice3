import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;

public class User implements Runnable {
    private static final long TIMER_DELAY_MS = 10_000;

    private final ITicketService service;
    private final ExecutorService timerPool;
    private final CountDownLatch startLatch;
    private final int rows;
    private final int seatsPerRow;
    private final Random random = new Random();

    public User(ITicketService service, ExecutorService timerPool, CountDownLatch startLatch, int rows, int seatsPerRow) {
        this.service = service;
        this.timerPool = timerPool;
        this.startLatch = startLatch;
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
    }

    @Override
    public void run() {
        try {
            startLatch.await();

            int row = random.nextInt(rows);
            int count = 1 + random.nextInt(2);
            int first = random.nextInt(seatsPerRow - count + 1);
            int[] seatNumbers = new int[count];
            for (int i = 0; i < count; i++) {
                seatNumbers[i] = first + i;
            }

            if (!service.tryReserve(row, seatNumbers)) {
                return;
            }

            timerPool.execute(new ReservationTimer(service, row, seatNumbers, TIMER_DELAY_MS));

            Thread.sleep(1000 + random.nextInt(2001));

            if (random.nextInt(100) < 80) {
                service.confirmPayment(row, seatNumbers);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
