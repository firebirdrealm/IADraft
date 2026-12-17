public class LessonLog {
    private int logId;
    private int pieceId;
    private String logDate;
    private int bpm;
    private int errorMeasure; // 0 means no measure was flagged

    public LessonLog(int logId, int pieceId, String logDate, int bpm, int errorMeasure) {
        this.logId = logId;
        this.pieceId = pieceId;
        this.logDate = logDate;
        this.bpm = bpm;
        this.errorMeasure = errorMeasure;
    }

    public int getLogId() {
        return logId;
    }

    public int getPieceId() {
        return pieceId;
    }

    public String getLogDate() {
        return logDate;
    }

    public int getBpm() {
        return bpm;
    }

    public int getErrorMeasure() {
        return errorMeasure;
    }

    @Override
    public String toString() {
        if (errorMeasure > 0) {
            return "[" + logDate + "]  " + bpm + " BPM  |  Problem Measure #" + errorMeasure;
        }
        return "[" + logDate + "]  " + bpm + " BPM  |  No flagged measure";
    }
}