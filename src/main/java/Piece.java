public class Piece {
    private int pieceId;
    private int studentId;
    private String studentName;
    private String title;
    private int targetBpm;

    public Piece(int pieceId, int studentId, String studentName, String title, int targetBpm) {
        this.pieceId = pieceId;
        this.studentId = studentId;
        this.studentName = studentName;
        this.title = title;
        this.targetBpm = targetBpm;
    }

    public int getPieceId() {
        return pieceId;
    }

    public int getStudentId() {
        return studentId;
    }

    public String getStudentName() {
        return studentName;
    }

    public String getTitle() {
        return title;
    }

    public int getTargetBpm() {
        return targetBpm;
    }

    public void setTargetBpm(int targetBpm) {
        this.targetBpm = targetBpm;
    }

    @Override
    public String toString() {
        return studentName + " - " + title + " (Target: " + targetBpm + " BPM)";
    }
}