import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.concurrent.atomic.AtomicInteger;

public class CinemaHall implements ITicketService {
    private final int rows;            //число рядов
    private final int seatsPerRow;     //число мест в ряду
    private final SeatStatus[][] hall; //матрица со статусами мест 
    private final long startTime;      //момент создания зала

    // Счётчики статистики
    private final AtomicInteger successfulReservations = new AtomicInteger(0); //успешные брони
    private final AtomicInteger failedReservations = new AtomicInteger(0);     //неудачные брони
    private final AtomicInteger cancelledReservations = new AtomicInteger(0);  //отмененые брони
    private final AtomicInteger soldTickets = new AtomicInteger(0);            //проданные билеты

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

    // Проверяет, что все места существуют и имеют нужный статус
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

    // Бронирует все места сразу, которые выбрал пользователь или ни одного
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
        return true;
    }

    // RESERVED->SOLD
    @Override
    public synchronized void confirmPayment(int row, int[] seats) {
        if (allHaveStatus(row, seats, SeatStatus.RESERVED)) {
            for (int s : seats) {
                hall[row][s] = SeatStatus.SOLD;
            }
            soldTickets.addAndGet(seats.length);
        }
    }

    // RESERVED->FREE 
    @Override
    public synchronized void release(int row, int[] seats) {
        if (allHaveStatus(row, seats, SeatStatus.RESERVED)) {
            for (int s : seats) {
                hall[row][s] = SeatStatus.FREE;
            }
            cancelledReservations.incrementAndGet();
        }
    }

    @Override
    public synchronized boolean isStillReserved(int row, int[] seats) {
        return allHaveStatus(row, seats, SeatStatus.RESERVED);
    }

    // [ ] свободно, [R] (reserved), [S] (sold)
    @Override
    public synchronized void printHall() {
        StringBuilder sb = new StringBuilder();
        sb.append("---- Экран ----\n");
        sb.append("       ");
        for (int j = 0; j < seatsPerRow; j++) {
            sb.append(String.format("%2d ", j + 1)); // номера мест над рядами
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
            writer.println("Отменённых (таймаут): " + cancelledReservations.get());
            writer.println("Куплено билетов: " + soldTickets.get());
            writer.println("Время работы симуляции: " + time + " мс");
        } catch (IOException e) {
            System.out.println("Ошибка записи статистики: " + e.getMessage());
        }
    }

    // Статус одного места (нумерация с нуля), нужен для интерактивного режима
    public synchronized SeatStatus getSeatStatus(int row, int seat) {
        return hall[row][seat];
    }

    public int getSuccessfulReservations() { return successfulReservations.get(); }
    public int getFailedReservations() { return failedReservations.get(); }
}