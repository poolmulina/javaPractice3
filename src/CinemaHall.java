import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

public class CinemaHall implements ITicketService {
    private final int rows;
    private final int seatsPerRow;
    private final SeatStatus[][] hall;
    private final long startTime;

    private final AtomicInteger successfulReservations = new AtomicInteger(0);
    private final AtomicInteger failedReservations = new AtomicInteger(0);
    private final AtomicInteger cancelledReservations = new AtomicInteger(0);
    private final AtomicInteger soldTickets = new AtomicInteger(0);

    private final ConcurrentLinkedQueue<String> events = new ConcurrentLinkedQueue<>();

    public CinemaHall(int rows, int seatsPerRow) {
        this.rows = rows;
        this.seatsPerRow = seatsPerRow;
        this.hall = new SeatStatus[rows][seatsPerRow];
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < seatsPerRow; j++) {
                hall[i][j] = SeatStatus.FREE;
            }
        }
        this.startTime = System.currentTimeMillis();
    }

    private boolean allHaveStatus(int row, int[] seats, SeatStatus status) {
        if (row < 0 || row >= rows) {
            return false;
        }
        for (int s : seats) {
            if (s < 0 || s >= seatsPerRow || hall[row][s] != status) {
                return false;
            }
        }
        return true;
    }

    @Override
    public synchronized boolean tryReserve(int row, int[] seats) {
        if (!allHaveStatus(row, seats, SeatStatus.FREE)) {
            failedReservations.incrementAndGet();
            return false;
        }
        for (int s : seats) {
            hall[row][s] = SeatStatus.RESERVED;
        }
        successfulReservations.incrementAndGet();
        events.add("Бронь: ряд " + (row + 1) + ", места " + seatsToString(seats));
        return true;
    }

    @Override
    public synchronized void confirmPayment(int row, int[] seats) {
        if (allHaveStatus(row, seats, SeatStatus.RESERVED)) {
            for (int s : seats) {
                hall[row][s] = SeatStatus.SOLD;
            }
            soldTickets.addAndGet(seats.length);
            events.add("Оплата: ряд " + (row + 1) + ", места " + seatsToString(seats));
        }
    }

    @Override
    public synchronized void release(int row, int[] seats) {
        if (allHaveStatus(row, seats, SeatStatus.RESERVED)) {
            for (int s : seats) {
                hall[row][s] = SeatStatus.FREE;
            }
            cancelledReservations.incrementAndGet();
            events.add("Бронь снята: ряд " + (row + 1) + ", места " + seatsToString(seats));
        }
    }

    @Override
    public synchronized boolean isStillReserved(int row, int[] seats) {
        return allHaveStatus(row, seats, SeatStatus.RESERVED);
    }

    @Override
    public synchronized void printHall() {
        StringBuilder sb = new StringBuilder();
        sb.append("---- Экран ----\n");
        sb.append("       ");
        for (int j = 0; j < seatsPerRow; j++) {
            sb.append(String.format("%2d ", j + 1));
        }
        sb.append("\n");
        for (int i = 0; i < rows; i++) {
            sb.append("Ряд ").append(i + 1).append(": ");
            for (int j = 0; j < seatsPerRow; j++) {
                if (hall[i][j] == SeatStatus.FREE) {
                    sb.append("[ ]");
                } else if (hall[i][j] == SeatStatus.RESERVED) {
                    sb.append("[R]");
                } else {
                    sb.append("[X]");
                }
            }
            sb.append("\n");
        }
        System.out.println(sb);
    }

    @Override
    public void saveStatisticsToFile(String filename) {
        long time = System.currentTimeMillis() - startTime;
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("Всего мест: " + (rows * seatsPerRow));
            writer.println("Успешных броней: " + successfulReservations.get());
            writer.println("Неудачных попыток: " + failedReservations.get());
            writer.println("Отменённых броней: " + cancelledReservations.get());
            writer.println("Куплено билетов: " + soldTickets.get());
            writer.println("Время работы симуляции: " + time + " мс");
        } catch (IOException e) {
            System.out.println("Ошибка записи статистики: " + e.getMessage());
        }
    }

    public synchronized SeatStatus getSeatStatus(int row, int seat) {
        return hall[row][seat];
    }

    public synchronized int countSeats(SeatStatus status) {
        int count = 0;
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < seatsPerRow; j++) {
                if (hall[i][j] == status) {
                    count++;
                }
            }
        }
        return count;
    }

    public String pollEvent() {
        return events.poll();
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

    public int getSuccessfulReservations() { return successfulReservations.get(); }
    public int getFailedReservations() { return failedReservations.get(); }
    public int getCancelledReservations() { return cancelledReservations.get(); }
    public int getSoldTickets() { return soldTickets.get(); }
}
