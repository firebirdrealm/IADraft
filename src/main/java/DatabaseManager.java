import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;

public class DatabaseManager {
    private static final String DB_URL = "jdbc:sqlite:piano_tracker.db";

    public DatabaseManager() {
        initializeDatabase();
    }

    // connect to sqlite and keep foreign keys turned on
    private Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(DB_URL);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }

    // create tables if they dont exist yet
    private void initializeDatabase() {
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {

            stmt.execute("CREATE TABLE IF NOT EXISTS students (" +
                    "student_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL);");

            stmt.execute("CREATE TABLE IF NOT EXISTS pieces (" +
                    "piece_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "student_id INTEGER NOT NULL, " +
                    "title TEXT NOT NULL, " +
                    "target_bpm INTEGER NOT NULL, " +
                    "FOREIGN KEY (student_id) REFERENCES students(student_id) ON DELETE CASCADE);");

            stmt.execute("CREATE TABLE IF NOT EXISTS lesson_logs (" +
                    "log_id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "piece_id INTEGER NOT NULL, " +
                    "log_date TEXT NOT NULL, " +
                    "bpm INTEGER NOT NULL, " +
                    "error_measure INTEGER DEFAULT 0, " +
                    "FOREIGN KEY (piece_id) REFERENCES pieces(piece_id) ON DELETE CASCADE);");

            // add starter data if db is empty
            ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM students;");
            if (rs.next() && rs.getInt(1) == 0) {
                stmt.execute("INSERT INTO students (name) VALUES ('Ethan Brooks'), ('Chloe Davis');");

                stmt.execute("INSERT INTO pieces (student_id, title, target_bpm) VALUES " +
                        "(1, 'Chopin Nocturne Op. 9 No. 2', 108), " +
                        "(1, 'Bach Invention No. 8', 120), " +
                        "(2, 'Debussy Clair de Lune', 96);");

                stmt.execute("INSERT INTO lesson_logs (piece_id, log_date, bpm, error_measure) VALUES " +
                        "(1, '2026-11-11', 78, 24), " +
                        "(1, '2026-11-18', 86, 24), " +
                        "(1, '2026-11-25', 94, 0), " +
                        "(2, '2026-11-18', 90, 12), " +
                        "(2, '2026-11-25', 102, 0), " +
                        "(3, '2026-11-11', 68, 15), " +
                        "(3, '2026-11-18', 69, 15), " +
                        "(3, '2026-11-25', 69, 15);");
            }
        } catch (SQLException e) {
            throw new RuntimeException("Could not set up database: " + e.getMessage(), e);
        }
    }

    // student queries

    public ArrayList<Student> getAllStudents() {
        ArrayList<Student> students = new ArrayList<>();
        String sql = "SELECT student_id, name FROM students ORDER BY name ASC;";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                students.add(new Student(rs.getInt("student_id"), rs.getString("name")));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading students: " + e.getMessage(), e);
        }
        return students;
    }

    public void addStudent(String name) {
        String sql = "INSERT INTO students (name) VALUES (?);";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error adding student: " + e.getMessage(), e);
        }
    }

    public void deleteStudent(int studentId) {
        String sql = "DELETE FROM students WHERE student_id = ?;";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error deleting student: " + e.getMessage(), e);
        }
    }

    // piece queries

    public ArrayList<Piece> getAllPieces() {
        ArrayList<Piece> pieces = new ArrayList<>();
        String sql = "SELECT p.piece_id, p.student_id, s.name, p.title, p.target_bpm " +
                "FROM pieces p " +
                "INNER JOIN students s ON p.student_id = s.student_id " +
                "ORDER BY s.name ASC, p.title ASC;";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Piece piece = new Piece(
                        rs.getInt("piece_id"),
                        rs.getInt("student_id"),
                        rs.getString("name"),
                        rs.getString("title"),
                        rs.getInt("target_bpm")
                );
                pieces.add(piece);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading pieces: " + e.getMessage(), e);
        }
        return pieces;
    }

    public void addPiece(int studentId, String title, int targetBpm) {
        String sql = "INSERT INTO pieces (student_id, title, target_bpm) VALUES (?, ?, ?);";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setString(2, title);
            ps.setInt(3, targetBpm);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error adding piece: " + e.getMessage(), e);
        }
    }

    public void updatePieceTargetBpm(int pieceId, int newTargetBpm) {
        String sql = "UPDATE pieces SET target_bpm = ? WHERE piece_id = ?;";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, newTargetBpm);
            ps.setInt(2, pieceId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating target BPM: " + e.getMessage(), e);
        }
    }

    public void deletePiece(int pieceId) {
        String sql = "DELETE FROM pieces WHERE piece_id = ?;";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pieceId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error deleting piece: " + e.getMessage(), e);
        }
    }

    // lesson log queries

    // join all 3 tables and group logs by piece id
    // used ai to check 3-table inner join and foreign key cascade syntax
    public HashMap<Integer, ArrayList<LessonLog>> getLogsGroupedByPiece() {
        HashMap<Integer, ArrayList<LessonLog>> groupedLogs = new HashMap<>();
        String sql = "SELECT l.log_id, l.piece_id, l.log_date, l.bpm, l.error_measure " +
                "FROM lesson_logs l " +
                "INNER JOIN pieces p ON l.piece_id = p.piece_id " +
                "INNER JOIN students s ON p.student_id = s.student_id " +
                "ORDER BY l.log_date ASC, l.log_id ASC;";

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int pieceId = rs.getInt("piece_id");
                LessonLog log = new LessonLog(
                        rs.getInt("log_id"),
                        pieceId,
                        rs.getString("log_date"),
                        rs.getInt("bpm"),
                        rs.getInt("error_measure")
                );

                if (!groupedLogs.containsKey(pieceId)) {
                    groupedLogs.put(pieceId, new ArrayList<>());
                }
                groupedLogs.get(pieceId).add(log);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Error loading lesson logs: " + e.getMessage(), e);
        }
        return groupedLogs;
    }

    public void addLessonLog(int pieceId, String logDate, int bpm, int errorMeasure) {
        String sql = "INSERT INTO lesson_logs (piece_id, log_date, bpm, error_measure) VALUES (?, ?, ?, ?);";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pieceId);
            ps.setString(2, logDate);
            ps.setInt(3, bpm);
            ps.setInt(4, errorMeasure);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error saving lesson log: " + e.getMessage(), e);
        }
    }

    public void updateLessonLog(int logId, String logDate, int bpm, int errorMeasure) {
        String sql = "UPDATE lesson_logs SET log_date = ?, bpm = ?, error_measure = ? WHERE log_id = ?;";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, logDate);
            ps.setInt(2, bpm);
            ps.setInt(3, errorMeasure);
            ps.setInt(4, logId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error updating lesson log: " + e.getMessage(), e);
        }
    }

    public void deleteLessonLog(int logId) {
        String sql = "DELETE FROM lesson_logs WHERE log_id = ?;";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, logId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Error deleting lesson log: " + e.getMessage(), e);
        }
    }
}