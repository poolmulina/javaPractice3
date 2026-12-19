public class ReservationTimer implements Runnable {
    private final ITicketService service;
    private final int row;
    private final int[] seatNumbers;
    private final long delayMs;

    public ReservationTimer(ITicketService service, int row, int[] seatNumbers, long delayMs) {
        this.service = service;
        this.row = row;
        this.seatNumbers = seatNumbers;
        this.delayMs = delayMs;
    }

    @Override
    public void run() {
        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (service.isStillReserved(row, seatNumbers)) {
            service.release(row, seatNumbers);
        }
    }
}