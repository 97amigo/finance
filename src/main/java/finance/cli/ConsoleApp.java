package finance.cli;

import finance.FinanceService;
import finance.Operation;
import finance.Wallet;
import finance.storage.WalletCsv;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;
import java.util.Set;

/** Ввод и вывод отделены от сервиса, поэтому CLI можно проверять без терминала. */
public class ConsoleApp {
    private final Scanner scanner;
    private final PrintStream out;
    private final FinanceService service;
    private Set<String> shownWarnings = Set.of();

    public ConsoleApp(InputStream input, PrintStream out, FinanceService service) {
        scanner = new Scanner(input, StandardCharsets.UTF_8);
        this.out = out;
        this.service = service;
    }

    public int run() {
        out.println("Управление личными финансами");
        printHelp();
        while (true) {
            try {
                if (!execute(read("Команда: ").toLowerCase(Locale.ROOT))) {
                    return 0;
                }
            } catch (NoSuchElementException e) {
                break;
            } catch (IllegalArgumentException | IllegalStateException | IOException e) {
                out.println("Ошибка: " + e.getMessage());
            }
        }
        try {
            service.saveOnExit();
            out.println("Ввод завершён. Данные сохранены.");
            return 0;
        } catch (IOException e) {
            out.println("Не удалось сохранить данные: " + e.getMessage());
            return 1;
        }
    }

    private boolean execute(String command) throws IOException {
        switch (command) {
            case "register" -> {
                service.register(read("Логин: "), readPassword());
                out.println("Пользователь создан. Для входа используйте login.");
            }
            case "login" -> {
                service.login(read("Логин: "), readPassword());
                shownWarnings = Set.of();
                out.println("Вы вошли в аккаунт.");
                printWarnings();
            }
            case "category" -> {
                service.getWallet().createCategory(read("Название категории: "));
                out.println("Категория создана.");
            }
            case "categories" -> {
                List<String> categories = service.getWallet().getCategories();
                out.println(categories.isEmpty() ? "Категорий пока нет." : String.join("\n", categories));
            }
            case "category-rename" -> {
                Wallet wallet = service.getWallet();
                wallet.renameCategory(read("Текущее название: "), read("Новое название: "));
                out.println("Категория переименована вместе с операциями и бюджетом.");
                printWarnings();
            }
            case "category-delete" -> {
                service.getWallet().deleteCategory(read("Категория без операций: "));
                out.println("Категория и её бюджет удалены.");
                printWarnings();
            }
            case "income", "expense" -> {
                Wallet wallet = service.getWallet();
                String category = read("Категория: ");
                String amount = read("Сумма: ");
                Operation.Type type = command.equals("income") ? Operation.Type.INCOME : Operation.Type.EXPENSE;
                wallet.addOperation(type, category, Operation.parseAmount(amount));
                out.println("Операция добавлена.");
                printWarnings();
            }
            case "budget" -> {
                Wallet wallet = service.getWallet();
                wallet.setBudget(read("Категория: "), Operation.parseAmount(read("Новый лимит: ")));
                out.println("Бюджет установлен.");
                printWarnings();
            }
            case "budget-remove" -> {
                service.getWallet().removeBudget(read("Категория: "));
                out.println("Лимит удалён, операции сохранены.");
                printWarnings();
            }
            case "transfer" -> {
                service.getWallet();
                service.transfer(read("Логин получателя: "), Operation.parseAmount(read("Сумма перевода: ")));
                out.println("Перевод выполнен: расход отправителя и доход получателя записаны.");
                printWarnings();
            }
            case "report" -> {
                Wallet wallet = service.getWallet();
                out.print(ReportFormatter.format(wallet, readCategories()));
            }
            case "report-file" -> {
                Wallet wallet = service.getWallet();
                Path file = readPath("Путь к текстовому отчёту: ");
                String report = ReportFormatter.format(wallet, readCategories());
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.writeString(file, report, StandardCharsets.UTF_8);
                out.println("Отчёт сохранён: " + file);
            }
            case "export" -> {
                Wallet wallet = service.getWallet();
                Path file = readPath("Путь к CSV-снимку: ");
                WalletCsv.write(file, wallet);
                out.println("Кошелёк экспортирован: " + file);
            }
            case "import" -> {
                service.getWallet();
                Path file = readPath("Путь к CSV-снимку (заменит текущий кошелёк): ");
                Wallet imported = WalletCsv.read(file);
                service.replaceWallet(imported);
                shownWarnings = Set.of();
                out.println("Кошелёк импортирован. Сохранение — при logout или exit.");
                printWarnings();
            }
            case "history" -> printHistory();
            case "warnings" -> {
                shownWarnings = Set.of();
                if (service.getWallet().getWarnings().isEmpty()) {
                    out.println("Предупреждений нет.");
                }
                printWarnings();
            }
            case "logout" -> {
                service.logout();
                shownWarnings = Set.of();
                out.println("Данные сохранены. Вы вышли из аккаунта.");
            }
            case "help" -> printHelp();
            case "exit" -> {
                service.saveOnExit();
                out.println("До свидания!");
                return false;
            }
            case "" -> { }
            default -> out.println("Неизвестная команда. Введите help.");
        }
        return true;
    }

    private String read(String prompt) {
        out.print(prompt);
        return scanner.nextLine().trim();
    }

    private String readPassword() {
        out.print("Пароль: ");
        return scanner.nextLine();
    }

    private Path readPath(String prompt) {
        String path = read(prompt);
        if (path.isEmpty()) {
            throw new IllegalArgumentException("Укажите путь к файлу.");
        }
        return Path.of(path);
    }

    private List<String> readCategories() {
        out.println("Категории по одной строке; пустая строка завершает выбор.");
        out.println("Для отчёта по всем категориям сразу нажмите Enter. Список доступен через categories.");
        List<String> categories = new ArrayList<>();
        while (true) {
            String category = read("Категория: ");
            if (category.isEmpty()) {
                return categories;
            }
            categories.add(category);
        }
    }

    private void printWarnings() {
        Set<String> warnings = new LinkedHashSet<>(service.getWallet().getWarnings());
        for (String warning : warnings) {
            if (!shownWarnings.contains(warning)) {
                out.println("Внимание: " + warning);
            }
        }
        shownWarnings = warnings;
    }

    private void printHistory() {
        List<Operation> operations = service.getWallet().getOperations();
        if (operations.isEmpty()) {
            out.println("Операций пока нет.");
            return;
        }
        out.printf("%-7s | %-10s | %-24s | %s%n", "№", "Тип", "Категория", "Сумма, руб.");
        for (int i = 0; i < operations.size(); i++) {
            Operation operation = operations.get(i);
            out.printf("%-7d | %-10s | %-24s | %s%n", i + 1,
                    operation.getType() == Operation.Type.INCOME ? "Доход" : "Расход",
                    operation.getCategory(), operation.getAmount().toPlainString());
        }
    }

    private void printHelp() {
        out.println("""
                Введите команду, затем отвечайте на вопросы программы:
                register        — регистрация
                login           — вход по логину и паролю
                category        — создать категорию
                categories      — список категорий
                category-rename — переименовать категорию с её операциями и бюджетом
                category-delete — удалить категорию без операций
                income          — добавить доход
                expense         — добавить расход
                budget          — установить или изменить бюджет категории
                budget-remove   — убрать лимит категории
                transfer        — перевести деньги другому пользователю
                report          — отчёт по всем или нескольким категориям
                report-file     — сохранить такой отчёт в текстовый файл
                export          — CSV-снимок категорий, бюджетов и операций
                import          — заменить кошелёк данными из CSV-снимка
                history         — история операций
                warnings        — все текущие предупреждения
                logout          — сохранить данные и выйти из аккаунта
                help            — показать команды и примеры
                exit            — сохранить данные и закрыть программу

                Пример: income → Зарплата → 20000
                Пример: budget → Еда → 4000
                Пример: transfer → maria → 500,50
                Суммы в рублях: точка или запятая, до двух знаков после неё.
                Названия категорий с пробелами вводите без внешних кавычек.
                """);
    }
}
