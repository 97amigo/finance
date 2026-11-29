package finance.storage;

import finance.Operation;
import finance.Wallet;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** CSV-снимок одного кошелька: категории, бюджеты и все операции, без паролей. */
public final class WalletCsv {
    private static final List<String> HEADER = List.of("kind", "category", "type", "amount");

    private WalletCsv() {
    }

    public static void write(Path file, Wallet wallet) throws IOException {
        StringBuilder csv = new StringBuilder("kind,category,type,amount\n");
        for (String category : wallet.getCategories()) {
            appendRow(csv, "CATEGORY", category, "", "");
        }
        wallet.getBudgets().forEach((category, amount) ->
                appendRow(csv, "BUDGET", category, "", amount.toPlainString()));
        for (Operation operation : wallet.getOperations()) {
            appendRow(csv, "OPERATION", operation.getCategory(), operation.getType().name(),
                    operation.getAmount().toPlainString());
        }
        Path target = file.toAbsolutePath();
        Files.createDirectories(target.getParent());
        Files.writeString(target, csv, StandardCharsets.UTF_8);
    }

    public static Wallet read(Path file) throws IOException {
        Wallet wallet = new Wallet();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                throw new IOException("CSV-файл пуст.");
            }
            if (header.startsWith("\uFEFF")) {
                header = header.substring(1);
            }
            if (!parseRow(header).equals(HEADER)) {
                throw new IOException("Ожидается CSV с заголовком kind,category,type,amount.");
            }
            int lineNumber = 1;
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                try {
                    importRow(wallet, parseRow(line));
                } catch (IllegalArgumentException e) {
                    throw new IOException("Строка " + lineNumber + ": " + e.getMessage(), e);
                }
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("Неверный заголовок CSV: " + e.getMessage(), e);
        }
        return wallet;
    }

    private static void importRow(Wallet wallet, List<String> row) {
        if (row.size() != HEADER.size()) {
            throw new IllegalArgumentException("В CSV должно быть четыре поля.");
        }
        String kind = row.get(0);
        String category = row.get(1);
        String type = row.get(2);
        String amount = row.get(3);
        if (kind.equals("CATEGORY")) {
            requireEmpty(type, amount);
            wallet.createCategory(category);
            return;
        }
        category = wallet.getCategories(List.of(category)).get(0);
        switch (kind) {
            case "BUDGET" -> {
                requireEmpty(type);
                if (wallet.getBudgets().containsKey(category)) {
                    throw new IllegalArgumentException("Повторный бюджет категории: " + category);
                }
                wallet.setBudget(category, Operation.parseAmount(amount));
            }
            case "OPERATION" -> {
                Operation.Type operationType = switch (type) {
                    case "INCOME" -> Operation.Type.INCOME;
                    case "EXPENSE" -> Operation.Type.EXPENSE;
                    default -> throw new IllegalArgumentException("Тип операции должен быть INCOME или EXPENSE.");
                };
                wallet.addOperation(operationType, category, Operation.parseAmount(amount));
            }
            default -> throw new IllegalArgumentException("Неизвестный вид записи: " + kind);
        }
    }

    private static void requireEmpty(String... fields) {
        for (String field : fields) {
            if (!field.isEmpty()) {
                throw new IllegalArgumentException("Лишние значения в записи CSV.");
            }
        }
    }

    private static void appendRow(StringBuilder csv, String... fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append('"').append(fields[i].replace("\"", "\"\"")).append('"');
        }
        csv.append('\n');
    }

    // Названия категорий не содержат переводов строк; кавычки и запятые поддерживаются.
    private static List<String> parseRow(String line) {
        List<String> fields = new ArrayList<>();
        int index = 0;
        while (true) {
            StringBuilder field = new StringBuilder();
            if (index < line.length() && line.charAt(index) == '"') {
                index++;
                boolean closed = false;
                while (index < line.length()) {
                    char ch = line.charAt(index++);
                    if (ch != '"') {
                        field.append(ch);
                    } else if (index < line.length() && line.charAt(index) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        closed = true;
                        break;
                    }
                }
                if (!closed) {
                    throw new IllegalArgumentException("Незакрытые кавычки в CSV.");
                }
            } else {
                while (index < line.length() && line.charAt(index) != ',') {
                    char ch = line.charAt(index++);
                    if (ch == '"') {
                        throw new IllegalArgumentException("Кавычки должны обрамлять всё поле CSV.");
                    }
                    field.append(ch);
                }
            }
            fields.add(field.toString());
            if (index == line.length()) {
                return fields;
            }
            if (line.charAt(index++) != ',') {
                throw new IllegalArgumentException("После кавычек ожидается запятая.");
            }
        }
    }
}
