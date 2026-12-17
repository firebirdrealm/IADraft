import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

public class ProgressAnalyzer {

    // latest bpm as percent of target, 0 if no logs yet
    public double getProgressPercent(Piece piece, ArrayList<LessonLog> logs) {
        if (piece == null || logs == null || logs.isEmpty() || piece.getTargetBpm() <= 0) {
            return 0.0;
        }
        LessonLog latest = logs.get(logs.size() - 1);
        double percent = (latest.getBpm() * 100.0) / piece.getTargetBpm();
        return Math.round(percent * 10.0) / 10.0;
    }

    // avg bpm change per lesson
    public double getAverageBpmGain(ArrayList<LessonLog> logs) {
        if (logs == null || logs.size() < 2) {
            return 0.0;
        }
        int totalChange = 0;
        for (int i = 1; i < logs.size(); i++) {
            totalChange += logs.get(i).getBpm() - logs.get(i - 1).getBpm();
        }
        double average = (double) totalChange / (logs.size() - 1);
        return Math.round(average * 10.0) / 10.0;
    }

    // find measures that keep getting flagged (2 or more times)
    public ArrayList<Integer> getRecurringErrorMeasures(ArrayList<LessonLog> logs) {
        ArrayList<Integer> recurring = new ArrayList<>();
        if (logs == null || logs.isEmpty()) {
            return recurring;
        }

        HashMap<Integer, Integer> counts = new HashMap<>();
        for (int i = 0; i < logs.size(); i++) {
            int measure = logs.get(i).getErrorMeasure();
            if (measure > 0) {
                if (counts.containsKey(measure)) {
                    counts.put(measure, counts.get(measure) + 1);
                } else {
                    counts.put(measure, 1);
                }
            }
        }

        for (Integer measure : counts.keySet()) {
            if (counts.get(measure) >= 2) {
                recurring.add(measure);
            }
        }
        return recurring;
    }

    // true if last 3 logs barely moved and still under 90%
    public boolean isPlateaued(Piece piece, ArrayList<LessonLog> logs) {
        if (piece == null || logs == null || logs.size() < 3) {
            return false;
        }
        if (getProgressPercent(piece, logs) >= 90.0) {
            return false;
        }

        int n = logs.size();
        int b1 = logs.get(n - 3).getBpm();
        int b2 = logs.get(n - 2).getBpm();
        int b3 = logs.get(n - 1).getBpm();

        int maxBpm = Math.max(b1, Math.max(b2, b3));
        int minBpm = Math.min(b1, Math.min(b2, b3));

        return (maxBpm - minBpm) <= 2;
    }

    // pick status text based on progress and errors
    public String getStatus(Piece piece, ArrayList<LessonLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return "NO DATA";
        }
        if (isPlateaued(piece, logs)) {
            return "PLATEAU";
        }

        double progress = getProgressPercent(piece, logs);
        ArrayList<Integer> recurring = getRecurringErrorMeasures(logs);

        if (progress >= 90.0 && recurring.isEmpty()) {
            return "RECITAL READY";
        } else if (progress >= 65.0) {
            return "ON TRACK";
        } else {
            return "NEEDS FOCUS";
        }
    }

    // insertion sort pieces by progress %
    // used ai to review insertion sort edge cases
    public ArrayList<Piece> sortPiecesByProgress(
            ArrayList<Piece> pieces,
            HashMap<Integer, ArrayList<LessonLog>> logsMap,
            boolean lowestFirst) {

        ArrayList<Piece> sorted = new ArrayList<>(pieces);

        for (int i = 1; i < sorted.size(); i++) {
            Piece key = sorted.get(i);
            double keyProgress = getProgressPercent(key, logsMap.get(key.getPieceId()));
            int j = i - 1;

            while (j >= 0) {
                Piece current = sorted.get(j);
                double currentProgress = getProgressPercent(current, logsMap.get(current.getPieceId()));

                boolean shouldShift = lowestFirst
                        ? (currentProgress > keyProgress)
                        : (currentProgress < keyProgress);

                if (!shouldShift) {
                    break;
                }
                sorted.set(j + 1, current);
                j--;
            }
            sorted.set(j + 1, key);
        }

        return sorted;
    }

    // filter pieces by student name or title
    public ArrayList<Piece> searchPieces(ArrayList<Piece> pieces, String query) {
        ArrayList<Piece> matches = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            matches.addAll(pieces);
            return matches;
        }

        String lowerQuery = query.trim().toLowerCase();
        for (int i = 0; i < pieces.size(); i++) {
            Piece p = pieces.get(i);
            if (p.getStudentName().toLowerCase().contains(lowerQuery)
                    || p.getTitle().toLowerCase().contains(lowerQuery)) {
                matches.add(p);
            }
        }
        return matches;
    }

    // write piece summaries to a csv file
    public void exportProgressToCsv(
            File outputFile,
            ArrayList<Piece> pieces,
            HashMap<Integer, ArrayList<LessonLog>> logsMap) throws IOException {

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputFile))) {
            writer.write("Student,Piece,Target BPM,Latest BPM,Progress %,Avg Gain,Status,Recurring Measures");
            writer.newLine();

            for (int i = 0; i < pieces.size(); i++) {
                Piece p = pieces.get(i);
                ArrayList<LessonLog> logs = logsMap.get(p.getPieceId());

                int latestBpm = 0;
                if (logs != null && !logs.isEmpty()) {
                    latestBpm = logs.get(logs.size() - 1).getBpm();
                }

                double progress = getProgressPercent(p, logs);
                double avgGain = getAverageBpmGain(logs);
                String status = getStatus(p, logs);
                ArrayList<Integer> recurring = getRecurringErrorMeasures(logs);

                String recurringText = recurring.isEmpty() ? "None" : recurring.toString().replace(",", ";");

                String line = csvSafe(p.getStudentName()) + ","
                        + csvSafe(p.getTitle()) + ","
                        + p.getTargetBpm() + ","
                        + latestBpm + ","
                        + progress + ","
                        + avgGain + ","
                        + status + ","
                        + csvSafe(recurringText);

                writer.write(line);
                writer.newLine();
            }
        }
    }

    // put quotes around text with commas so csv columns dont break
    private String csvSafe(String text) {
        if (text == null) {
            return "";
        }
        if (text.contains(",") || text.contains("\"")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}