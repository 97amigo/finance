package finance;

import finance.cli.ConsoleApp;
import finance.storage.FileManager;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        FinanceService service = new FinanceService(new FileManager(Path.of("data/users.dat")));
        int status = new ConsoleApp(System.in, System.out, service).run();
        if (status != 0) {
            System.exit(status);
        }
    }
}
