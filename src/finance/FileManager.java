package finance;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

public class FileManager {
    private final Path file;

    public FileManager(Path file) {
        this.file = file.toAbsolutePath();
    }

    public Map<String, User> loadUsers() throws IOException {
        try (ObjectInputStream input = new ObjectInputStream(Files.newInputStream(file))) {
            Object data = input.readObject();
            if (!(data instanceof Map<?, ?> storedUsers)) {
                throw new IOException("Неверный формат файла пользователей.");
            }
            Map<String, User> users = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : storedUsers.entrySet()) {
                if (!(entry.getKey() instanceof String login) || !(entry.getValue() instanceof User user)
                        || !login.equals(user.getLogin())) {
                    throw new IOException("Повреждены данные пользователя.");
                }
                users.put(login, user);
            }
            return users;
        } catch (NoSuchFileException e) {
            return new LinkedHashMap<>();
        } catch (ClassNotFoundException e) {
            throw new IOException("Не удалось прочитать сохранённые данные.", e);
        }
    }

    public void saveUsers(Map<String, User> users) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "finance-", ".tmp");
        try {
            try (ObjectOutputStream output = new ObjectOutputStream(Files.newOutputStream(temporary))) {
                output.writeObject(users);
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
