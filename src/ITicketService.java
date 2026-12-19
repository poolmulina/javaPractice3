public interface ITicketService {
    boolean tryReserve(int row, int[] seats); //попытка брони
    void confirmPayment(int row, int[] seats); //подтверждение оплаты
    void release(int row, int[] seats); //освобождение
    boolean isStillReserved(int row, int[] seats); //проверка для таймера
    void printHall(); //вывод матрицы
    void saveStatisticsToFile(String filename); //запись статистики
}