package finance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import finance.cli.ReportFormatter;
import finance.storage.WalletCsv;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WalletCsvTest {
    @TempDir
    Path directory;

    @Test
    void roundTripPreservesCategoriesBudgetsOperationsAndQuotedNames() throws IOException {
        Wallet wallet = new Wallet();
        String category = "Еда, кафе \"У дома\"";
        wallet.createCategory("Без операций");
        wallet.addOperation(Operation.Type.INCOME, "Зарплата", new BigDecimal("1000.10"));
        wallet.addOperation(Operation.Type.EXPENSE, category, new BigDecimal("20.25"));
        wallet.addOperation(Operation.Type.EXPENSE, category, new BigDecimal("20.25"));
        wallet.setBudget(category, new BigDecimal("50"));
        Path file = directory.resolve("nested/wallet.csv");
        WalletCsv.write(file, wallet);
        Wallet restored = WalletCsv.read(file);

        assertEquals(wallet.getCategories(), restored.getCategories());
        assertEquals(wallet.getBudgets(), restored.getBudgets());
        assertEquals(3, restored.getOperations().size());
        assertEquals(category, restored.getOperations().get(1).getCategory());
        assertEquals(ReportFormatter.format(wallet, List.of()), ReportFormatter.format(restored, List.of()));
    }

    @Test
    void emptyWalletCanBeExportedAndImported() throws IOException {
        Path file = directory.resolve("empty.csv");
        WalletCsv.write(file, new Wallet());
        assertTrue(WalletCsv.read(file).getCategories().isEmpty());
    }

    @Test
    void acceptsUtf8BomAndWindowsLineEndings() throws IOException {
        Path file = directory.resolve("windows.csv");
        Files.writeString(file, "\uFEFFkind,category,type,amount\r\nCATEGORY,Еда,,\r\nBUDGET,Еда,,0\r\n",
                StandardCharsets.UTF_8);
        assertEquals(new BigDecimal("0.00"), WalletCsv.read(file).getRemainingBudget("Еда"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "CATEGORY,\"Еда,,", "CATEGORY,\"Еда\"x,,", "CATEGORY,Ед\"а,,", "CATEGORY,Еда,,extra",
            "CATEGORY,Еда,,\nCATEGORY,Еда,,", "OPERATION,Нет,EXPENSE,10",
            "CATEGORY,Еда,,\nOPERATION,Еда,EXPENSE,-10",
            "CATEGORY,Еда,,\nOPERATION,Еда,OTHER,10",
            "CATEGORY,Еда,,\nBUDGET,Еда,,10\nBUDGET,Еда,,20",
            "CATEGORY,Еда,,\nUNKNOWN,Еда,,10", "CATEGORY,Еда,EXTRA,", "CATEGORY,Еда"
    })
    void rejectsInvalidRowsWithLineNumber(String rows) throws IOException {
        Path file = directory.resolve("invalid.csv");
        Files.writeString(file, "kind,category,type,amount\n" + rows + "\n");
        IOException error = assertThrows(IOException.class, () -> WalletCsv.read(file));
        assertTrue(error.getMessage().startsWith("Строка "));
    }

    @Test
    void rejectsWrongOrMissingHeader() throws IOException {
        Path file = directory.resolve("invalid.csv");
        Files.writeString(file, "category,amount\nЕда,100\n");
        assertThrows(IOException.class, () -> WalletCsv.read(file));
        Files.writeString(file, "");
        assertThrows(IOException.class, () -> WalletCsv.read(file));
    }
}
