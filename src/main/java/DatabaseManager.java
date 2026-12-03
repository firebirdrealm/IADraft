import java.sql.*;
import java.time.LocalDate;
import java.util.*;

public class DatabaseManager {
    private static final String DB_URL = "jdbc:sqlite:piano_tracker.db";

    public DatabaseManager() {
        initializeDatabase();
    }

    // creates 3 normalized tables
    private void initializeDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {

            stmt.execute("PRAGMA foreign_keys = ON;");
            stmt.execute("CREATE TABLE IF NOT EXISTS students (student_id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL);");
            stmt.execute("CREATE TABLE IF NOT EXISTS pieces (piece_id INTEGER PRIMARY KEY AUTOINCREMENT, student_id INTEGER NOT NULL, title TEXT NOT NULL, target_bpm INTEGER NOT NULL, FOREIGN KEY (student_id) REFERENCES students(student_id));");
            stmt.execute("CREATE TABLE IF NOT EXISTS lesson_logs (log_id INTEGER PRIMARY KEY AUTOINCREMENT, piece_id INTEGER NOT NULL, log_date TEXT NOT NULL, bpm INTEGER NOT NULL, FOREIGN KEY (piece_id) REFERENCES pieces(piece_id));");

            // to sample data if database empty
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM students;");
            if (rs.next() && rs.getInt(1) == 0) {
                stmt.execute("INSERT INTO students (name) VALUES ('Vik Vik'), ('Bob');");
                stmt.execute("INSERT INTO pieces (student_id, title, target_bpm) VALUES (1, 'Nocturne', 108), (2, 'Clair de Lune', 96);");
                stmt.execute("INSERT INTO lesson_logs (piece_id, log_date, bpm) VALUES (1, '2026/11/18', 84), (1, '2026/11/25', 92), (2, '2026/11/25', 68);");
            }
        } catch (SQLException e) {
            throw new RuntimeException("setup failed: " + e.getMessage(), e);
        }
    }

    // loads student and piece labels
    public Map<String, Integer> getAllPieces() {
        Map<String, Integer> pieces = new LinkedHashMap<>();
        String sql = """
            SELECT p.piece_id, s.name, p.title, p.target_bpm
            FROM pieces p
            INNER JOIN students s ON p.student_id = s.student_id
            ORDER BY s.name;
            """;

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String label = rs.getString("name") + " - " + rs.getString("title") + " (Target: " + rs.getInt("target_bpm") + " BPM)";
                pieces.put(label, rs.getInt("piece_id"));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading pieces: " + e.getMessage(), e);
        }
        return pieces;
    }

    // 3table INNER JOIN grouped into a hashmap
    public Map<String, List<String>> getLogsGroupedByPiece() {
        Map<String, List<String>> groupedLogs = new HashMap<>();
        String sql = """
            SELECT s.name, p.title, p.target_bpm, l.log_date, l.bpm
            FROM lesson_logs l
            INNER JOIN pieces p ON l.piece_id = p.piece_id
            INNER JOIN students s ON p.student_id = s.student_id
            ORDER BY l.log_date ASC, l.log_id ASC;
            """;

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                String key = rs.getString("name") + " - " + rs.getString("title") + " (Target: " + rs.getInt("target_bpm") + " BPM)";
                int bpm = rs.getInt("bpm");
                int target = rs.getInt("target_bpm");
                int pct = (int) Math.round((bpm * 100.0) / target);
                String entry = String.format("[%s]  %d / %d BPM (%d%% of target)", rs.getString("log_date"), bpm, target, pct);

                groupedLogs.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error querying joined logs: " + e.getMessage(), e);
        }
        return groupedLogs;
    }

    // Saves a new BPM log safely
    public void addLessonLog(int pieceId, int bpm) {
        String sql = "INSERT INTO lesson_logs (piece_id, log_date, bpm) VALUES (?, ?, ?);";
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pieceId);
            ps.setString(2, LocalDate.now().toString());
            ps.setInt(3, bpm);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error saving log: " + e.getMessage(), e);
        }
    }
}