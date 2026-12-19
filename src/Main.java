import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) throws InterruptedException {
        // java Main play - ручной режим, без аргументов - симуляция
        if (args.length > 0 && args[0].equals("play")) {
            Play.main(args);
        } else {
            runSimulation();
        }
    }

    private static void runSimulation() throws InterruptedException {
        final int ROWS = 5;
        final int SEATS = 10;
        final int USERS = 300;

        long start = System.currentTimeMillis();
        CinemaHall hall = new CinemaHall(ROWS, SEATS);

        System.out.println("АВТОМАТИЧЕСКАЯ СИМУЛЯЦИЯ");
        System.out.println(USERS + " пользователей одновременно пытаются занять места.");
        System.out.println("Каждый выбирает ряд и 1-2 соседних места случайно.");
        System.out.println("После брони 80% оплачивают, остальных снимает таймер (10 сек).");
        System.out.println();

        Thread visualizer = new Thread(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                printEventsAndHall(hall);
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        visualizer.start();

        ExecutorService userPool = Executors.newFixedThreadPool(USERS);
        ExecutorService timerPool = Executors.newCachedThreadPool();
        CountDownLatch startLatch = new CountDownLatch(1);

        for (int i = 0; i < USERS; i++) {
            userPool.execute(new User(hall, timerPool, startLatch, ROWS, SEATS));
        }
        startLatch.countDown();

        userPool.shutdown();
        userPool.awaitTermination(1, TimeUnit.MINUTES);
        timerPool.shutdown();
        timerPool.awaitTermination(1, TimeUnit.MINUTES);

        visualizer.interrupt();
        visualizer.join();

        System.out.println("Итоговый зал:");
        printEventsAndHall(hall);

        int success = hall.getSuccessfulReservations();
        int failed = hall.getFailedReservations();
        int soldSeats = hall.countSeats(SeatStatus.SOLD);
        System.out.println("ИТОГИ");
        System.out.println("Всего попыток: " + (success + failed));
        System.out.println("Успешных броней: " + success);
        System.out.println("Отказов (места заняты): " + failed);
        System.out.println("Снято по таймеру: " + hall.getCancelledReservations());
        System.out.println("Куплено билетов: " + hall.getSoldTickets());
        System.out.println();
        System.out.println("ПРОВЕРКА");
        System.out.println("Продано мест в зале: " + soldSeats + ", билетов в статистике: " + hall.getSoldTickets()
                + (soldSeats == hall.getSoldTickets() ? " - совпадает" : " - НЕ СОВПАДАЕТ"));
        System.out.println("Мест в брони без оплаты: " + hall.countSeats(SeatStatus.RESERVED));

        hall.saveStatisticsToFile("statistics.txt");
        System.out.println("Время работы: " + (System.currentTimeMillis() - start) + " мс");
    }

    private static void printEventsAndHall(CinemaHall hall) {
        boolean hasEvents = false;
        String event;
        while ((event = hall.pollEvent()) != null) {
            System.out.println(">>> " + event);
            hasEvents = true;
        }
        if (!hasEvents) {
            System.out.println(">>> (изменений нет)");
        }
        hall.printHall();
    }
}
