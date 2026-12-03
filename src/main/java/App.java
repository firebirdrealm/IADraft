import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.util.*;

public class App extends Application {
    private final DatabaseManager db = new DatabaseManager();
    private Map<String, Integer> pieceMap;
    private ComboBox<String> pieceSelector;
    private TextField bpmField;
    private Label errorLabel;
    private ListView<String> historyList;

    @Override
    public void start(Stage stage) {
        pieceMap = db.getAllPieces();

        pieceSelector = new ComboBox<>();
        pieceSelector.getItems().addAll(pieceMap.keySet());
        pieceSelector.setMaxWidth(Double.MAX_VALUE);
        pieceSelector.setOnAction(e -> refreshList());

        bpmField = new TextField();
        bpmField.setPromptText("Enter BPM (20 - 300)");

        Button logBtn = new Button("Log BPM");
        logBtn.setOnAction(e -> handleLog());

        errorLabel = new Label("");
        errorLabel.setStyle("-fx-text-fill: red;");

        historyList = new ListView<>();

        HBox inputRow = new HBox(10, bpmField, logBtn);
        HBox.setHgrow(bpmField, Priority.ALWAYS);

        VBox root = new VBox(10, new Label("Select Student and Piece:"), pieceSelector, inputRow, errorLabel, new Label("BPM History:"), historyList);
        root.setPadding(new Insets(15));

        if (!pieceSelector.getItems().isEmpty()) {
            pieceSelector.getSelectionModel().selectFirst();
            refreshList();
        }

        stage.setTitle("app vertical slice");
        stage.setScene(new Scene(root, 500, 380));
        stage.show();
    }

    // error handling
    private void handleLog() {
        errorLabel.setText("");
        String selected = pieceSelector.getValue();
        if (selected == null) {
            errorLabel.setText("Error, Select a piece first.");
            return;
        }

        try {
            int bpm = Integer.parseInt(bpmField.getText().trim());
            if (bpm < 20 || bpm > 300) {
                errorLabel.setText("Error, BPM must be betwen 20 and 300.");
                return;
            }
            db.addLessonLog(pieceMap.get(selected), bpm);
            bpmField.clear();
            refreshList();
        } catch (NumberFormatException ex) {
            errorLabel.setText("Error, Enter a valid whole number.");
        } catch (RuntimeException ex) {
            errorLabel.setText(ex.getMessage());
        }
    }

    // pulles fresh hashmap and updates UI
    private void refreshList() {
        String selected = pieceSelector.getValue();
        if (selected == null) return;

        Map<String, List<String>> logs = db.getLogsGroupedByPiece();
        historyList.getItems().setAll(logs.getOrDefault(selected, Collections.emptyList()));
    }

    public static void main(String[] args) {
        launch(args);
    }
}