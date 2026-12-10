import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Properties;
import org.flywaydb.core.Flyway;

public class FlywayCompatibilityProbe {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Expected private properties file and synthetic migration directory");
        }
        var config = new Properties();
        try (var input = Files.newInputStream(Path.of(args[0]))) {
            config.load(input);
        }
        String url = config.getProperty("jdbcUrl");
        String user = config.getProperty("user");
        String password = config.getProperty("password");
        if (url == null || user == null || password == null || !url.startsWith("jdbc:postgresql://")
                || url.matches("(?i).*[?&](password|user)=.*") || url.contains("@")) {
            throw new IllegalArgumentException("Use PostgreSQL URL without credentials and separate user/password properties");
        }
        String schema = "jotdown_flyway_capability_probe";
        try (var connection = DriverManager.getConnection(url, user, password)) {
            try (var statement = connection.createStatement();
                 var existing = statement.executeQuery("SELECT 1 FROM pg_namespace WHERE nspname = '" + schema + "'")) {
                if (existing.next()) {
                    throw new IllegalStateException("Probe schema exists; inspect before rerun");
                }
            }
            try {
                var flyway = Flyway.configure().dataSource(url, user, password)
                        .schemas(schema).locations("filesystem:" + Path.of(args[1]).toAbsolutePath()).load();
                if (flyway.migrate().migrationsExecuted != 1) {
                    throw new AssertionError("Expected one synthetic migration");
                }
                flyway.validate();
                try (var statement = connection.createStatement();
                     var result = statement.executeQuery("SELECT value FROM " + schema + ".fixture")) {
                    if (!result.next() || !"probe".equals(result.getString(1)) || result.next()) {
                        throw new AssertionError("Unexpected persisted fixture");
                    }
                }
                System.out.println("PASS: Flyway migration, validation and persisted synthetic fixture");
            } finally {
                try (var statement = connection.createStatement()) {
                    statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
                }
            }
        } catch (Exception failure) {
            System.err.println("Probe failed: " + failure.getClass().getSimpleName() + "; details withheld to protect connection settings");
            System.exit(1);
        }
    }
}
