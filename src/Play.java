import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class Play {
    private static final int ROWS = 5;
    private static final int SEATS_PER_ROW = 10;
    private static final long HOLD_MS = 15_000;

    private final CinemaHall hall = new CinemaHall(ROWS, SEATS_PER_ROW);
    private final Scanner scanner = new Scanner(System.in);
    private final List<Booking> bookings = new ArrayList<>();
    private final List<String> history = Collections.synchronizedList(new ArrayList<>());
    private int nextId = 1;

    private static class Booking {
        int id;
        int row;
        int[] seats;
        long createdAt;
        String state;
        Thread watcher;
    }

    public static void main(String[] args) {
        new Play().start();
    }

    private void start() {
        prefillHall();
        System.out.println("БРОНИРОВАНИЕ БИЛЕТОВ В КИНО");
        System.out.println("Бронь действует 15 секунд, потом слетает, если не оплатить.");

        while (true) {
            System.out.println();
            System.out.println("1 - показать зал");
            System.out.println("2 - забронировать места");
            System.out.println("3 - оплатить бронь");
            System.out.println("4 - снять бронь");
            System.out.println("5 - мои брони");
            System.out.println("6 - история действий");
            System.out.println("7 - гонка потоков за одно место");
            System.out.println("8 - статистика");
            System.out.println("0 - выход");
            int choice = readInt("Выберите пункт: ", 0, 8);

            if (choice == 1) {
                showHall();
            } else if (choice == 2) {
                reserve();
            } else if (choice == 3) {
                pay();
            } else if (choice == 4) {
                cancel();
            } else if (choice == 5) {
                showBookings();
            } else if (choice == 6) {
                showHistory();
            } else if (choice == 7) {
                raceDemo();
            } else if (choice == 8) {
                showStatistics();
            } else {
                hall.saveStatisticsToFile("statistics.txt");
                System.out.println("Статистика записана в statistics.txt. До свидания!");
                return;
            }
        }
    }

    private void prefillHall() {
        sell(0, 0, 3);
        sell(1, 4, 2);
        sell(2, 7, 1);
        sell(3, 0, 2);
        sell(4, 9, 1);
        int[] other = {2, 3};
        if (hall.tryReserve(2, other)) {
            startHoldTimer(2, other, "другой покупатель");
        }
    }

    private void sell(int row, int first, int count) {
        int[] seats = new int[count];
        for (int i = 0; i < count; i++) {
            seats[i] = first + i;
        }
        hall.tryReserve(row, seats);
        hall.confirmPayment(row, seats);
        history.add("Продано: ряд " + (row + 1) + ", места " + seatsToString(seats));
    }

    private void startHoldTimer(int row, int[] seats, String who) {
        Thread t = new Thread(() -> {
            new ReservationTimer(hall, row, seats, HOLD_MS).run();
            history.add("Снято по таймеру (" + who + "): ряд " + (row + 1) + ", места " + seatsToString(seats));
        });
        t.setDaemon(true);
        t.start();
    }

    private void showHall() {
        hall.printHall();
        System.out.println("[ ] - свободно, [R] - забронировано, [X] - продано");
    }

    private void reserve() {
        while (true) {
            showHall();
            int row = readInt("Ряд (1-" + ROWS + ", 0 - назад): ", 0, ROWS);
            if (row == 0) {
                return;
            }
            row--;
            int first = readInt("Первое место (1-" + SEATS_PER_ROW + ", 0 - назад): ", 0, SEATS_PER_ROW);
            if (first == 0) {
                return;
            }
            first--;
            int count = readInt("Сколько мест подряд (1-4): ", 1, 4);

            if (first + count > SEATS_PER_ROW) {
                System.out.println("Места выходят за пределы ряда. Попробуйте ещё раз.");
                continue;
            }
            int[] seats = new int[count];
            for (int i = 0; i < count; i++) {
                seats[i] = first + i;
            }

            if (hall.tryReserve(row, seats)) {
                Booking b = new Booking();
                b.id = nextId++;
                b.row = row;
                b.seats = seats;
                b.createdAt = System.currentTimeMillis();
                b.state = "PENDING";
                bookings.add(b);
                startWatcher(b);
                history.add("Бронь №" + b.id + ": ряд " + (row + 1) + ", места " + seatsToString(seats));
                System.out.println("Бронь №" + b.id + " создана: ряд " + (row + 1) + ", места "
                        + seatsToString(seats) + ". Оплатите в течение 15 секунд!");
                return;
            }
            System.out.println("ВНИМАНИЕ: бронь не удалась, не все места свободны:");
            for (int s : seats) {
                SeatStatus status = hall.getSeatStatus(row, s);
                if (status != SeatStatus.FREE) {
                    System.out.println("  ряд " + (row + 1) + ", место " + (s + 1) + " - " + statusName(status));
                }
            }
            history.add("Отказ: ряд " + (row + 1) + ", места " + seatsToString(seats) + " - занято");
        }
    }

    private void startWatcher(Booking b) {
        Thread t = new Thread(() -> {
            new ReservationTimer(hall, b.row, b.seats, HOLD_MS).run();
            synchronized (b) {
                if (b.state.equals("PENDING")) {
                    b.state = "EXPIRED";
                    history.add("Бронь №" + b.id + " слетела по таймеру: ряд "
                            + (b.row + 1) + ", места " + seatsToString(b.seats));
                    System.out.println();
                    System.out.println(">>> Бронь №" + b.id + " (ряд " + (b.row + 1) + ", места "
                            + seatsToString(b.seats) + ") слетела: оплата не поступила за 15 сек");
                }
            }
        });
        t.setDaemon(true);
        b.watcher = t;
        t.start();
    }

    private void pay() {
        Booking b = chooseBooking();
        if (b == null) {
            return;
        }
        synchronized (b) {
            if (!b.state.equals("PENDING")) {
                System.out.println("Эта бронь уже не активна (" + stateName(b.state) + ").");
                return;
            }
            if (!hall.isStillReserved(b.row, b.seats)) {
                b.state = "EXPIRED";
                history.add("Отказ в оплате №" + b.id + ": бронь уже слетела");
                System.out.println("Бронь слетела, оплатить уже нельзя");
                return;
            }
            hall.confirmPayment(b.row, b.seats);
            if (allSold(b)) {
                b.state = "PAID";
                b.watcher.interrupt();
                history.add("Оплата №" + b.id + ": ряд " + (b.row + 1) + ", места " + seatsToString(b.seats));
                System.out.println("Оплата прошла! Билеты куплены: ряд " + (b.row + 1)
                        + ", места " + seatsToString(b.seats));
            } else {
                b.state = "EXPIRED";
                history.add("Отказ в оплате №" + b.id + ": бронь слетела в момент оплаты");
                System.out.println("Бронь слетела в момент оплаты, билеты не куплены");
            }
        }
    }

    private void cancel() {
        Booking b = chooseBooking();
        if (b == null) {
            return;
        }
        synchronized (b) {
            if (!b.state.equals("PENDING")) {
                System.out.println("Эта бронь уже не активна (" + stateName(b.state) + ")");
                return;
            }
            hall.release(b.row, b.seats);
            b.state = "CANCELLED";
            b.watcher.interrupt(); // старый таймер больше не нужен
            history.add("Отмена №" + b.id + ": ряд " + (b.row + 1) + ", места " + seatsToString(b.seats));
            System.out.println("Бронь №" + b.id + " снята, места свободны");
        }
    }

    private void showBookings() {
        if (bookings.isEmpty()) {
            System.out.println("У вас пока нет броней");
            return;
        }
        for (Booking b : bookings) {
            String state;
            synchronized (b) {
                state = b.state;
            }
            String text = "Бронь №" + b.id + ": ряд " + (b.row + 1) + ", места "
                    + seatsToString(b.seats) + " - " + stateName(state);
            if (state.equals("PENDING")) {
                long left = (b.createdAt + HOLD_MS - System.currentTimeMillis()) / 1000;
                if (left < 0) {
                    left = 0;
                }
                text += ", осталось " + left + " сек";
            }
            System.out.println(text);
        }
    }

    private void showHistory() {
        if (history.isEmpty()) {
            System.out.println("Пока ничего не происходило");
            return;
        }
        synchronized (history) {
            for (int i = 0; i < history.size(); i++) {
                System.out.println((i + 1) + ". " + history.get(i));
            }
        }
    }

    private void raceDemo() {
        showHall();
        int rowNumber = readInt("Ряд (1-" + ROWS + ", 0 - назад): ", 0, ROWS);
        if (rowNumber == 0) {
            return;
        }
        int seatNumber = readInt("Место (1-" + SEATS_PER_ROW + ", 0 - назад): ", 0, SEATS_PER_ROW);
        if (seatNumber == 0) {
            return;
        }
        int threadsCount = readInt("Сколько потоков (2-500): ", 2, 500);

        final int row = rowNumber - 1;
        final int[] seats = {seatNumber - 1};
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger(0);
        AtomicInteger fail = new AtomicInteger(0);
        Thread[] threads = new Thread[threadsCount];

        for (int i = 0; i < threadsCount; i++) {
            threads[i] = new Thread(() -> {
                try {
                    startLatch.await();
                } catch (InterruptedException e) {
                    return;
                }
                if (hall.tryReserve(row, seats)) {
                    success.incrementAndGet();
                    startHoldTimer(row, seats, "победитель гонки");
                } else {
                    fail.incrementAndGet();
                }
            });
            threads[i].start();
        }
        startLatch.countDown();
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        System.out.println("Потоков: " + threadsCount + ", успехов: " + success.get() + ", отказов: " + fail.get());
        if (success.get() > 1) {
            System.out.println("ОШИБКА: место продано несколько раз!");
        } else if (success.get() == 1) {
            System.out.println("Место получил ровно один поток, двойной продажи нет.");
            System.out.println("Бронь снимется через 15 секунд.");
        } else {
            System.out.println("Место уже было занято, все потоки получили отказ.");
        }
        history.add("Гонка: ряд " + (row + 1) + ", место " + (seats[0] + 1) + ", потоков " + threadsCount
                + ", успехов " + success.get());
        showHall();
    }

    private void showStatistics() {
        hall.saveStatisticsToFile("statistics.txt");
        try {
            for (String line : Files.readAllLines(Paths.get("statistics.txt"))) {
                System.out.println(line);
            }
        } catch (IOException e) {
            System.out.println("Не удалось прочитать файл статистики: " + e.getMessage());
        }
        System.out.println("(в статистику входят и предзаполненные места)");
    }

    private Booking chooseBooking() {
        if (bookings.isEmpty()) {
            System.out.println("У вас пока нет броней");
            return null;
        }
        showBookings();
        int id = readInt("Номер брони: ", 1, 1_000_000);
        for (Booking b : bookings) {
            if (b.id == id) {
                return b;
            }
        }
        System.out.println("Брони с таким номером нет");
        return null;
    }

    private boolean allSold(Booking b) {
        for (int s : b.seats) {
            if (hall.getSeatStatus(b.row, s) != SeatStatus.SOLD) {
                return false;
            }
        }
        return true;
    }

    private String seatsToString(int[] seats) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < seats.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(seats[i] + 1);
        }
        return sb.toString();
    }

    private String statusName(SeatStatus status) {
        if (status == SeatStatus.FREE) {
            return "свободно";
        } else if (status == SeatStatus.RESERVED) {
            return "забронировано";
        }
        return "продано";
    }

    private String stateName(String state) {
        if (state.equals("PENDING")) {
            return "ждёт оплаты";
        } else if (state.equals("PAID")) {
            return "оплачена";
        } else if (state.equals("EXPIRED")) {
            return "слетела по таймеру";
        }
        return "снята вами";
    }

    private int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            String line = scanner.nextLine().trim();
            try {
                int value = Integer.parseInt(line);
                if (value >= min && value <= max) {
                    return value;
                }
            } catch (NumberFormatException e) {
                // не число, спросим ещё раз
            }
            System.out.println("Введите число от " + min + " до " + max + ".");
        }
    }
}
