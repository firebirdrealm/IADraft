import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;

public class App extends Application {
    private final DatabaseManager db = new DatabaseManager();
    private final ProgressAnalyzer analyzer = new ProgressAnalyzer();

    private ArrayList<Piece> allPieces = new ArrayList<>();
    private ArrayList<Piece> displayedPieces = new ArrayList<>();
    private HashMap<Integer, ArrayList<LessonLog>> logsMap = new HashMap<>();

    // tab 1 ui fields
    private TextField searchField;
    private ComboBox<String> sortBox;
    private ListView<Piece> pieceListView;
    private Label pieceHeaderLabel;
    private Label statusBadge;
    private Label metricsLabel;
    private TextField editTargetField;
    private LineChart<String, Number> bpmChart;
    private ListView<LessonLog> logListView;
    private DatePicker datePicker;
    private TextField bpmField;
    private TextField measureField;
    private Label dashboardFeedback;

    // tab 2 ui fields
    private TextField studentNameField;
    private ListView<Student> studentListView;
    private ComboBox<Student> studentComboBox;
    private TextField pieceTitleField;
    private TextField pieceTargetField;
    private Label manageFeedback;

    @Override
    public void start(Stage stage) {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Tab dashboardTab = new Tab("Progress Tracker", buildDashboardTab(stage));
        Tab manageTab = new Tab("Manage Students & Pieces", buildManageTab());
        tabs.getTabs().addAll(dashboardTab, manageTab);

        refreshStudents();
        reloadData(-1);

        stage.setTitle("Piano Repertoire & Progression Tracker");
        stage.setScene(new Scene(tabs, 980, 640));
        stage.show();
    }

    // tab 1 - progress tracker

    private BorderPane buildDashboardTab(Stage stage) {
        // left side: search, sort, piece list, export
        searchField = new TextField();
        searchField.setPromptText("Search student or piece...");
        searchField.textProperty().addListener((obs, oldVal, newVal) -> applySearchAndSort(-1));

        sortBox = new ComboBox<>();
        sortBox.getItems().addAll("Default (A-Z)", "Lowest Progress First", "Highest Progress First");
        sortBox.setValue("Default (A-Z)");
        sortBox.setMaxWidth(Double.MAX_VALUE);
        sortBox.setOnAction(e -> applySearchAndSort(-1));

        pieceListView = new ListView<>();
        pieceListView.setPrefWidth(310);
        VBox.setVgrow(pieceListView, Priority.ALWAYS);
        pieceListView.getSelectionModel().selectedItemProperty().addListener((obs, oldPiece, newPiece) -> {
            updatePieceDetails(newPiece);
        });

        Button exportBtn = new Button("Export Progress (.csv)");
        exportBtn.setMaxWidth(Double.MAX_VALUE);
        exportBtn.setOnAction(e -> handleExportCsv(stage));

        VBox leftPanel = new VBox(8,
                new Label("Repertoire List"),
                searchField,
                sortBox,
                pieceListView,
                exportBtn
        );
        leftPanel.setPadding(new Insets(12));
        leftPanel.setPrefWidth(320);

        // right side: stats, chart, and logs
        pieceHeaderLabel = new Label("Select a piece on the left");
        pieceHeaderLabel.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");

        statusBadge = new Label("NO DATA");
        statusBadge.setPadding(new Insets(4, 10, 4, 10));
        statusBadge.setStyle("-fx-background-color: #cbd5e1; -fx-text-fill: #1e293b; -fx-font-weight: bold; -fx-background-radius: 4;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox headerRow = new HBox(10, pieceHeaderLabel, spacer, statusBadge);
        headerRow.setAlignment(Pos.CENTER_LEFT);

        metricsLabel = new Label("");
        metricsLabel.setWrapText(true);

        // edit target bpm / delete piece
        editTargetField = new TextField();
        editTargetField.setPromptText("Target BPM");
        editTargetField.setPrefWidth(95);

        Button updateTargetBtn = new Button("Update Target");
        updateTargetBtn.setOnAction(e -> handleUpdateTargetBpm());

        Button deletePieceBtn = new Button("Delete Piece");
        deletePieceBtn.setStyle("-fx-text-fill: #b91c1c;");
        deletePieceBtn.setOnAction(e -> handleDeletePiece());

        HBox pieceActionRow = new HBox(8, new Label("Target BPM:"), editTargetField, updateTargetBtn, deletePieceBtn);
        pieceActionRow.setAlignment(Pos.CENTER_LEFT);

        // bpm line chart
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Session");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("BPM");

        bpmChart = new LineChart<>(xAxis, yAxis);
        bpmChart.setAnimated(false);
        bpmChart.setLegendVisible(false);
        bpmChart.setPrefHeight(210);

        // lesson logs list
        logListView = new ListView<>();
        logListView.setPrefHeight(135);
        logListView.getSelectionModel().selectedItemProperty().addListener((obs, oldLog, newLog) -> {
            if (newLog != null) {
                populateLogForm(newLog);
            }
        });

        // log inputs and buttons
        datePicker = new DatePicker(LocalDate.now());
        datePicker.setEditable(false);
        datePicker.setPrefWidth(130);

        bpmField = new TextField();
        bpmField.setPromptText("BPM (20-300)");
        bpmField.setPrefWidth(105);

        measureField = new TextField();
        measureField.setPromptText("Error Measure #");
        measureField.setPrefWidth(120);

        Button addLogBtn = new Button("Add Log");
        addLogBtn.setOnAction(e -> handleAddLog());

        Button updateLogBtn = new Button("Update Selected");
        updateLogBtn.setOnAction(e -> handleUpdateLog());

        Button deleteLogBtn = new Button("Delete Selected");
        deleteLogBtn.setStyle("-fx-text-fill: #b91c1c;");
        deleteLogBtn.setOnAction(e -> handleDeleteLog());

        HBox logFormRow = new HBox(8, datePicker, bpmField, measureField, addLogBtn, updateLogBtn, deleteLogBtn);
        logFormRow.setAlignment(Pos.CENTER_LEFT);

        dashboardFeedback = new Label("");

        VBox rightPanel = new VBox(10,
                headerRow,
                metricsLabel,
                pieceActionRow,
                bpmChart,
                new Label("Lesson Logs (click a row to edit or delete):"),
                logListView,
                logFormRow,
                dashboardFeedback
        );
        rightPanel.setPadding(new Insets(12));

        BorderPane layout = new BorderPane();
        layout.setLeft(leftPanel);
        layout.setCenter(rightPanel);
        return layout;
    }

    // tab 2 - manage students and pieces

    private VBox buildManageTab() {
        Label studentHeading = new Label("1. Manage Students");
        studentHeading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");

        studentNameField = new TextField();
        studentNameField.setPromptText("New student full name");

        Button addStudentBtn = new Button("Add Student");
        addStudentBtn.setOnAction(e -> handleAddStudent());

        Button deleteStudentBtn = new Button("Delete Selected Student");
        deleteStudentBtn.setStyle("-fx-text-fill: #b91c1c;");
        deleteStudentBtn.setOnAction(e -> handleDeleteStudent());

        HBox studentInputRow = new HBox(8, studentNameField, addStudentBtn, deleteStudentBtn);
        HBox.setHgrow(studentNameField, Priority.ALWAYS);

        studentListView = new ListView<>();
        studentListView.setPrefHeight(170);

        Label pieceHeading = new Label("2. Assign New Piece to a Student");
        pieceHeading.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");

        studentComboBox = new ComboBox<>();
        studentComboBox.setPromptText("Select Student");
        studentComboBox.setPrefWidth(200);

        pieceTitleField = new TextField();
        pieceTitleField.setPromptText("Piece title (e.g., Mozart Sonata K. 545)");

        pieceTargetField = new TextField();
        pieceTargetField.setPromptText("Target BPM (20-300)");
        pieceTargetField.setPrefWidth(150);

        Button addPieceBtn = new Button("Assign Piece");
        addPieceBtn.setOnAction(e -> handleAddPiece());

        HBox pieceInputRow = new HBox(8, studentComboBox, pieceTitleField, pieceTargetField, addPieceBtn);
        HBox.setHgrow(pieceTitleField, Priority.ALWAYS);

        manageFeedback = new Label("");

        VBox box = new VBox(12,
                studentHeading,
                studentInputRow,
                studentListView,
                new Separator(),
                pieceHeading,
                pieceInputRow,
                manageFeedback
        );
        box.setPadding(new Insets(20));
        return box;
    }

    // reload and ui updates

    private void reloadData(int pieceIdToSelect) {
        try {
            allPieces = db.getAllPieces();
            logsMap = db.getLogsGroupedByPiece();
            applySearchAndSort(pieceIdToSelect);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, "Database error: " + ex.getMessage(), true);
        }
    }

    private void applySearchAndSort(int pieceIdToSelect) {
        Piece currentSelection = pieceListView.getSelectionModel().getSelectedItem();
        int targetId = (pieceIdToSelect > 0) ? pieceIdToSelect
                : (currentSelection != null ? currentSelection.getPieceId() : -1);

        ArrayList<Piece> filtered = analyzer.searchPieces(allPieces, searchField.getText());
        String sortMode = sortBox.getValue();

        if ("Lowest Progress First".equals(sortMode)) {
            displayedPieces = analyzer.sortPiecesByProgress(filtered, logsMap, true);
        } else if ("Highest Progress First".equals(sortMode)) {
            displayedPieces = analyzer.sortPiecesByProgress(filtered, logsMap, false);
        } else {
            displayedPieces = filtered;
        }

        pieceListView.getItems().setAll(displayedPieces);

        if (displayedPieces.isEmpty()) {
            updatePieceDetails(null);
            return;
        }

        // keep the same piece selected if its still in the list
        Piece match = displayedPieces.get(0);
        for (int i = 0; i < displayedPieces.size(); i++) {
            if (displayedPieces.get(i).getPieceId() == targetId) {
                match = displayedPieces.get(i);
                break;
            }
        }
        pieceListView.getSelectionModel().select(match);
        updatePieceDetails(match);
    }

    private void updatePieceDetails(Piece piece) {
        bpmChart.getData().clear();

        if (piece == null) {
            pieceHeaderLabel.setText("No piece selected");
            metricsLabel.setText("Add or select a piece to view BPM progression.");
            editTargetField.clear();
            logListView.getItems().clear();
            applyStatusStyle("NO DATA");
            return;
        }

        ArrayList<LessonLog> logs = logsMap.get(piece.getPieceId());
        if (logs == null) {
            logs = new ArrayList<>();
        }

        double progress = analyzer.getProgressPercent(piece, logs);
        double avgGain = analyzer.getAverageBpmGain(logs);
        ArrayList<Integer> recurring = analyzer.getRecurringErrorMeasures(logs);
        String status = analyzer.getStatus(piece, logs);

        pieceHeaderLabel.setText(piece.getStudentName() + " — " + piece.getTitle());
        applyStatusStyle(status);

        String recurringText = recurring.isEmpty() ? "None" : recurring.toString();
        String gainSign = avgGain >= 0 ? "+" : "";
        metricsLabel.setText("Target: " + piece.getTargetBpm() + " BPM  |  Progress: " + progress
                + "%  |  Avg Change: " + gainSign + avgGain + " BPM/session  |  Recurring Error Measures: " + recurringText);

        editTargetField.setText(String.valueOf(piece.getTargetBpm()));
        logListView.getItems().setAll(logs);

        // plot logs on the chart
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (int i = 0; i < logs.size(); i++) {
            LessonLog log = logs.get(i);
            String label = "#" + (i + 1) + " (" + log.getLogDate() + ")";
            series.getData().add(new XYChart.Data<>(label, log.getBpm()));
        }
        bpmChart.getData().add(series);
    }

    private void applyStatusStyle(String status) {
        statusBadge.setText(status);
        if ("RECITAL READY".equals(status)) {
            statusBadge.setStyle("-fx-background-color: #16a34a; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4;");
        } else if ("ON TRACK".equals(status)) {
            statusBadge.setStyle("-fx-background-color: #2563eb; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4;");
        } else if ("PLATEAU".equals(status)) {
            statusBadge.setStyle("-fx-background-color: #dc2626; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4;");
        } else if ("NEEDS FOCUS".equals(status)) {
            statusBadge.setStyle("-fx-background-color: #d97706; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 4;");
        } else {
            statusBadge.setStyle("-fx-background-color: #cbd5e1; -fx-text-fill: #1e293b; -fx-font-weight: bold; -fx-background-radius: 4;");
        }
    }

    private void populateLogForm(LessonLog log) {
        try {
            datePicker.setValue(LocalDate.parse(log.getLogDate()));
        } catch (Exception ignored) {
            datePicker.setValue(LocalDate.now());
        }
        bpmField.setText(String.valueOf(log.getBpm()));
        if (log.getErrorMeasure() > 0) {
            measureField.setText(String.valueOf(log.getErrorMeasure()));
        } else {
            measureField.clear();
        }
    }

    private void refreshStudents() {
        try {
            ArrayList<Student> students = db.getAllStudents();
            studentListView.getItems().setAll(students);
            studentComboBox.getItems().setAll(students);
            if (!students.isEmpty() && studentComboBox.getValue() == null) {
                studentComboBox.getSelectionModel().selectFirst();
            }
        } catch (RuntimeException ex) {
            showMessage(manageFeedback, "Error loading students: " + ex.getMessage(), true);
        }
    }

    // log and piece button handlers

    private void handleAddLog() {
        Piece selectedPiece = pieceListView.getSelectionModel().getSelectedItem();
        if (selectedPiece == null) {
            showMessage(dashboardFeedback, "Select a piece first.", true);
            return;
        }

        int[] parsed = validateLogInputs();
        if (parsed == null) return;

        try {
            db.addLessonLog(selectedPiece.getPieceId(), datePicker.getValue().toString(), parsed[0], parsed[1]);
            bpmField.clear();
            measureField.clear();
            datePicker.setValue(LocalDate.now());
            reloadData(selectedPiece.getPieceId());
            showMessage(dashboardFeedback, "Lesson log added.", false);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, ex.getMessage(), true);
        }
    }

    private void handleUpdateLog() {
        Piece selectedPiece = pieceListView.getSelectionModel().getSelectedItem();
        LessonLog selectedLog = logListView.getSelectionModel().getSelectedItem();
        if (selectedPiece == null || selectedLog == null) {
            showMessage(dashboardFeedback, "Click an existing log row to update it.", true);
            return;
        }

        int[] parsed = validateLogInputs();
        if (parsed == null) return;

        try {
            db.updateLessonLog(selectedLog.getLogId(), datePicker.getValue().toString(), parsed[0], parsed[1]);
            reloadData(selectedPiece.getPieceId());
            showMessage(dashboardFeedback, "Lesson log updated.", false);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, ex.getMessage(), true);
        }
    }

    private void handleDeleteLog() {
        Piece selectedPiece = pieceListView.getSelectionModel().getSelectedItem();
        LessonLog selectedLog = logListView.getSelectionModel().getSelectedItem();
        if (selectedPiece == null || selectedLog == null) {
            showMessage(dashboardFeedback, "Click an existing log row to delete it.", true);
            return;
        }

        try {
            db.deleteLessonLog(selectedLog.getLogId());
            bpmField.clear();
            measureField.clear();
            reloadData(selectedPiece.getPieceId());
            showMessage(dashboardFeedback, "Lesson log deleted.", false);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, ex.getMessage(), true);
        }
    }

    private void handleUpdateTargetBpm() {
        Piece selectedPiece = pieceListView.getSelectionModel().getSelectedItem();
        if (selectedPiece == null) {
            showMessage(dashboardFeedback, "Select a piece first.", true);
            return;
        }

        int newTarget = parseBpm(editTargetField.getText(), dashboardFeedback, "Target BPM");
        if (newTarget == -1) return;

        try {
            db.updatePieceTargetBpm(selectedPiece.getPieceId(), newTarget);
            reloadData(selectedPiece.getPieceId());
            showMessage(dashboardFeedback, "Target BPM updated to " + newTarget + ".", false);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, ex.getMessage(), true);
        }
    }

    private void handleDeletePiece() {
        Piece selectedPiece = pieceListView.getSelectionModel().getSelectedItem();
        if (selectedPiece == null) {
            showMessage(dashboardFeedback, "Select a piece to delete.", true);
            return;
        }

        try {
            db.deletePiece(selectedPiece.getPieceId());
            reloadData(-1);
            showMessage(dashboardFeedback, "Piece and its logs deleted.", false);
        } catch (RuntimeException ex) {
            showMessage(dashboardFeedback, ex.getMessage(), true);
        }
    }

    private void handleExportCsv(Stage stage) {
        if (displayedPieces.isEmpty()) {
            showMessage(dashboardFeedback, "No pieces to export.", true);
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Progress Report");
        chooser.setInitialFileName("piano_progress_report.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files", "*.csv"));

        File file = chooser.showSaveDialog(stage);
        if (file == null) return;

        try {
            analyzer.exportProgressToCsv(file, displayedPieces, logsMap);
            showMessage(dashboardFeedback, "Exported CSV to: " + file.getName(), false);
        } catch (IOException ex) {
            showMessage(dashboardFeedback, "Failed to export CSV: " + ex.getMessage(), true);
        }
    }

    // student and piece form handlers

    private void handleAddStudent() {
        String name = studentNameField.getText().trim();
        if (name.isEmpty()) {
            showMessage(manageFeedback, "Student name cannot be empty.", true);
            return;
        }

        try {
            db.addStudent(name);
            studentNameField.clear();
            refreshStudents();
            showMessage(manageFeedback, "Added student: " + name, false);
        } catch (RuntimeException ex) {
            showMessage(manageFeedback, ex.getMessage(), true);
        }
    }

    private void handleDeleteStudent() {
        Student selected = studentListView.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showMessage(manageFeedback, "Select a student to delete.", true);
            return;
        }

        try {
            db.deleteStudent(selected.getStudentId());
            refreshStudents();
            reloadData(-1);
            showMessage(manageFeedback, "Deleted student: " + selected.getName(), false);
        } catch (RuntimeException ex) {
            showMessage(manageFeedback, ex.getMessage(), true);
        }
    }

    private void handleAddPiece() {
        Student student = studentComboBox.getValue();
        if (student == null) {
            showMessage(manageFeedback, "Select a student first.", true);
            return;
        }

        String title = pieceTitleField.getText().trim();
        if (title.isEmpty()) {
            showMessage(manageFeedback, "Piece title cannot be empty.", true);
            return;
        }

        int targetBpm = parseBpm(pieceTargetField.getText(), manageFeedback, "Target BPM");
        if (targetBpm == -1) return;

        try {
            db.addPiece(student.getStudentId(), title, targetBpm);
            pieceTitleField.clear();
            pieceTargetField.clear();
            reloadData(-1);
            showMessage(manageFeedback, "Assigned '" + title + "' to " + student.getName() + ".", false);
        } catch (RuntimeException ex) {
            showMessage(manageFeedback, ex.getMessage(), true);
        }
    }

    // validation helpers

    // returns {bpm, errorMeasure} or null if invalid
    private int[] validateLogInputs() {
        LocalDate date = datePicker.getValue();
        if (date == null) {
            showMessage(dashboardFeedback, "Select a valid date.", true);
            return null;
        }
        if (date.isAfter(LocalDate.now())) {
            showMessage(dashboardFeedback, "Lesson date cannot be in the future.", true);
            return null;
        }

        int bpm = parseBpm(bpmField.getText(), dashboardFeedback, "BPM");
        if (bpm == -1) return null;

        int errorMeasure = 0;
        String rawMeasure = measureField.getText().trim();
        if (!rawMeasure.isEmpty()) {
            try {
                errorMeasure = Integer.parseInt(rawMeasure);
                if (errorMeasure < 1 || errorMeasure > 2000) {
                    showMessage(dashboardFeedback, "Measure number must be between 1 and 2000.", true);
                    return null;
                }
            } catch (NumberFormatException ex) {
                showMessage(dashboardFeedback, "Measure number must be a whole number.", true);
                return null;
            }
        }

        return new int[]{bpm, errorMeasure};
    }

    private int parseBpm(String text, Label feedbackTarget, String fieldName) {
        try {
            int bpm = Integer.parseInt(text.trim());
            if (bpm < 20 || bpm > 300) {
                showMessage(feedbackTarget, fieldName + " must be between 20 and 300.", true);
                return -1;
            }
            return bpm;
        } catch (NumberFormatException ex) {
            showMessage(feedbackTarget, fieldName + " must be a valid whole number.", true);
            return -1;
        }
    }

    private void showMessage(Label target, String message, boolean isError) {
        target.setText(message);
        if (isError) {
            target.setStyle("-fx-text-fill: #dc2626;");
        } else {
            target.setStyle("-fx-text-fill: #15803d;");
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}