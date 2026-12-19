import java.util.concurrent.CountDownLatch;

// 50 потоков бронируют одно и то же место, раунд повторяется много раз
public class RaceConditionTest {
    public static void main(String[] args) throws InterruptedException {
        final int THREADS = 50;
        final int ROUNDS = 200;
        int correct = 0;
        for (int r = 1; r <= ROUNDS; r++) {
            if (runRound(THREADS, r)) {
                correct++;
            }
        }
        System.out.println("Раундов: " + ROUNDS + ", потоков в каждом: " + THREADS);
        System.out.println("Без двойной продажи: " + correct + " из " + ROUNDS);
        if (correct == ROUNDS) {
            System.out.println("Тест пройден: в каждом раунде ровно 1 успех и " + (THREADS - 1) + " отказов");
        } else {
            System.out.println("Тест не пройден");
        }
    }

    private static boolean runRound(int threadsCount, int round) throws InterruptedException {
        CinemaHall hall = new CinemaHall(5, 10);
        CountDownLatch startLatch = new CountDownLatch(1);
        Thread[] threads = new Thread[threadsCount];
        for (int i = 0; i < threadsCount; i++) {
            threads[i] = new Thread(() -> {
                try {
                    startLatch.await();
                } catch (InterruptedException e) {
                    return;
                }
                hall.tryReserve(2, new int[]{5});
            });
            threads[i].start();
        }
        startLatch.countDown();
        for (Thread t : threads) {
            t.join();
        }
        int success = hall.getSuccessfulReservations();
        int failed = hall.getFailedReservations();
        if (success == 1 && failed == threadsCount - 1) {
            return true;
        }
        System.out.println("Раунд " + round + ": успехов " + success + ", отказов " + failed);
        return false;
    }
}
