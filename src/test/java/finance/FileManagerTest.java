package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import finance.storage.FileManager;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileManagerTest {
    @TempDir
    Path directory;

    @Test
    void missingFileMeansNoUsers() throws IOException {
        assertTrue(new FileManager(directory.resolve("missing/users.dat")).loadUsers().isEmpty());
    }

    @Test
    void restoresWalletsAndBothSidesOfTransferAfterRestart() throws IOException {
        Path file = directory.resolve("data/users.dat");
        FinanceService first = new FinanceService(new FileManager(file));
        first.register("ivan", "pass");
        first.register("maria", "pass");
        first.login("ivan", "pass");
        first.getWallet().addOperation(Operation.Type.INCOME, "Зарплата", new BigDecimal("100"));
        first.getWallet().createCategory("Еда");
        first.getWallet().setBudget("Еда", new BigDecimal("40"));
        first.transfer("maria", new BigDecimal("25"));
        first.saveOnExit();

        FinanceService restarted = new FinanceService(new FileManager(file));
        restarted.login("ivan", "pass");
        assertEquals(new BigDecimal("75.00"), restarted.getWallet().getBalance());
        assertEquals(new BigDecimal("40.00"), restarted.getWallet().getRemainingBudget("Еда"));
        restarted.logout();
        restarted.login("maria", "pass");
        assertEquals(new BigDecimal("25.00"), restarted.getWallet().getIncome(java.util.List.of()));
    }

    @Test
    void corruptFileIsReportedAndNotOverwrittenOnRegistration() throws IOException {
        Path file = directory.resolve("users.dat");
        Files.writeString(file, "broken");
        FinanceService service = new FinanceService(new FileManager(file));
        assertThrows(IOException.class, () -> service.register("ivan", "pass"));
        assertEquals("broken", Files.readString(file));
    }

    @Test
    void rejectsSerializedValuesOfWrongType() throws IOException {
        Path file = directory.resolve("users.dat");
        try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(file))) {
            output.writeObject(Map.of("ivan", "not a user"));
        }
        assertThrows(IOException.class, () -> new FileManager(file).loadUsers());
    }

    @Test
    void emptyDataFileHasReadableError() throws IOException {
        Path file = Files.createFile(directory.resolve("empty.dat"));
        IOException error = assertThrows(IOException.class, () -> new FileManager(file).loadUsers());
        assertTrue(error.getMessage().contains("повреждён"));
    }

    @Test
    void replacesSavedFileAndLeavesNoTemporaryFiles() throws IOException {
        Path file = directory.resolve("users.dat");
        FileManager manager = new FileManager(file);
        manager.saveUsers(Map.of("ivan", new User("ivan", "pass")));
        manager.saveUsers(Map.of("maria", new User("maria", "pass")));
        assertEquals(java.util.Set.of("maria"), manager.loadUsers().keySet());
        try (var files = Files.list(directory)) {
            assertEquals(1, files.count());
        }
    }
}
