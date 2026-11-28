package finance;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Scanner;

public class Main {
    private final Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8);
    private final FinanceService service = new FinanceService(new FileManager(Path.of("data/users.dat")));

    public static void main(String[] args) {
        int status = new Main().run();
        if (status != 0) {
            System.exit(status);
        }
    }

    private int run() {
        System.out.println("Управление личными финансами");
        printHelp();
        while (true) {
            try {
                String command = read("Команда: ").toLowerCase(Locale.ROOT);
                switch (command) {
                    case "register" -> {
                        service.register(read("Логин: "), read("Пароль: "));
                        System.out.println("Пользователь создан. Для входа используйте login.");
                    }
                    case "login" -> {
                        service.login(read("Логин: "), read("Пароль: "));
                        System.out.println("Вы вошли в аккаунт.");
                    }
                    case "category" -> {
                        Wallet wallet = service.getWallet();
                        wallet.createCategory(read("Название категории: "));
                        System.out.println("Категория создана.");
                    }
                    case "income", "expense" -> {
                        Wallet wallet = service.getWallet();
                        String category = read("Категория: ");
                        String amount = read("Сумма: ");
                        Operation.Type type = command.equals("income") ? Operation.Type.INCOME : Operation.Type.EXPENSE;
                        wallet.addOperation(type, category, Operation.parseAmount(amount));
                        System.out.println("Операция добавлена.");
                        printWarnings(wallet);
                    }
                    case "budget" -> {
                        Wallet wallet = service.getWallet();
                        String category = read("Категория: ");
                        wallet.setBudget(category, Operation.parseAmount(read("Бюджет: ")));
                        System.out.println("Бюджет установлен.");
                        printWarnings(wallet);
                    }
                    case "report" -> {
                        Wallet wallet = service.getWallet();
                        System.out.print(wallet.getReport(readCategories()));
                    }
                    case "report-file" -> {
                        Wallet wallet = service.getWallet();
                        String fileName = read("Путь к файлу отчёта: ");
                        if (fileName.isEmpty()) {
                            throw new IllegalArgumentException("Укажите имя файла отчёта.");
                        }
                        Path file = Path.of(fileName).toAbsolutePath();
                        String report = wallet.getReport(readCategories());
                        Files.createDirectories(file.getParent());
                        Files.writeString(file, report, StandardCharsets.UTF_8);
                        System.out.println("Отчёт сохранён.");
                    }
                    case "logout" -> {
                        service.logout();
                        System.out.println("Данные сохранены. Вы вышли из аккаунта.");
                    }
                    case "help" -> printHelp();
                    case "exit" -> {
                        service.saveOnExit();
                        System.out.println("До свидания!");
                        return 0;
                    }
                    case "" -> { }
                    default -> System.out.println("Неизвестная команда. Введите help.");
                }
            } catch (NoSuchElementException e) {
                break;
            } catch (IllegalArgumentException | IllegalStateException | IOException e) {
                System.out.println("Ошибка: " + e.getMessage());
            }
        }
        try {
            service.saveOnExit();
            System.out.println("Ввод завершён. Данные сохранены.");
            return 0;
        } catch (IOException e) {
            System.out.println("Не удалось сохранить данные: " + e.getMessage());
            return 1;
        }
    }

    private String read(String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            throw new NoSuchElementException();
        }
        return scanner.nextLine().trim();
    }

    private List<String> readCategories() {
        System.out.println("Введите нужные категории по одной строке и завершите пустой строкой.");
        System.out.println("Чтобы выбрать все категории, сразу нажмите Enter.");
        List<String> categories = new ArrayList<>();
        while (true) {
            String category = read("Категория: ");
            if (category.isEmpty()) {
                return categories;
            }
            categories.add(category);
        }
    }

    private void printWarnings(Wallet wallet) {
        for (String warning : wallet.getWarnings()) {
            System.out.println("Внимание: " + warning);
        }
    }

    private void printHelp() {
        System.out.println("register    — регистрация");
        System.out.println("login       — вход по логину и паролю");
        System.out.println("category    — создать категорию");
        System.out.println("income      — добавить доход");
        System.out.println("expense     — добавить расход");
        System.out.println("budget      — установить бюджет категории");
        System.out.println("report      — вывести отчёт");
        System.out.println("report-file — записать отчёт в файл");
        System.out.println("logout      — сохранить данные и выйти из аккаунта");
        System.out.println("help        — показать команды");
        System.out.println("exit        — сохранить данные и закрыть программу");
    }
}
