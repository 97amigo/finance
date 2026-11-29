package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import finance.cli.ConsoleApp;
import finance.storage.FileManager;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConsoleAppTest {
    private static final String SIGN_IN = "register\nivan\npass\nlogin\nivan\npass\n";

    @TempDir
    Path directory;

    @Test
    void recoversFromInvalidCommandsAndValuesAndWritesReport() throws IOException {
        Path report = directory.resolve("reports/report.txt");
        Result result = run("expense\nunknown-command\n" + SIGN_IN
                + "income\nЗарплата\n100,50\nexpense\nЕда\n-5\n"
                + "report\nНет\n\nreport-file\n" + report + "\n\nexit\n");
        assertEquals(0, result.status());
        assertTrue(result.output().contains("Сначала войдите"));
        assertTrue(result.output().contains("Неизвестная команда"));
        assertTrue(result.output().contains("Категория не найдена: Нет"));
        assertTrue(Files.readString(report).contains("Баланс кошелька: 100.50"));
        assertEquals(List.of("Зарплата"), restoredWallet().getCategories());
    }

    @Test
    void eofDuringOperationSavesOnlyCompletedChanges() throws IOException {
        Result result = run(SIGN_IN + "income\nЗарплата\n100\nincome\nНезавершённая\n");
        assertEquals(0, result.status());
        assertTrue(result.output().contains("Ввод завершён. Данные сохранены."));
        assertEquals(new BigDecimal("100.00"), restoredWallet().getBalance());
        assertEquals(List.of("Зарплата"), restoredWallet().getCategories());
    }

    @Test
    void exportsAndImportsWalletFromCli() throws IOException {
        Path snapshot = directory.resolve("snapshot.csv");
        Result result = run(SIGN_IN + "income\nЗарплата\n100\ncategory\nЕда\nbudget\nЕда\n40\n"
                + "category-rename\nЕда\nПродукты\nexport\n" + snapshot
                + "\nexpense\nПродукты\n30\nimport\n" + snapshot + "\nhistory\nreport\n\nexit\n");
        assertEquals(0, result.status());
        assertFalse(result.output().contains("Ошибка:"));
        Wallet wallet = restoredWallet();
        assertEquals(new BigDecimal("100.00"), wallet.getBalance());
        assertEquals(new BigDecimal("40.00"), wallet.getRemainingBudget("Продукты"));
        assertEquals(1, wallet.getOperations().size());
    }

    @Test
    void failedImportDoesNotReplaceCurrentWallet() throws IOException {
        Path invalid = directory.resolve("invalid.csv");
        Files.writeString(invalid, "kind,category,type,amount\nCATEGORY,Новая,,\nOPERATION,Новая,EXPENSE,-1\n");
        Result result = run(SIGN_IN + "income\nЗарплата\n100\nimport\n" + invalid + "\nexit\n");
        assertTrue(result.output().contains("Строка 3:"));
        assertEquals(new BigDecimal("100.00"), restoredWallet().getBalance());
        assertEquals(List.of("Зарплата"), restoredWallet().getCategories());
    }

    @Test
    void emitsWarningsWhenConditionAppearsAndAgainAfterItWasResolved() throws IOException {
        Result result = run(SIGN_IN + "income\nЗарплата\n1000\ncategory\nЕда\nbudget\nЕда\n100\n"
                + "expense\nЕда\n80\nincome\nБонус\n10\nbudget\nЕда\n200\nbudget\nЕда\n100\nexit\n");
        assertEquals(2, result.output().split("Использовано не менее 80%", -1).length - 1);
    }

    @Test
    void transfersBetweenTwoUsersAndShowsRecipientIncome() throws IOException {
        Result result = run("register\nmaria\npass\n" + SIGN_IN + "income\nЗарплата\n100\n"
                + "transfer\nmaria\n25\nlogout\nlogin\nmaria\npass\nreport\n\nexit\n");
        assertEquals(0, result.status());
        assertFalse(result.output().contains("Ошибка:"));
        assertTrue(result.output().contains("Общий доход: 25.00"));
        assertTrue(result.output().contains("Перевод от ivan"));
        assertEquals(new BigDecimal("75.00"), restoredWallet().getBalance());
    }

    private Result run(String input) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        FinanceService service = new FinanceService(new FileManager(directory.resolve("users.dat")));
        ConsoleApp app = new ConsoleApp(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(output, true, StandardCharsets.UTF_8), service);
        int status = app.run();
        return new Result(status, output.toString(StandardCharsets.UTF_8));
    }

    private Wallet restoredWallet() throws IOException {
        FinanceService service = new FinanceService(new FileManager(directory.resolve("users.dat")));
        service.login("ivan", "pass");
        return service.getWallet();
    }

    private record Result(int status, String output) {
    }
}
