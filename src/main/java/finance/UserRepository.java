package finance;

import java.io.IOException;
import java.util.Map;

/** Хранилище пользователей; сервис не зависит от способа сохранения. */
public interface UserRepository {
    Map<String, User> loadUsers() throws IOException;

    void saveUsers(Map<String, User> users) throws IOException;
}
