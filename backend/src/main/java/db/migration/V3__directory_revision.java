package db.migration;

import java.util.UUID;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V3__directory_revision extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        try (var statement = connection.createStatement()) {
            statement.execute("""
                CREATE TABLE directory_revision (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    revision UUID NOT NULL
                )
                """);
        }
        // Distinct databases sharing a Redis server must never reuse a directory key.
        try (var insert = connection.prepareStatement("INSERT INTO directory_revision VALUES (1, ?)")) {
            insert.setObject(1, UUID.randomUUID());
            insert.executeUpdate();
        }
    }
}
